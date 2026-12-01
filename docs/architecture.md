# Architecture

## Overview

MathMentor AI is a monorepo with three deployable applications and one database.

```
Next.js frontend
    │
    v
Spring Boot REST API ──── PostgreSQL
    │
    ├── (Phase 5) AI provider   – explanations, hints, topic detection
    ├── (Phase 6) Image storage – S3-compatible
    └── Python math engine      – SymPy calculations and verification
```

| Component    | Responsibility                                                              |
| ------------ | --------------------------------------------------------------------------- |
| Frontend     | UI only. Talks to the backend; never to the math engine, database or LLM.   |
| Backend      | The single entry point: auth, business logic, persistence, orchestration.   |
| Math engine  | Symbolic calculation and verification. Stateless. Called only by the backend.|
| PostgreSQL   | System of record. Schema owned by Flyway migrations in the backend.         |

The core rule of the product is that **calculation results come from the math engine and
explanations come from the AI**; an AI explanation is never treated as proof of a result.
The backend is where those two are combined and validated.

## What exists after Phase 1

- `GET /health` on the math engine runs a real SymPy calculation (solves `2x + 5 = 15`)
  and returns 503 if it does not get `x = 5`.
- `GET /api/v1/system/status` on the backend probes PostgreSQL and the math engine on
  every call and reports each as `UP`/`DOWN`, with an overall `UP`/`DEGRADED`.
- The frontend home page renders that status server-side.

This gives one verified request path through every service, which later features build on.

## Backend package layout

Packages are organised by feature, each containing its own controller, service,
repository, DTOs and entities as they are added:

```
com.mathmentor
├── config/       configuration properties, CORS
├── common/       ApiResponse envelope (exception handling arrives in Phase 3)
├── system/       system status endpoint
└── mathengine/   HTTP client for the Python service
```

`security/`, `auth/`, `user/`, `problem/`, `solution/`, `tutor/`, `practice/` and
`storage/` are created in the phase that implements them, rather than as empty packages.

## Decisions

**Dockerfiles live with each app.** `frontend/`, `backend/` and `math-engine/` each have
their own `Dockerfile`; `docker-compose.yml` at the root wires them together.
`infrastructure/docker/` is reserved for shared files.

**Java 21 via Gradle toolchain.** The build declares a Java 21 toolchain and uses the
foojay resolver, so Gradle downloads JDK 21 if the machine only has another version.
Developers do not need to install or select a JDK by hand.

**Flyway owns the schema.** Hibernate runs with `ddl-auto: validate`, so the schema only
changes through versioned SQL migrations in `backend/src/main/resources/db/migration`.

**The frontend reaches the backend server-side.** Server components call the backend using
`BACKEND_INTERNAL_URL`, which is read at request time. One built image therefore works in
any environment and no backend address is baked into browser JavaScript. Browser-side
calls (needed from Phase 2) will go through the same origin or a public API URL.

**Math engine and PostgreSQL publish on loopback only.** Their host ports bind to
`127.0.0.1`; they are for local debugging, not for other machines on the network.

**PostgreSQL uses host port 5433.** This avoids clashing with a locally installed
PostgreSQL on 5432. Inside the Compose network the port is still 5432.

**Spring Security is not on the classpath yet.** Adding it locks every endpoint by
default; it is introduced together with JWT authentication in Phase 3.

**Not included yet, on purpose:** Redis (optional in the brief; add when rate limiting or
caching needs it), NumPy/SciPy (add with the first operation that needs them), shadcn/ui,
MathLive, KaTeX, TanStack Query (Phase 2), GitHub Actions (Phase 8).
