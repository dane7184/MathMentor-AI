# MathMentor AI

An AI mathematics tutor that teaches students how to solve problems step by step, with
results computed and verified by a symbolic math engine rather than invented by an LLM.

> **Status: Phase 4 (mathematics engine).** The math engine solves, simplifies, expands,
> factors, differentiates, integrates and evaluates problems written in LaTeX, and checks
> each result independently. The backend exposes this as an authenticated API and stores
> the solutions. The frontend is not connected to it yet: it has no sign-in pages, so the
> workspace still only writes and previews problems. No tutor, image recognition or
> practice yet. See [Roadmap](#roadmap).

## Architecture

```
Browser ──> Next.js frontend (3000)
                 │  server-side fetch
                 v
            Spring Boot REST API (8080) ──> PostgreSQL (5433 on host)
                 │
                 v
            Python math engine (8000, FastAPI + SymPy)
```

| Directory         | What it is                                               |
| ----------------- | -------------------------------------------------------- |
| `frontend/`       | Next.js 16 (App Router), TypeScript, Tailwind CSS 4, MathLive, KaTeX |
| `backend/`        | Spring Boot 4.2, Java 21, Gradle, JPA, Flyway            |
| `math-engine/`    | FastAPI + SymPy microservice, called only by the backend |
| `infrastructure/` | Shared infrastructure files                              |
| `docs/`           | Architecture, database, API and development docs         |

More detail: [docs/architecture.md](docs/architecture.md).

## Quick start (Docker)

Requirements: Docker Desktop (or Docker Engine with Compose v2).

```bash
cp .env.example .env          # PowerShell: Copy-Item .env.example .env
# edit .env: set POSTGRES_PASSWORD and JWT_SECRET (openssl rand -base64 48)
docker compose up --build -d
docker compose ps             # all four services should become "healthy"/"running"
```

Then open:

| Service        | URL                                         | Notes                               |
| -------------- | ------------------------------------------- | ----------------------------------- |
| Landing page   | http://localhost:3000                       | What the product is                 |
| Dashboard      | http://localhost:3000/dashboard             | Recent work, live service status    |
| Workspace      | http://localhost:3000/workspace             | Math editor with live preview       |
| Backend status | http://localhost:8080/api/v1/system/status  | Probes PostgreSQL and math engine   |
| Backend health | http://localhost:8080/actuator/health       | Used by the container health check  |
| Math engine    | http://localhost:8000/health                | Loopback only; docs at `/docs`      |
| PostgreSQL     | `localhost:5433`                            | Loopback only; database `mathmentor`|

Stop with `docker compose down` (add `-v` to also delete the database volume).

## Environment variables

All configuration comes from `.env` (see [.env.example](.env.example)).

| Variable                | Required | Default                 | Used by                     |
| ----------------------- | -------- | ----------------------- | --------------------------- |
| `POSTGRES_DB`           | yes      | –                       | postgres, backend           |
| `POSTGRES_USER`         | yes      | –                       | postgres, backend           |
| `POSTGRES_PASSWORD`     | yes      | –                       | postgres, backend           |
| `JWT_SECRET`            | yes      | –                       | backend (signs access tokens; 32+ characters) |
| `POSTGRES_HOST_PORT`    | no       | `5433`                  | host port for PostgreSQL    |
| `BACKEND_HOST_PORT`     | no       | `8080`                  | host port for the API       |
| `MATH_ENGINE_HOST_PORT` | no       | `8000`                  | host port for the engine    |
| `FRONTEND_HOST_PORT`    | no       | `3000`                  | host port for the frontend  |
| `CORS_ALLOWED_ORIGINS`  | no       | `http://localhost:3000` | backend                     |
| `MATH_ENGINE_LOG_LEVEL` | no       | `INFO`                  | math engine                 |
| `MATH_ENGINE_COMPUTE_TIMEOUT_SECONDS` | no | `10`            | math engine (time limit per computation) |
| `MATH_ENGINE_COMPUTE_WORKERS` | no   | `2`                     | math engine (computations in parallel) |
| `MATH_ENGINE_COMPUTE_MEMORY_LIMIT_MB` | no | `1024`          | math engine (memory cap per computation) |

Variables for the LLM provider and file storage are listed in `.env.example` as reserved;
nothing reads them yet.

## Running tests

```bash
# Backend (the integration test needs Docker running, for Testcontainers)
cd backend && ./gradlew test            # Windows: .\gradlew.bat test

# Math engine
cd math-engine
python -m venv .venv
.venv/Scripts/python -m pip install -r requirements-dev.txt   # Linux/macOS: .venv/bin/python
.venv/Scripts/python -m pytest

# Frontend
cd frontend && npm ci && npm run lint && npm run typecheck && npm test && npm run build
```

Running each service without Docker is covered in
[docs/development-guide.md](docs/development-guide.md).

## Roadmap

1. **Project initialization** – done
2. **Frontend foundation** (design system, landing page, dashboard, math workspace) – done
3. **Backend foundation** (authentication, entities, REST API, migrations) – done
4. **Mathematics engine** (SymPy operations, verification) – done
5. AI tutor (provider abstraction, structured solutions, tutor chat)
6. Image recognition
7. Learning features (history, practice, formula assistant, graphs)
8. Finalization (tests, CI/CD, production deployment)
