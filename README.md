# Contact Management System

Full stack contact manager:

- Backend: Java 21, Spring Boot 3, Spring Data JPA, Hibernate, PostgreSQL
- Frontend: React 18, Vite, Bootstrap 5, Axios
- Logging: SLF4J + Logback
- Testing: JUnit 5, Mockito (Spring Boot Test)

## Project layout

```
backend/    Spring Boot application
frontend/   React application
```

Backend packages follow a layered architecture:

| Package         | Responsibility                          |
|-----------------|-----------------------------------------|
| config          | Spring configuration classes            |
| controller      | REST endpoints                          |
| dto             | Request / response models               |
| entity          | JPA entities (database tables)          |
| enums           | Shared enumerations                     |
| exception       | Custom exceptions, global error handler |
| repository      | Spring Data JPA repositories            |
| security        | Authentication and authorization        |
| service         | Business logic                          |

## Requirements

- JDK 21 or later (JDK 23 is fine)
- Node.js 20 or later
- PostgreSQL 14 or later (local instance or Docker)

## Database configuration

The backend reads the connection settings from environment variables, so no
credentials are stored in the repository:

| Variable      | Default |
|---------------|---------|
| `DB_URL`      | `jdbc:postgresql://localhost:5432/contact_management` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | *(empty)* |
| `JWT_SECRET`  | *(required - no default; startup fails if blank)* |

Create the `contact_management` database before starting the backend. Either
use pgAdmin (right-click **Databases** > **Create** > **Database...**) or run:

```sql
CREATE DATABASE contact_management;
```

See `docs/POSTGRESQL_SETUP.md` for full pgAdmin / SQL Shell steps.

## Run the backend

