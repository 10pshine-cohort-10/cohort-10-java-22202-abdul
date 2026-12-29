# JWT Authentication

## Endpoints

| Method | Path                | Auth        | Description |
|--------|---------------------|-------------|-------------|
| POST   | `/api/auth/register`| Public      | Create a user |
| POST   | `/api/auth/login`   | Public      | Email or phone + password, returns a JWT |
| GET    | `/api/health`       | Public      | Health check |
| *      | `/api/**` (others)  | Bearer JWT  | Requires `Authorization: Bearer <token>` |

Requests without a valid token to a protected endpoint get `401` with a JSON body.

## Login

```http
POST /api/auth/login
Content-Type: application/json

{
  "emailOrPhone": "jane@example.com",
  "password": "password123"
}
```

Response:

```json
{
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresIn": 3600
}
```

The identifier may be either the registered email or the registered phone number.
Invalid credentials always return `401 {"status":401,"message":"Invalid credentials"}`
without revealing whether the account exists.

## Token format and expiry

- Algorithm: HS256 (HMAC-SHA256), `sub` = user id, `ver` = token version, `iat` / `exp` claims.
- Default expiry: **1 hour** (`JWT_EXPIRATION_MS=3600000`).
- On expiry the token is rejected and the client must log in again.
- The signature is compared in constant time; tampered or malformed tokens are rejected.

## Token revocation and password changes

- Each token carries a `ver` claim matching the user's stored `token_version`.
- `PUT /api/users/change-password` increments `token_version`, so tokens issued
  before the change are rejected with `401` by `JwtAuthenticationFilter`.
- Revocation is fail-closed: every protected request loads the user to compare
  `token_version`. If the database or transaction fails during that lookup the
  request is rejected with `500` and its handler is not invoked, even if the
  handler might otherwise have succeeded. Public endpoints (`/api/auth/*`,
  `/api/health`) skip this lookup.
- Revocation is enforced only by backend instances that check the stored token
  version. During a rolling deployment or rollback where an older instance
  still serves traffic:
  - pre-change tokens can still be accepted, because older instances do not
    check the stored version;
  - tokens issued by an older instance omit `ver`, which upgraded instances
    read as version 0. Accounts whose password has already changed (stored
    version > 0) receive `401` for those tokens even though login succeeded.
  Keep login and protected traffic on compatible instances during cutover, and
  have clients log in again through the upgraded issuer after cutover or on
  return from rollback. Rotating `JWT_SECRET` invalidates old tokens at
  cutover but does not fix this mismatch for tokens freshly issued by an older
  instance.
- Existing databases must have the `users.token_version` column; otherwise
  login and bearer authentication cannot load the user. See
  `docs/POSTGRESQL_SETUP.md` for the additive migration.

## Environment variables

| Variable            | Purpose                         | Default |
|---------------------|---------------------------------|---------|
| `JWT_SECRET`        | HMAC signing secret (required)  | none    |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds  | `3600000` |

Generate a secret, for example:

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
(-join ($bytes | ForEach-Object { $_.ToString('x2') }))
```

Keep it in the untracked `.env` (or real environment variables). Never commit it.

## Frontend usage (React)

Send the token on every protected request:

```js
await fetch('/api/contacts', {
  headers: { Authorization: `Bearer ${token}` }
});
```

If a request returns `401`, discard the token and redirect to login.

## Client-side token storage trade-offs

| Storage              | Survives refresh | XSS risk | Notes |
|----------------------|------------------|----------|-------|
| In-memory variable   | No               | Lowest   | Safest against XSS, but user is logged out on refresh. |
| `sessionStorage`     | Per tab          | High     | Cleared when the tab closes. Readable by any injected script. |
| `localStorage`       | Yes              | High     | Convenient but any XSS can exfiltrate the token. |
| HttpOnly cookie      | Yes              | Low      | Not readable by JS, but needs CSRF protection and SameSite settings, and complicates CORS. |

Recommended for this project: keep the token in memory (React context) and,
if refresh persistence is needed, use `sessionStorage` as a pragmatic compromise.
Avoid `localStorage` for production if possible, and always serve over HTTPS.
