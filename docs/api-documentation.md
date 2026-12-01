# API documentation

Only endpoints that are implemented are listed here. The planned `/api/v1` endpoints
(auth, problems, solutions, tutor, practice, history) are added as each phase ships.

## Backend (`http://localhost:8080`)

### Response envelope

Every `/api/v1` endpoint returns:

```json
{ "success": true, "data": { }, "timestamp": "2026-12-01T06:50:00Z" }
```

On failure, `success` is `false`, `data` is absent and `error` holds
`{ "code": "...", "message": "..." }`.

### `GET /api/v1/system/status`

Probes each dependency and reports the result. Always HTTP 200; read `data.status`.

```json
{
  "success": true,
  "data": {
    "application": "mathmentor-backend",
    "version": "0.1.0",
    "status": "UP",
    "components": {
      "database": { "status": "UP", "detail": "PostgreSQL 17.x" },
      "mathEngine": { "status": "UP", "detail": "v0.1.0, SymPy 1.14.0" }
    }
  },
  "timestamp": "2026-12-01T06:50:00Z"
}
```

`data.status` is `UP` when every component is up, otherwise `DEGRADED`.
Component `status` is `UP` or `DOWN`.

### `GET /actuator/health`

Spring Boot health endpoint, used by the container health check.

## Frontend (`http://localhost:3000`)

### `GET /api/system-status`

Same-origin endpoint for the browser; the Next.js server calls the backend's
`/api/v1/system/status`. Always HTTP 200, never cached.

```json
{ "reachable": true, "status": { "application": "mathmentor-backend", "version": "0.1.0", "status": "UP", "components": { } } }
```

When the backend cannot be reached or answers unexpectedly:

```json
{ "reachable": false, "message": "Backend is unreachable." }
```

## Math engine (`http://localhost:8000`, internal)

Called only by the backend. Interactive docs: `/docs`.

### `GET /health`

Runs a SymPy self-check. `200` when it passes:

```json
{ "status": "ok", "version": "0.1.0", "sympy_version": "1.14.0" }
```

`503` with `"status": "error"` and a `detail` message when it fails.