`JWT_SECRET` has no default and the application refuses to start without it.
Generate a random secret once and reuse it across restarts - for example, add
`JWT_SECRET=<generated value>` to the root `.env` (git-ignored, loaded by
`application.yml`). To set it for the current shell session only:

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = (-join ($bytes | ForEach-Object { $_.ToString('x2') }))
cd backend
.\mvnw.cmd spring-boot:run
```

If `.env` already defines `JWT_SECRET`, skip the export: an environment variable
overrides the value loaded from the file. Never commit a real secret.

Public health endpoint:

```
GET http://localhost:8080/api/health
```

```json
{
  "status": "UP",
  "application": "ContactManagementSystem",
  "timestamp": "2026-12-04T15:30:00Z"
}
```

Actuator health check: http://localhost:8080/actuator/health. This check includes
the datasource indicator: it reports `UP` only while PostgreSQL is reachable and
returns `DOWN` (HTTP 503) when the connection fails.

Spring Security is enabled with a stateless JWT filter chain
(`security/AuthSecurityConfig.java`):

- **Public:** `POST /api/auth/register`, `POST /api/auth/login`,
  `GET /api/health`, and the actuator health/info endpoints.
- **Authenticated:** every other `/api/**` endpoint requires a valid Bearer
  token, and contacts are scoped to the owning user.

The JWT signing secret comes from the `JWT_SECRET` environment variable and has
no default, so the backend will not start without it. Copy `.env.example` to
`.env` and set a value (the file is git-ignored). See `docs/JWT_AUTH.md` for the
full authentication flow.

## Contact API

All contact endpoints require `Authorization: Bearer <token>`. Ownership always
comes from the token, never from the request body, and contacts belonging to
another user are reported as `404 Not Found`.

| Method | Path                 | Description                                        |
|--------|----------------------|----------------------------------------------------|
| GET    | `/api/contacts`      | List, search and paginate the user's contacts      |
| GET    | `/api/contacts/{id}` | Get one contact owned by the authenticated user    |
| POST   | `/api/contacts`      | Create a contact                                   |
| PUT    | `/api/contacts/{id}` | Replace a contact's details, emails and phones     |
| DELETE | `/api/contacts/{id}` | Delete a contact and its email/phone records       |
| GET    | `/api/contacts/export` | Download all of the user's contacts as CSV       |
| POST   | `/api/contacts/import` | Import contacts from a CSV upload                |

`PUT` replaces the whole contact: `firstName`, `lastName`, `title`, `emails`
and `phones`. Omitted or empty email/phone lists remove all entries. Email
addresses are trimmed, lowercased, and rejected with `400 Bad Request` if the
normalized value exceeds 255 characters. Invalid payloads return `400`, and a
missing or foreign contact returns `404`.

`DELETE` returns `204 No Content` after removing the contact and its associated
email and phone rows. A missing or foreign contact returns `404`.

CSV import/export is available at `GET /api/contacts/export` and
`POST /api/contacts/import` (multipart field `file`). Uploads are limited to
1 MB and 1000 contact rows; exports include all of the user's contacts and are
guarded against CSV injection. See `docs/CSV_IMPORT_EXPORT.md` for the format
and examples.

### Listing, searching and pagination

`GET /api/contacts` returns one page of the authenticated user's contacts. All
parameters are optional:

| Parameter | Default | Rules |
|-----------|---------|-------|
| `page`    | `0`     | zero or greater |
| `size`    | `10`    | 1-100 |
| `search`  | none    | trimmed, non-blank, at most 100 characters |

`search` matches first name, last name, or the combined full name (either
`first last` or `last first`), case-insensitively and on partial text. Search
text is matched literally, so `%` and `_` are treated as normal characters.
Results are always restricted to the authenticated user. Invalid `page`, `size`
or `search` values return `400 Bad Request`.

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/contacts?page=0&size=10&search=Abdul" `
  -Headers @{ Authorization = "Bearer $env:TOKEN" }
```

Response (`200 OK`):

```json
{
  "content": [
    {
      "id": 10,
      "firstName": "Abdul",
      "lastName": "Haseeb",
      "title": "Engineer",
      "emails": [{ "label": "work", "email": "abdul@example.com" }],
      "phones": [{ "label": "mobile", "phone": "9876543210" }],
      "createdAt": "2026-01-01T00:00:00Z"
    }
  ],
  "currentPage": 0,
  "pageSize": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

Update example:

```powershell
Invoke-RestMethod -Method Put `
  -Uri http://localhost:8080/api/contacts/10 `
  -Headers @{ Authorization = "Bearer $env:TOKEN" } `
  -ContentType "application/json" `
  -Body '{
    "firstName": "Janet",
    "lastName": "Smith",
    "title": "Director",
    "emails": [{ "label": "work", "email": "Janet@Work.com" }],
    "phones": [{ "label": "home", "phone": "1234567" }]
  }'
```

Response (`200 OK`):

```json
{
  "id": 10,
  "firstName": "Janet",
  "lastName": "Smith",
  "title": "Director",
  "emails": [{ "label": "work", "email": "janet@work.com" }],
  "phones": [{ "label": "home", "phone": "1234567" }],
  "createdAt": "2026-01-01T00:00:00Z"
}
```

## User profile

`GET /api/users/me` returns the authenticated user's own profile. The user is
identified from the Bearer token; no user id is accepted from the client.
Passwords and token data are never returned.

```powershell
Invoke-RestMethod `
  -Uri http://localhost:8080/api/users/me `
  -Headers @{ Authorization = "Bearer $env:TOKEN" }
```

Response (`200 OK`):

```json
{
  "firstName": "Jane",
  "lastName": "Doe",
  "email": "jane@example.com",
  "phone": "9876543210",
  "createdAt": "2026-01-01T00:00:00Z"
}
```

If the token's account no longer exists, authentication rejects the request
with `401 Unauthorized` before this endpoint runs. The `404 Not Found` from the
profile service applies only when the account disappears after authentication
succeeds.

### Change password

`PUT /api/users/change-password` changes the authenticated user's password.

```json
{
  "currentPassword": "currentSecret1",
  "newPassword": "newSecret123",
  "confirmPassword": "newSecret123"
}
```

- `currentPassword` is verified with BCrypt.
- `newPassword` must match `confirmPassword`, be 8-100 characters, at most 72
  UTF-8 bytes, and differ from the current password.
- Changing the password invalidates existing tokens for the account; see
  `docs/JWT_AUTH.md` for rolling-deployment caveats.
- Passwords are never logged.

Response (`200 OK`):

```json
{ "message": "Password changed successfully" }
```

Invalid input, an incorrect current password, or a reused password returns
`400 Bad Request`; a missing or invalid token returns `401 Unauthorized`.

## Logging

SLF4J + Logback. Logs go to the console and to a rolling file:

- `logs/contact-management.log` (directory overridable with `-DLOG_PATH=...`)
- 10 MB per file, daily + size rotation, 30-day history, 1 GB total cap

Levels: root `INFO`; `com.contactmanager` is `INFO` by default and `DEBUG`
under the `dev` profile (which also enables Hibernate SQL logging).

INFO covers startup, registration, login success, contact changes and password
changes; WARN covers rejected requests and failed login attempts; rejected
bearer tokens are logged at DEBUG; ERROR covers unexpected exceptions
(including authentication user-lookup failures). Passwords, JWT tokens and
contact personal data are never logged.

## Error responses

All errors use the same JSON shape:

```json
{
  "timestamp": "2026-01-01T00:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Contact not found",
  "path": "/api/contacts/99"
}
```

| Status | When |
|--------|------|
| 400 | Validation failure, malformed JSON, invalid request value |
| 401 | Missing or invalid credentials / token |
| 403 | Access denied |
| 404 | Missing or inaccessible resource |
| 409 | Duplicate resource or data conflict |
| 413 | Upload exceeds the 1 MB limit |
| 415 | Unsupported media type |
| 429 | Too many concurrent CSV exports |
| 500 | Unexpected server error |

Unexpected errors are logged server-side. Stack traces, SQL statements, and
database details are never included in responses, and passwords are never
logged.

## Run the frontend

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The dev server proxies `/api` calls to the backend
on port 8080.

The frontend reads the API destination from `VITE_API_BASE_URL` (default `/api`;
see `frontend/.env.example`). It must be `/api` or an absolute `http(s)` URL
ending in `/api`, and requests are restricted to approved `/api` paths. In
production serve the API over HTTPS, and if the frontend and API origins differ,
configure Spring Boot CORS (`app.cors.allowed-origins`) for the frontend origin.

## Build and test

```powershell
cd backend
.\mvnw.cmd clean test

cd ..\frontend
npm run build
```

Backend tests use JUnit 5, Mockito and AssertJ. JaCoCo and SonarQube are
configured as Maven plugins:

```powershell
cd backend
.\mvnw.cmd clean verify
.\mvnw.cmd sonar:sonar
```

See `docs/SONARQUBE.md` for local server setup, token handling and exclusions.
