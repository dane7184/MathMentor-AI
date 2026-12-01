# Development guide

## Prerequisites

| Tool           | Version                | Needed for                                   |
| -------------- | ---------------------- | -------------------------------------------- |
| Docker Desktop | recent, Compose v2     | Running the stack; backend integration tests |
| Node.js        | 20.9+ (24 used)        | Frontend                                     |
| JDK            | 17 or newer            | Running Gradle (it fetches JDK 21 itself)    |
| Python         | 3.10+ (3.12 in Docker) | Math engine                                  |

## Run everything with Docker

```bash
cp .env.example .env      # set POSTGRES_PASSWORD
docker compose up --build -d
docker compose ps
docker compose logs -f backend
docker compose down       # add -v to delete the database volume
```

## Run services individually

Start only the database in Docker, then run the apps on the host for fast reloads.

```bash
docker compose up -d postgres
```

**Math engine** (http://localhost:8000, API docs at `/docs`):

```bash
cd math-engine
python -m venv .venv
.venv/Scripts/python -m pip install -r requirements-dev.txt
.venv/Scripts/python -m uvicorn app.main:app --reload --port 8000
```

On Linux/macOS use `.venv/bin/python`.

**Backend** (http://localhost:8080). It defaults to the database at `localhost:5433` and
the math engine at `localhost:8000`; the database password and the token signing key must
be supplied (the application refuses to start without them):

```powershell
cd backend
$env:DATABASE_PASSWORD = "<POSTGRES_PASSWORD from .env>"
$env:JWT_SECRET = "<JWT_SECRET from .env>"
.\gradlew.bat bootRun
```

```bash
cd backend && DATABASE_PASSWORD=<POSTGRES_PASSWORD from .env> JWT_SECRET=<JWT_SECRET from .env> ./gradlew bootRun
```

**Frontend** (http://localhost:3000). Defaults to the backend at `http://localhost:8080`;
override with `BACKEND_INTERNAL_URL`:

```bash
cd frontend
npm install
npm run dev
```

## Tests

| App         | Command                                   | Notes                                    |
| ----------- | ----------------------------------------- | ---------------------------------------- |
| Backend     | `./gradlew test`                          | Integration tests start PostgreSQL in Docker |
| Math engine | `.venv/Scripts/python -m pytest`          |                                          |
| Frontend    | `npm run lint`, `npm run typecheck`, `npm test`, `npm run build` | Vitest + Testing Library, jsdom |
| Browser     | `npm run test:e2e` (in `frontend/`)       | Playwright, against a running stack      |

## Conventions

- **Database changes** go in a new Flyway file,
  `backend/src/main/resources/db/migration/V<n>__<description>.sql`. Never edit a
  migration that has been applied.
- **Backend endpoints** require a valid access token unless their path is added to
  `SecurityConfig.PUBLIC_ENDPOINTS`. Get the caller with `@AuthenticationPrincipal Jwt jwt`
  and `CurrentUser.id(jwt)`, and scope every query to that id. Report failures by throwing
  `ApiException`; do not build error responses in controllers.
- **Backend API tests** extend `ApiIntegrationTest`, which runs the real security filter
  chain against PostgreSQL; `ApiTestClient.newUser()` gives a signed-in user.
- **The tutor's model** is reached only through the `TutorModel` interface. Tests replace
  it with `@MockitoBean TutorModel` (see `TutorIntegrationTest`); nothing in the test
  suite calls a real model or needs an API key. `AnthropicTutorModelTest` runs the real
  SDK against a local server, which is where to check what a request contains.
- **Anything the model may need computed** goes through `MathEngineTool`. Do not add
  prompts that ask the model to calculate.
- **To try the tutor locally**, set `LLM_PROVIDER=anthropic` and `LLM_API_KEY` in `.env`
  (or as environment variables for `bootRun`). Calls cost money.
- **E-mail** is sent only through the `Mailer` interface, by `AccountEmailService`, on a
  background thread. Tests replace it with `@MockitoBean Mailer` and set
  `mathmentor.mail.host` (see `AccountEmailIntegrationTest`); nothing in the test suite
  opens an SMTP connection. In Compose the `mailpit` service catches every message and
  delivers none: read them at http://localhost:8025. Running the backend outside Docker,
  set `MAIL_HOST=localhost`, `MAIL_PORT=1025`, `MAIL_START_TLS=false` and `MAIL_FROM` to
  use it; without `MAIL_HOST` e-mail is off.
- **Anything stored outside the database for a user** must be removed in
  `AccountDeletionService`. Rows need nothing: give every new table that belongs to a user
  a foreign key to `users` with `ON DELETE CASCADE`, and add the table to
  `AccountDeletionIntegrationTest.TABLES` if it has a `user_id`.
- **Uploaded images** are kept in `backend/data/images` when the backend runs outside
  Docker (git-ignored), and in the `image-data` volume in Compose. Tests replace the
  vision model with `@MockitoBean VisionModel` and write to `build/test-images`.
  `S3ImageStorageTest` starts MinIO in a container.
- **Rate limiting** is switched off in tests (`src/test/resources/application.properties`),
  because they register many users from one address. When adding an endpoint that calls
  the language model or the math engine, add its path to `RateLimitFilter`.
- **CI** (`.github/workflows/ci.yml`) runs the three test suites, then builds the images,
  starts the stack and runs `scripts/smoke_test.py` and the browser tests against it. Run
  both locally after `docker compose up` to check a change end to end.
- **Configuration** is read from environment variables. Add new ones to `.env.example`,
  `docker-compose.yml` and the README table.
- **Frontend**: Next.js 16 differs from older versions (Cache Components are enabled).
  Check the bundled docs in `frontend/node_modules/next/dist/docs/` before using an API.
  Code is organised by feature under `features/<name>/`; shared pieces go in
  `components/`, `services/`, `lib/` and `types/`. Design-system primitives live in
  `components/ui/`. Style with the token utilities (`bg-card`, `text-muted-foreground`),
  not raw colours; tokens are defined in `app/globals.css`.
- **The formula reference** is static data in `frontend/features/formulas/data.ts`. A
  test typesets every entry, so a formula with invalid LaTeX fails the build; it cannot
  check that a formula is mathematically right, so review additions by hand.
- **Frontend tests** sit next to the file they test as `*.test.ts(x)`. jsdom cannot run
  MathLive or compute styles for KaTeX markup, so component tests replace `MathField`
  (and `Tex` where accessible names are queried) with simple stand-ins.
- **Browser requests** go through `api()` in `frontend/lib/api.ts`, which calls
  `/api/backend/...` on the Next.js server; that attaches the user's token and calls the
  backend. Do not expose the backend URL or a token to browser code, and do not fetch
  user data in Server Components: they cannot update the session cookies when a token is
  refreshed.
- **A screen that needs an account** wraps its content in `<SignedIn reason="...">`, which
  shows a sign-in prompt to anyone else. Pass it elements, not a function: pages are
  Server Components and cannot hand functions to Client Components.
- **Browser tests** are Playwright tests in `frontend/e2e/*.spec.ts`. They drive the real
  application and start nothing themselves: run `docker compose up --build -d`, then
  `npm run test:e2e` in `frontend/` (once: `npx playwright install chromium`). Each run
  registers five `e2e-test-*@example.com` accounts and leaves four behind, and uses a
  good half of the sign-in rate limit, so a second run within a minute can be refused
  with "Too many requests". `account-email.spec.ts` reads the links from the mail
  catcher and is skipped when there is none. Tests start
  signed in as the account `e2e/auth.setup.ts` creates; type into a math editor with
  `typeMath` from `e2e/helpers.ts`, not a click and `keyboard.type`. They send nothing to
  the language model, so they pass with or without one configured; photo input and the
  tutor's replies still need checking by hand.
- **Math engine**: routers in `app/api/routes`, calculation code in `app/services`,
  request/response models in `app/schemas`. Never `eval()` user input.
- **Adding an engine operation**: write a handler in `services/operations.py`, register it
  in `_HANDLERS` and `OPERATIONS`, add it to the `Operation` type in `schemas/compute.py`
  and to the backend's `MathOperation` enum. Every handler must return a `Verification`
  from a check that does not repeat the computation; add that check to
  `services/verification.py` with a test that gives it a wrong answer. If no independent
  check exists, return the result unverified rather than marking it verified.
- **Adding a practice topic**: write a template factory in `services/practice.py` (one
  function per difficulty that returns the question as LaTeX), register it in `_TOPICS`
  and `TOPICS`, add it to `PracticeTopic` in `schemas/compute.py`, to the backend's
  `PracticeTopic` enum and to the `practice_sets_topic_check` constraint (new migration).
  Templates never state an answer; `generate` gets it from `compute` and drops any
  question whose answer is not verified.
- **Engine errors meant for the user** are raised as `MathInputError(code, message)`.
  Computation code can be called directly in tests (`compute(...)`); only the HTTP route
  goes through the worker pool.
