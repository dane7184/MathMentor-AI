# Architecture

## Overview

MathMentor AI is a monorepo with three deployable applications and one database.

```
Next.js frontend
    │
    v
Spring Boot REST API ──── PostgreSQL
    │
    ├── AI provider             – explanations, hints, topic detection
    ├── Image storage           – a directory, or an S3-compatible bucket
    └── Python math engine      – SymPy calculations and verification
```

| Component    | Responsibility                                                              |
| ------------ | --------------------------------------------------------------------------- |
| Frontend     | UI, and the browser's session. Its server holds the user's tokens and calls the backend; it never talks to the math engine, database or LLM. |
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
- **Schema** for solutions, tutor chat and practice. Solutions got their endpoints in
  Phase 4, chat in Phase 5 and practice in Phase 7.
- **One error format**: every failure, including security failures and unknown paths, is
  returned in the `ApiResponse` envelope with a stable `error.code`.

The web application uses all of it; see "The web application and the API" below. The
workspace's "Save" list is separate: it still lives in the browser, for visitors without
an account.

## What exists after Phase 4

The math engine computes, and the backend stores what it computes.

```
POST /api/v1/problems/{id}/solutions  { "operation": "SOLVE" }
   backend ── POST /v1/compute { operation, latex } ──> math engine
                                                          parse LaTeX → SymPy
                                                          compute
                                                          check the result independently
   backend <── result, steps, verified, how it was checked ──
   stores a Solution with its steps, returns it
```

- **Operations**: solve (equations and inequalities, over the real numbers), simplify,
  expand, factor, differentiate, integrate, and evaluate (arithmetic, a derivative,
  an integral, a limit or a sum written out in the problem).
- **Verification**: every result carries `verified` and a sentence saying how it was
  checked. See the decision below.
- **Steps**: linear and quadratic equations get worked steps, each checked. Every other
  problem gets a single step: the result.
- **In the web application** this is the workspace's "Work it out" panel.

## What exists after Phase 5

The tutor: a language model that explains and converses, and never computes.

- **Explanations.** `POST .../solutions/{id}/explanation` gives the model a solution the
  engine produced and stores what it says: an explanation per step, the concepts involved,
  and the problem's topic.
- **Chat.** A tutor session is a stored conversation, optionally about one problem. The
  model sees the conversation, the problem, the engine's solutions of it, and a `compute`
  tool backed by the math engine.
- **Off by default.** With `LLM_PROVIDER=none` both features answer `503 AI_NOT_CONFIGURED`
  and everything else works.
- **Not run against a real model yet.** No API key was available while this was built. The
  Claude integration is tested against a local server that plays the Messages API, which
  checks the requests sent and how each kind of reply is handled, but not how well the
  model tutors. Expect to tune the prompts once it runs for real.
- **In the web application**: "Explain the steps" on a solution, and the Tutor section.

## What exists after Phase 6

A student can upload a photo of a problem and get it back as LaTeX to check.

```
POST /api/v1/images  (multipart, one image)
   validate: size, and format from the file's own bytes
   vision model: transcribe to LaTeX          (does not solve)
   store the image; save a row describing it
   math engine: POST /v1/inspect              (can it read the LaTeX? what kind of problem?)
   return the transcription, the model's note, and the engine's verdict
then, after the student has checked or corrected the LaTeX:
POST /api/v1/problems  { inputLatex, imageId }   → a problem with source IMAGE
```

- **Off without a model.** With `LLM_PROVIDER=none`, uploads answer `503 AI_NOT_CONFIGURED`
  and nothing is stored.
- **Not run against a real model yet**, like the tutor: tested against a local stand-in
  for the API. How accurately it reads handwriting is unknown.
- **In the web application**: "Use a photo" in the workspace, which puts the reading
  into the editor for the student to check.

## What exists after Phase 7

- **Practice.** The engine generates questions on six topics at three difficulties, with
  answers it has computed and verified, and marks a student's answer by mathematics, not
  by text. The backend stores sets and attempts, hides each answer until the question is
  solved or three attempts have been used, and reports progress per topic.
