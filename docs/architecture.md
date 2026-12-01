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

## What exists after Phase 2

The frontend has three pages and the pieces they share:

| Route        | What it does                                                                 |
| ------------ | ---------------------------------------------------------------------------- |
| `/`          | Landing page. Marks each feature as available or planned.                     |
| `/dashboard` | Entry to the workspace, saved expressions, live service status.               |
| `/workspace` | MathLive editor, KaTeX preview, LaTeX source, examples, saved expressions. `?expr=<LaTeX>` preloads the editor. |
| `/api/system-status` | Route handler the browser polls; it calls the backend server-side.    |

Nothing is solved yet: the workspace produces LaTeX and stops there. Solving connects in
Phase 4 (engine operations) and Phase 5 (explanations).

## What exists after Phase 3

The backend has accounts, authentication and the first resource API. See
[api-documentation.md](api-documentation.md) for the endpoints and
[database-design.md](database-design.md) for the schema.

- **Accounts**: register, sign in, refresh, sign out, read and update the own profile.
- **Problems**: create, list, read and delete saved problems, private to their owner.
- **Schema** for solutions, tutor chat and practice, with entities and repositories but no
  endpoints: nothing produces that data until Phases 4, 5 and 7.
- **One error format**: every failure, including security failures and unknown paths, is
  returned in the `ApiResponse` envelope with a stable `error.code`.

The frontend does not call any of this yet. Saved expressions still live in the browser;
moving them to `/api/v1/problems` needs sign-in pages, which are not built.

## Frontend layout

```
frontend/
├── app/
│   ├── (marketing)/   landing page, with the public header and footer
│   ├── (app)/         dashboard and workspace, inside the app shell (sidebar)
│   ├── api/           route handlers (same-origin endpoints for the browser)
│   ├── layout.tsx     fonts, theme script, providers
│   └── globals.css    design tokens
├── components/ui/     design-system primitives: Button, Card, Badge, Skeleton
├── components/        shared pieces: Tex, Logo, ThemeToggle, AppNav, StatusBadge
├── features/<name>/   one folder per feature (system-status, workspace)
├── hooks/  lib/  services/  types/
```

**Design tokens.** Colours, radii and fonts are CSS variables in `app/globals.css`, exposed
to Tailwind through `@theme`. Components use the semantic utilities (`bg-card`,
`text-muted-foreground`, `bg-primary`); raw colour values stay in that one file. Light and
dark values are both defined there.

**Theme.** An inline script in the root layout sets `data-theme` on `<html>` before first
paint, from the saved choice or the OS preference, so there is no flash. Tailwind's `dark:`
variant is bound to that attribute.

## Backend package layout

Packages are organised by feature, each containing its own controller, service,
repository, DTOs and entities as they are added:

```
com.mathmentor
├── config/       configuration properties, JPA auditing
├── common/       ApiResponse envelope, exception handling, base entities, paging
├── security/     filter chain, JWT encoder/decoder, access tokens, CORS
├── auth/         register / login / refresh / logout, refresh tokens
├── user/         accounts and the profile endpoint
├── problem/      saved problems (CRUD)
├── solution/     solutions and their steps   (entities only until Phase 4)
├── tutor/        chat sessions and messages  (entities only until Phase 5)
├── practice/     practice sets and attempts  (entities only until Phase 7)
├── system/       system status endpoint
└── mathengine/   HTTP client for the Python service
```

`storage/` is created in the phase that implements it.

An aggregate owns its children through JPA relations (`Solution` → steps, `PracticeSet` →
questions), so they are saved and deleted together. References between aggregates are
plain ids (`Problem.userId`, `Solution.problemId`); ownership is enforced by scoping every
query to the user id, and cascading deletes are done by the database's foreign keys.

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
calls go through same-origin route handlers under `app/api/`, which make the backend call
on the server. TanStack Query manages those requests in the browser.

**Math engine and PostgreSQL publish on loopback only.** Their host ports bind to
`127.0.0.1`; they are for local debugging, not for other machines on the network.

**PostgreSQL uses host port 5433.** This avoids clashing with a locally installed
PostgreSQL on 5432. Inside the Compose network the port is still 5432.

**Access token plus rotating refresh token.** Sign-in returns a JWT access token (HS256,
15 minutes, carries the user id and role) and an opaque refresh token (30 days). The API
is stateless: it reads `Authorization: Bearer <token>` and keeps no session. A refresh
token works once; using it returns a new pair. If a used token is presented again it has
been copied, so all of that user's refresh tokens are revoked. Only SHA-256 hashes of
refresh tokens are stored, and passwords are hashed with bcrypt.

**Tokens are returned in the response body, not set as cookies.** The planned consumer is
the Next.js server, which will keep them in an httpOnly cookie of its own and attach the
access token when it calls the backend, so tokens never reach browser JavaScript. With no
cookies involved, CSRF protection is switched off in the backend.

**Deny by default.** Every endpoint needs a valid access token unless it is listed in
`SecurityConfig.PUBLIC_ENDPOINTS` (auth, system status, health).

**Other users' data is "not found", not "forbidden".** Lookups are scoped to the caller,
so the API does not reveal whether an id belonging to someone else exists.

**No rate limiting yet.** Login and registration are not throttled. This must be added
before the API is exposed publicly (it is the reason Redis is in the brief).

**UI primitives are written in the shadcn/ui style, by hand.** `components/ui/` uses the
same building blocks as shadcn/ui (class-variance-authority, tailwind-merge, Radix Slot)
and the same token names, so components generated by the shadcn CLI drop in alongside
them. There is no `components.json`; add one with `npx shadcn init` if the CLI is wanted.

**MathLive edits, KaTeX displays.** MathLive is a browser-only custom element, so it is
imported after mount (`features/workspace/components/math-field.tsx`) and falls back to a
LaTeX text box if it fails to load. Everything read-only is typeset by KaTeX through
`components/tex.tsx`, which also works in Server Components. Both use the same fonts.

**Saved expressions stay in the browser.** Until accounts exist (Phase 3) the workspace
saves to `localStorage` (`lib/recent-expressions.ts`). Nothing is sent to the backend.

**Not included yet, on purpose:** Redis (optional in the brief; add when rate limiting or
caching needs it), NumPy/SciPy (add with the first operation that needs them), GitHub
Actions (Phase 8).
