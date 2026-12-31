# Contact Management System - Frontend

React + Vite frontend for the Contact Management System, built with JavaScript,
React Router, Axios and Bootstrap 5.

## Requirements

- Node.js 20 or later
- Backend running on `http://localhost:8080` (see the root `README.md`)

## Environment variables

Copy `.env.example` to `.env` and set the backend API base URL:

```
VITE_API_BASE_URL=http://localhost:8080/api
```

| Variable             | Default | Purpose                                  |
|----------------------|---------|------------------------------------------|
| `VITE_API_BASE_URL`  | `/api`  | Base URL used by the shared Axios client |

If `VITE_API_BASE_URL` is unset, `src/services/api.js` falls back to `/api`,
which the Vite dev server proxies to `http://localhost:8080`.

### API destination security

The configured API base URL is validated at startup: it must be `/api` or an
absolute `http(s)` URL whose path is `/api` (no credentials, query string,
hash, or protocol-relative URLs). Requests are limited to relative paths under
the approved API roots (`/api/auth`, `/api/users`, `/api/contacts`,
`/api/health`); anything else is rejected before data is sent. The bearer token
is attached only to the protected `/api/users` and `/api/contacts` paths, never
to public auth/health requests or unrelated origins/paths.

### Production requirements

- **HTTPS:** serve the Spring Boot API over HTTPS and set `VITE_API_BASE_URL` to
  that HTTPS URL. Do not run production over plain HTTP.
- **CORS:** when the frontend and API are on different origins, configure Spring
  Boot CORS (`app.cors.allowed-origins` in `backend/src/main/resources/application.yml`)
  to allow only the frontend origin.
- The backend has no logout endpoint; sign-out is client-side only. The JWT
  remains valid until it expires (or the account password changes).

## Scripts

```powershell
npm install
npm run dev       # http://localhost:5173
npm run build
npm run preview
```

## Project structure

```
src/
  assets/      Static assets (images, fonts, ...)
  components/  Reusable UI components (e.g. Navbar)
  context/     React context providers
  hooks/       Custom hooks
  pages/       Route-level pages
  routes/      Route and navigation registry (appRoutes.jsx)
  services/    Axios instance and API service modules
  utils/       Shared helpers
```

### Adding a feature without touching existing files

Routes and Navbar links are driven by `src/routes/appRoutes.jsx`. To add a new
screen:

1. Create the page component in `src/pages/`.
2. Append an entry to `appRoutes` with `path`, `element`, and an optional
   `navLabel` (entries with `navLabel` appear in the Navbar).
3. Add service calls in `src/services/` using the shared `api` instance.

`App.jsx` and `Navbar.jsx` do not need to be modified.