- **Graphs.** The engine samples a function of one variable over a range; the backend
  passes that on. Drawing is left to the client.
- **Formula reference.** A page in the frontend (`/formulas`) with a curated, searchable
  list of standard formulas. It is static data and needs no sign-in.
- **History** has no new code: it is the existing lists of problems, their solutions,
  tutor sessions and practice sets.

All of these have screens in the web application.

## The web application and the API

The browser never calls the backend and never holds a token.

```
Browser ── same-origin request, session cookies ──> Next.js server
                                                      /api/auth/login, /register, /logout
                                                      /api/backend/<path>  ──> backend /api/v1/<path>
                                                        + Authorization: Bearer <access token>
```

- **Session.** On sign-in the Next.js server receives the backend's access and refresh
  tokens and stores them in two httpOnly, SameSite=Lax cookies (Secure when served over
  HTTPS). The browser gets the user's profile and nothing else. Page JavaScript cannot
  read the tokens, so a script-injection bug cannot steal them.
- **Proxy.** `/api/backend/[...path]` forwards any request to the backend with the access
  token attached, and relays the answer. The backend's `/auth/*` paths are not reachable
  through it; signing in and out go through `/api/auth/*`, which keep tokens out of
  responses.
- **Refresh.** When the access token has expired, the server exchanges the refresh token
  before making the call and sets the new cookies on the same response. A refresh token
  works once and the backend ends every session if one is used twice, so requests that
  arrive together with the same refresh token share one exchange (`lib/server/session.ts`).
  That sharing is in the memory of one Next.js process: a second frontend instance would
  need a shared store or sticky sessions.
- **Cross-site requests.** Because the session is a cookie, every request that changes
  something is checked to come from this site (the `Origin` header must match the host),
  on top of SameSite.
- **Rate limiting.** The server passes the browser's address on in `X-Forwarded-For`, so
  the backend's per-address limit on sign-in applies to the real client. That only takes
  effect where the backend trusts forwarded headers, which is the production setup. In
  the development Compose file it does not, so there every browser shares one allowance.
- **Data on screen** is fetched in the browser with TanStack Query through the proxy.
  Pages are static shells; a page that needs an account shows a sign-in prompt instead of
  redirecting, and the workspace and formula reference work without one.

Frontend features and the API they use:

| Screen            | Uses                                                                    |
| ----------------- | ----------------------------------------------------------------------- |
| Workspace         | `POST /problems`, `POST /problems/{id}/solutions`, `.../explanation`, `POST /graphs/plot`, `POST /images` |
| History           | `GET /problems`, `GET /problems/{id}`, `.../solutions`, `DELETE /problems/{id}` |
| Practice          | `/practice/options`, `/practice/sets`, `.../attempts`, `/practice/progress` |
| Tutor             | `/tutor/sessions`, `.../messages`                                        |

Graphs are drawn as SVG from the engine's sampled points (`features/graphs`); nothing is
evaluated in the browser. The tutor's replies are rendered as text with LaTeX between
`\(` `\)` and `\[` `\]` typeset, never as HTML.

## Math engine layout

