# MathMentor AI

An AI mathematics tutor that teaches students how to solve problems step by step, with
results computed and verified by a symbolic math engine rather than invented by an LLM.

> **Status: all roadmap phases built, and the web application uses them.** Sign in, write
> a problem, and solve it step by step with every result checked by the math engine; graph
> it, practise, and browse your history. A forgotten password is reset by an e-mailed link. Tests run in CI on every push and there is a
> production setup with TLS and rate limiting ([docs/deployment.md](docs/deployment.md)).
>
> The tutor (explanations and chat) and photo input are built but switched off until a
> language-model API key is configured, and have not yet been run against a real model.

## Architecture

```
Browser ──> Next.js frontend (3000)        keeps the session in httpOnly cookies
                 │  server-side fetch, with the user's access token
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
| `infrastructure/` | Reverse proxy configuration for production               |
| `scripts/`        | `smoke_test.py`: end-to-end check of a running stack     |
| `.github/workflows/` | CI on every push; image publishing on version tags    |
| `docs/`           | Architecture, database, API and development docs         |

More detail: [docs/architecture.md](docs/architecture.md). Running it on a server:
[docs/deployment.md](docs/deployment.md).

## Quick start (Docker)

Requirements: Docker Desktop (or Docker Engine with Compose v2).

```bash
cp .env.example .env          # PowerShell: Copy-Item .env.example .env
# edit .env: set POSTGRES_PASSWORD and JWT_SECRET (openssl rand -base64 48)
docker compose up --build -d
docker compose ps             # all five services should become "healthy"/"running"
```

Then open:

| Service        | URL                                         | Notes                               |
| -------------- | ------------------------------------------- | ----------------------------------- |
| Landing page   | http://localhost:3000                       | What the product is                 |
| Sign in        | http://localhost:3000/login · `/register`   | Create an account first             |
| Mail catcher   | http://localhost:8025                       | Every message the backend "sent": reset and confirmation links. Loopback only |
| Workspace      | http://localhost:3000/workspace             | Write, solve step by step, graph    |
| History        | http://localhost:3000/history               | Your problems and their solutions   |
| Practice       | http://localhost:3000/practice              | Generated questions, progress       |
| Tutor          | http://localhost:3000/tutor                 | Chat (needs a language model)       |
| Formulas       | http://localhost:3000/formulas              | Searchable formula reference        |
| Dashboard      | http://localhost:3000/dashboard             | Recent work, live service status    |
| Account        | http://localhost:3000/account               | Your details; delete your account   |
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
| `LLM_PROVIDER`          | no       | `none`                  | backend: `none` (tutor off) or `anthropic` |
| `LLM_API_KEY`           | with a provider | –                | backend (the provider's API key) |
| `LLM_MODEL`             | no       | `claude-opus-5-5`       | backend (tutor model)       |
| `LLM_VISION_MODEL`      | no       | same as `LLM_MODEL`     | backend (model that reads photos) |
| `LLM_EFFORT`            | no       | `medium`                | backend (effort per chat reply) |
| `LLM_REFUSAL_FALLBACK`  | no       | `true`                  | backend (retry declined requests on the provider's fallback model) |
| `MAIL_HOST`             | no       | –                       | backend: SMTP server for password reset and address verification; empty switches both off. `.env.example` sets the development mail catcher |
| `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_START_TLS` | no | `587`, –, –, `true` | backend (how to reach that server) |
| `MAIL_FROM`             | with a mail host | –               | backend (the sender's address) |
| `APP_URL`               | no       | `http://localhost:3000` | backend (where links in messages point) |
| `STORAGE_TYPE`          | no       | `filesystem`            | backend: `filesystem` (a Docker volume) or `s3` |
| `STORAGE_BUCKET`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` | with `s3` | – | backend (the bucket must exist) |
| `STORAGE_ENDPOINT`      | no       | AWS                     | backend (set for MinIO and other S3-compatible services) |
| `STORAGE_REGION`        | no       | `us-east-1`             | backend                     |
| `POSTGRES_HOST_PORT`    | no       | `5433`                  | host port for PostgreSQL    |
| `BACKEND_HOST_PORT`     | no       | `8080`                  | host port for the API       |
| `MATH_ENGINE_HOST_PORT` | no       | `8000`                  | host port for the engine    |
| `FRONTEND_HOST_PORT`    | no       | `3000`                  | host port for the frontend  |
| `CORS_ALLOWED_ORIGINS`  | no       | `http://localhost:3000` | backend                     |
| `MATH_ENGINE_LOG_LEVEL` | no       | `INFO`                  | math engine                 |
| `MATH_ENGINE_COMPUTE_TIMEOUT_SECONDS` | no | `10`            | math engine (time limit per computation) |
| `MATH_ENGINE_COMPUTE_WORKERS` | no   | `2`                     | math engine (computations in parallel) |
| `MATH_ENGINE_COMPUTE_MEMORY_LIMIT_MB` | no | `1024`          | math engine (memory cap per computation) |

### Switching the tutor and photo reading on

Set `LLM_PROVIDER=anthropic` and `LLM_API_KEY=<your key>` in `.env`, then
`docker compose up -d backend`. Each explanation, each chat reply and each uploaded photo
is a paid API call, so do not expose it publicly with a key configured unless the rate
limits below suit you.

### Rate limits

Sign-in endpoints, and the ones that send or accept e-mailed links, are limited per client
address, and the endpoints that call the language model or the math engine per user
(`RATE_LIMIT_*` in `.env.example`; 20, 20 and 60 requests a minute by default). Over the limit the API answers `429` with `Retry-After`.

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

# The whole stack, once it is running (docker compose up)
python scripts/smoke_test.py
cd frontend && npx playwright install chromium && npm run test:e2e   # in a real browser
```

CI runs all of these on every push and pull request.

Running each service without Docker is covered in
[docs/development-guide.md](docs/development-guide.md).

## Roadmap

1. **Project initialization** – done
2. **Frontend foundation** (design system, landing page, dashboard, math workspace) – done
3. **Backend foundation** (authentication, entities, REST API, migrations) – done
4. **Mathematics engine** (SymPy operations, verification) – done
5. **AI tutor** (provider abstraction, structured solutions, tutor chat) – done
6. **Image recognition** – done
7. **Learning features** (history, practice, formula assistant, graphs) – done
8. **Finalization** (tests, CI/CD, production deployment) – done

After the roadmap, the web application was connected to the API: sign-in, solving,
graphs, history, practice, tutor chat and photo input. What is still missing is listed
under "Known limits" in [docs/deployment.md](docs/deployment.md).