```
math-engine/app
├── api/routes/     health, compute (HTTP only; no mathematics)
├── schemas/        request and response models
└── services/
    ├── latex.py         LaTeX → SymPy, with the input checks
    ├── operations.py    one handler per operation; `compute` and `inspect` are the entry points
    ├── practice.py      question templates, and marking of answers
    ├── plotting.py      sampling a function for a graph
    ├── tasks.py         the named tasks a worker process can run
    ├── verification.py  the independent checks
    ├── steps.py         worked steps for linear and quadratic equations
    └── worker.py        process pool that enforces the time and memory limits
```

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
├── auth/         register / login / refresh / logout, refresh tokens, password reset
│                 and address verification by e-mailed link
├── mail/         Mailer (the interface everything sends mail through) and SMTP
├── user/         accounts and the profile endpoint
├── problem/      saved problems (CRUD)
├── solution/     solutions and their steps, created by the math engine
├── ai/           TutorModel (the provider abstraction) and its implementations
├── tutor/        explanations of solutions, chat sessions, the engine tool
├── image/        uploading photos of problems and reading them as LaTeX
├── storage/      ImageStorage and its implementations (directory, S3)
├── practice/     practice sets, attempts and progress
├── graph/        sampling a function for plotting
├── ratelimit/    per-minute request limits
├── system/       system status endpoint
└── mathengine/   HTTP client for the Python service (health, compute)
```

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

**Tokens are returned in the response body, not set as cookies.** The consumer is the
Next.js server, which keeps them in httpOnly cookies of its own and attaches the access
token when it calls the backend, so tokens never reach browser JavaScript. The backend
itself sees no cookies, so CSRF protection is switched off there; the Next.js server,
which does use cookies, checks the origin of requests.

**Deny by default.** Every endpoint needs a valid access token unless it is listed in
`SecurityConfig.PUBLIC_ENDPOINTS` (auth, system status, health).

**Other users' data is "not found", not "forbidden".** Lookups are scoped to the caller,
so the API does not reveal whether an id belonging to someone else exists.

**Rate limiting is per minute and in memory.** `RateLimitFilter` limits sign-in endpoints
per client address, and the endpoints that call the language model or the math engine per
user; reads are not limited. Counters live in the backend process, which is correct for
one instance only. Running several needs a shared store such as Redis, which is why it is
in the brief. Behind the production proxy the client address comes from
`X-Forwarded-For` (`FORWARD_HEADERS_STRATEGY=native`); exposed directly, that setting must
stay off or clients could forge their address.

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

**A result is "verified" only if a different method confirms it.** Recomputing with the
same algorithm proves nothing, so each kind of result has its own check: roots are
substituted into the original equation; solution sets that cannot be listed (intervals,
no solution, all reals) are tested at values inside and outside them, including next to
each boundary; a derivative is compared with numerical differentiation; an antiderivative
is differentiated and compared with the integrand; a definite integral is compared with
numerical quadrature; a limit with values near the point; a finite sum with its terms
added one by one; a rewritten expression with the original at sample values. When no
check applies (an infinite series, a result with free parameters) the result is still
returned, marked `verified: false` with the reason. The checks have their own tests that
feed them wrong answers.

**The engine reads LaTeX with a parser, never `eval`.** SymPy's ANTLR grammar does the
parsing. It is lenient in ways that would produce confident wrong answers (it drops a
trailing `+`, and turns an unknown command into a variable), so `latex.py` rejects input
that is unfinished or not fully understood instead of guessing. `e` is Euler's number,
`\pi` the constant, decimals become exact fractions, and equations are solved over the
real numbers.

**Computations run in worker processes with limits.** A short input can keep SymPy busy
indefinitely, and a thread cannot be stopped. Each computation runs in a long-lived worker
process; one that exceeds the time limit (10 s by default) is killed and replaced, and the
caller gets `COMPUTATION_TIMEOUT`. Workers also have a memory cap on Linux. The backend
waits 15 s for the engine, so the engine's own answer always arrives first.

**The backend never does mathematics.** `SolutionService` passes the problem to the engine
and stores the answer unchanged. An engine rejection becomes HTTP 422 with the engine's
error code and nothing is stored; an unreachable engine becomes 503.

**The model writes words; it cannot change mathematics.** For an explanation the model is
given the engine's steps and returns text keyed by step number. Only that text, the
concept names and the topic are stored; expressions, answers and verified flags have no
code path from the model. An answer that does not cover every step is rejected, so a
solution is never half-explained. This does not stop the model from writing a wrong
sentence about a correct step. That risk is reduced by the prompt, not removed.

**In chat, results come from the engine through a tool.** The model is told never to
calculate and is given `compute`, which calls the math engine and reports the result with
its verified flag. Engine errors go back to the model as tool errors so it can tell the
student what could not be computed. This is an instruction the model follows, not a
guarantee: nothing checks a chat reply for numbers the model made up.

**Provider abstraction: `TutorModel`.** The application depends on one interface with two
operations, structured generation and a chat reply that may call tools. The provider runs
its own tool loop and calls back into the application for each tool call, because the
loop has to carry provider-specific state between turns (Claude's thinking blocks must be
sent back unchanged). `AnthropicTutorModel` uses the official Anthropic Java SDK;
`DisabledTutorModel` is used when no provider is set. Adding a provider means one new
class and one case in `AiConfig`.

**Model settings.** The default model is `claude-opus-5-5`. Thinking is adaptive (that
model does not allow turning it off) and depth is set by `LLM_EFFORT`. Requests opt into
the provider's server-side refusal fallback, so a request its safety filter declines is
retried on its recommended fallback model; `LLM_REFUSAL_FALLBACK=false` turns that off for
models that do not support it. A reply that is refused anyway becomes `422 AI_DECLINED`,
and a provider failure `503 AI_UNAVAILABLE`.

**A failed tutor call stores nothing.** A chat message is saved together with its reply,
after the model has answered, so a failure leaves the conversation as it was and the
student can send the message again. Model calls run outside database transactions.

**Chat limits.** A message is at most 4000 characters, a session holds at most 200
messages, and the model is shown the latest 40. There is no summarising of older
messages and no per-user spending limit.

**A transcription is a suggestion the student confirms.** A vision model can misread a
digit or an exponent, and a misread problem solved correctly is a wrong answer that looks
verified. So an upload never creates a problem by itself: it returns the LaTeX for the
student to check, with any doubt the model reported, and the client sends the confirmed
LaTeX back when creating the problem. The stored `recognized_latex` is what the model
read; the problem's `input_latex` is what the student accepted.

**The engine vets the transcription.** After recognition the LaTeX goes to the engine's
`/v1/inspect`, which reads it without solving it and reports its kind, its variables and
the operations that make sense, or the reason it cannot be read. The client can then say
"the engine cannot read this" before the student saves it. If the engine is unreachable
the upload still succeeds and the check is reported as unavailable.

**An upload is what its bytes say it is.** The format is detected from the file's
signature; the file name and declared content type are ignored. Only PNG, JPEG, WebP and
GIF are accepted (no SVG, which can carry script), up to 5 MB. Images are served only to
their owner, with `nosniff` and a sandboxing content security policy.

**Storage keys are generated by the server** (`<user id>/<random id>.<extension>`), never
taken from the request. The filesystem implementation additionally refuses any key that
could resolve outside its directory.

**Storage is behind `ImageStorage`.** The default keeps images in a directory (a Docker
volume in Compose), which suits one server. `STORAGE_TYPE=s3` uses an S3-compatible
bucket through the AWS SDK, for AWS itself or, with `STORAGE_ENDPOINT`, for services such
as MinIO. The bucket is not created by the application.

**Stored files can outlive their rows.** Deleting an image through the API removes its
file. Deleting a user removes their image rows by cascade but not the files, and nothing
cleans those up yet.

**Practice questions come from templates, and their answers from the engine.** A
template writes a question with random numbers; the answer is whatever `compute` returns
for it, and a question is used only if that answer passed its independent check. No
language model is involved, so an answer key cannot be wrong in a way the engine did not
catch. The price is variety: six topics, a handful of question shapes each.

**Answers are marked mathematically.** `x = 2.5` and `x = 5/2` are the same answer;
solutions may come in any order; an antiderivative may differ from the engine's by a
constant. For "expand" and "factor" being equal is not enough: the answer must actually
be expanded, or actually be a complete factorisation. An answer the engine cannot read is
reported as an error and does not use up an attempt.

**An answer is revealed after three attempts or on solving.** Until then the API never
returns it, in any response. A question takes at most ten answers.

**A variable followed by brackets is a product.** The LaTeX parser reads `x(x+1)` as a
function call. Since named functions are not supported, the engine reads it as
`x·(x+1)`, which also lets it read back its own printed results. `f(...)`, `g(...)` and
`h(...)` are still treated as function names and rejected.

**Production is the same containers behind a proxy.** `docker-compose.prod.yml` adds Caddy,
which terminates TLS, serves the web application and passes `/api/v1/*` to the backend.
Nothing else publishes a port. See [deployment.md](deployment.md).

**Not included, on purpose:** Redis (add when a second backend instance needs shared rate
limits), NumPy/SciPy (add with the first operation that needs them).
