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
`{ "code": "...", "message": "..." }`. For `VALIDATION_ERROR` it also has `fields`, a map
of field name to message. Use `error.code` in code; `message` is for people.

| HTTP | `error.code`            | When                                                   |
| ---- | ----------------------- | ------------------------------------------------------ |
| 400  | `VALIDATION_ERROR`      | A field is missing or invalid (see `error.fields`)      |
| 400  | `MALFORMED_REQUEST`     | The body is missing or is not valid JSON                |
| 400  | `INVALID_PARAMETER`     | A path or query parameter has the wrong type            |
| 400  | `PASSWORD_TOO_LONG`     | Password is over 72 bytes in UTF-8                      |
| 401  | `UNAUTHORIZED`          | No access token, or it is invalid, expired, or its account is gone |
| 401  | `INVALID_CREDENTIALS`   | Wrong e-mail or password                                |
| 401  | `INVALID_REFRESH_TOKEN` | Refresh token unknown, expired, revoked or already used |
| 400  | `INVALID_LINK`          | The token from an e-mailed link is unknown, expired or already used |
| 503  | `EMAIL_NOT_CONFIGURED`  | This server has no mail server, so it cannot send links |
| 403  | `FORBIDDEN`             | Signed in, but not allowed                              |
| 403  | `WRONG_PASSWORD`        | Deleting the account was asked for with the wrong password |
| 404  | `NOT_FOUND`             | No such path, or no such resource for this user         |
| 422  | *(math engine codes)*   | The problem cannot be worked out; see [solutions](#post-apiv1problemsproblemidsolutions) |
| 400  | `EMPTY_FILE`            | The uploaded file has no content                        |
| 413  | `FILE_TOO_LARGE` / `CONTENT_TOO_LARGE` | The image is over 5 MB                   |
| 415  | `UNSUPPORTED_IMAGE_TYPE` | The upload is not a PNG, JPEG, WebP or GIF image       |
| 503  | `STORAGE_UNAVAILABLE`   | Image storage could not be reached. Retry later         |
| 409  | `ALREADY_SOLVED`        | The practice question has already been answered correctly |
| 409  | `NO_ATTEMPTS_LEFT`      | The practice question has had ten answers               |
| 409  | `CHAT_SESSION_FULL`     | The tutor session has reached 200 messages; start a new one |
| 422  | `AI_DECLINED`           | The tutor's model declined to answer                    |
| 503  | `MATH_ENGINE_UNAVAILABLE` | The math engine is unreachable, busy or failed. Retry later |
| 503  | `AI_NOT_CONFIGURED`     | No language model is set up on this server              |
| 503  | `AI_UNAVAILABLE`        | The model could not be reached or gave an unusable answer. Retry later |
| 405  | `METHOD_NOT_ALLOWED`    | The path exists but not with this method                |
| 409  | `EMAIL_TAKEN`           | Registering an address that already has an account      |
| 429  | `RATE_LIMITED`          | Too many requests; wait for the seconds in the `Retry-After` header |
| 500  | `INTERNAL_ERROR`        | Unexpected failure; details are in the server log only  |

### Authentication

Send the access token on every request except the ones marked public:

```
Authorization: Bearer <accessToken>
```

Access tokens last 15 minutes. When one expires, exchange the refresh token for a new
pair. A refresh token can be used once; store the new one each time.

### `POST /api/v1/auth/register` (public)

```json
{ "email": "ada@example.com", "password": "at least 8 characters", "displayName": "Ada" }
```

`201` with the same body as login. `email` must be a valid address of at most 254
characters; `password` 8–72 characters; `displayName` 1–80 characters.

### `POST /api/v1/auth/login` (public)

```json
{ "email": "ada@example.com", "password": "..." }
```

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJ...",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "refreshToken": "kq3...",
    "user": { "id": "…", "email": "ada@example.com", "displayName": "Ada", "role": "STUDENT", "emailVerification": "PENDING", "createdAt": "…" }
  },
  "timestamp": "…"
}
```

`expiresIn` is the access token's lifetime in seconds. E-mail is not case-sensitive.
`emailVerification` is `VERIFIED`, `PENDING` (a link was sent and not yet followed) or
`UNAVAILABLE` (this server sends no e-mail). Nothing is refused to an unverified account.

Registering also sends the address a confirmation link, if the server can send e-mail.

### `POST /api/v1/auth/refresh` (public)

```json
{ "refreshToken": "kq3..." }
```

Returns a new pair in the login format and invalidates the token that was sent. Sending a
token that was already used signs the user out everywhere.

### `POST /api/v1/auth/logout` (public)

Same body as refresh. Revokes that refresh token. `204`, also when the token is unknown.
The access token stays valid until it expires (at most 15 minutes).

### `POST /api/v1/auth/password-reset/request` (public)

```json
{ "email": "ada@example.com" }
```

Sends a link to choose a new password, valid for one hour, if the address has an account.
`204` either way, so the answer does not reveal who has an account. At most one message a
minute per account; further requests are accepted and send nothing. `503
EMAIL_NOT_CONFIGURED` when the server cannot send e-mail.

The link is `<APP_URL>/reset-password?token=<token>`.

### `POST /api/v1/auth/password-reset/confirm` (public)

```json
{ "token": "the token from the link", "password": "at least 8 characters" }
```

Sets the password. `204`. Every refresh token of the account is revoked, so it is signed
out everywhere once its access tokens expire (at most 15 minutes), and its address counts
as verified. `400 INVALID_LINK` if the token is unknown, expired or was used; a request
that fails validation does not use the token up.

### `POST /api/v1/auth/email-verification/confirm` (public)

```json
{ "token": "the token from the link" }
```

Marks the address of the token's account as verified. `204`, or `400 INVALID_LINK`. The
link, `<APP_URL>/verify-email?token=<token>`, is valid for seven days.

### `POST /api/v1/users/me/email-verification`

Sends the signed-in user a new confirmation link, which replaces the earlier one. No body.
`204`, also when the address is already verified or a link was sent in the last minute
(nothing is sent then). `503 EMAIL_NOT_CONFIGURED` when the server cannot send e-mail.

### `GET /api/v1/users/me`

The signed-in account, in the `user` format above.

### `PATCH /api/v1/users/me`

```json
{ "displayName": "Ada Lovelace" }
```

Returns the updated account.

### `POST /api/v1/users/me/deletion`

```json
{ "password": "the account's current password" }
```

Deletes the caller's account for good, with its problems and solutions, uploaded images
and their files, practice sets and tutor conversations. `204`. `403 WRONG_PASSWORD`
deletes nothing. Access tokens already issued stay valid until they expire (at most 15
minutes) but open nothing: every endpoint answers `401` or finds no data. The address can
be registered again afterwards.

### `POST /api/v1/problems`

```json
{ "inputLatex": "x^2-5x+6=0", "title": "Optional title", "imageId": null }
```

`201` with the problem. `inputLatex` is required, at most 4000 characters; `title` at most
200. `imageId` is optional: pass the id of an [uploaded image](#post-apiv1images) when the
problem was read from a photo, with `inputLatex` set to the LaTeX the student confirmed.
The problem then has `source: "IMAGE"`.

```json
{ "id": "…", "title": null, "inputLatex": "x^2-5x+6=0", "source": "TYPED", "topic": null, "imageId": null, "createdAt": "…", "updatedAt": "…" }
```

### `GET /api/v1/problems?page=0&size=20`

The caller's problems, newest first. `page` is zero-based; `size` is 1–100 (values outside
the range are clamped).

```json
{ "items": [ { "id": "…" } ], "page": 0, "size": 20, "totalItems": 3, "totalPages": 1 }
```

### `GET /api/v1/problems/{id}` · `DELETE /api/v1/problems/{id}`

Read or delete one problem. Delete returns `204`. A problem that belongs to someone else
is reported as `404`.

### `POST /api/v1/problems/{problemId}/solutions`

Runs a math-engine operation on the problem and stores the result.

```json
{ "operation": "SOLVE", "variable": "x" }
```

`operation` is one of:

| Operation       | Input                          | Result                                          |
| --------------- | ------------------------------ | ----------------------------------------------- |
| `SOLVE`         | An equation or inequality      | The real solutions                              |
| `SIMPLIFY`      | An expression                  | A simpler equal expression                      |
| `EXPAND`        | An expression                  | Brackets multiplied out                         |
| `FACTOR`        | An expression                  | A product of factors                            |
| `DIFFERENTIATE` | An expression                  | Its derivative                                  |
| `INTEGRATE`     | An expression                  | An antiderivative, ending in `+ C`              |
| `EVALUATE`      | Arithmetic, or one derivative, integral, limit or sum written in the problem | Its value |

`variable` is optional. Without it the engine uses the only variable in the problem, or
`x` if there are several and `x` is one of them.

`201`:

```json
{
  "id": "…",
  "problemId": "…",
  "operation": "SOLVE",
  "status": "COMPLETED",
  "inputLatex": "2 x + 5 = 15",
  "variable": "x",
  "resultLatex": "x = 5",
  "verified": true,
  "verification": "The solution satisfies the original equation when substituted back in.",
  "steps": [
    { "number": 1, "description": "On both sides, subtract 5 to bring the numbers to the right.", "expressionLatex": "2 x = 10", "explanation": null, "verified": true },
    { "number": 2, "description": "Divide both sides by 2.", "expressionLatex": "x = 5", "explanation": null, "verified": true }
  ],
  "concepts": [],
  "createdAt": "…"
}
```

- `verified` says whether the answer was confirmed by an independent check, and
  `verification` says how, or why it could not be. **Show an unverified result as
  unverified.**
- `steps` always ends with the answer. Linear and quadratic equations have the working
  before it; other problems have only that one step.
- `explanation` and `concepts` are empty until the solution is
  [explained](#post-apiv1problemsproblemidsolutionssolutionidexplanation).

When the engine cannot work the problem out the response is `422`, nothing is stored, and
`error.code` is one of:

| `error.code`          | Meaning                                                            |
| --------------------- | ------------------------------------------------------------------ |
| `INCOMPLETE_INPUT`    | Unfinished: an empty box, an unclosed bracket, a dangling operator  |
| `INVALID_LATEX`       | Cannot be read as mathematics                                       |
| `UNSUPPORTED_INPUT`   | Understood but not supported (systems, complex numbers, `f(x)`, …)  |
| `NOT_AN_EQUATION`     | `SOLVE` was given an expression                                     |
| `NOT_AN_EXPRESSION`   | Another operation was given an equation or inequality               |
| `NO_VARIABLE`         | The problem has no variable but the operation needs one             |
| `AMBIGUOUS_VARIABLE`  | Several variables and none is `x`; send `variable`                  |
| `UNKNOWN_VARIABLE`    | `variable` does not appear in the problem                           |
| `CANNOT_COMPUTE`      | No closed-form answer, undefined result, or numbers too large       |
| `COMPUTATION_TIMEOUT` | Stopped after the time limit (10 s by default)                      |

`error.message` is written for the student and can be shown as is.

### `GET /api/v1/problems/{problemId}/solutions`

All solutions of the problem, newest first, each in the format above (not paged).

### `GET /api/v1/problems/{problemId}/solutions/{solutionId}`

One solution. `404` if it does not belong to that problem, or the problem to the caller.

### `POST /api/v1/problems/{problemId}/solutions/{solutionId}/explanation`

Asks the tutor to explain a solution. No body. Returns the solution in the usual format
with `steps[].explanation` and `concepts` filled in, and sets the problem's `topic`.
Calling it again replaces the explanations.

The tutor only adds words. `expressionLatex`, `resultLatex` and `verified` are the math
engine's and are never changed by it. Can take several seconds. Fails with
`AI_NOT_CONFIGURED`, `AI_UNAVAILABLE` or `AI_DECLINED`; nothing is stored on failure.

### `POST /api/v1/images`

Uploads a photo of a problem and reads it as LaTeX. `multipart/form-data` with one part
named `file`: a PNG, JPEG, WebP or GIF of at most 5 MB. The format is taken from the file
itself, not from its name or declared type. Can take several seconds.

`201`:

```json
{
  "id": "…",
  "contentType": "image/png",
  "sizeBytes": 48211,
  "recognition": { "containsMath": true, "latex": "2x+5=15", "note": "The 5 could be an S." },
  "engineCheck": {
    "status": "READABLE",
    "inputLatex": "2 x + 5 = 15",
    "kind": "equation",
    "variables": ["x"],
    "operations": ["SOLVE"],
    "errorCode": null,
    "errorMessage": null
  },
  "createdAt": "…"
}
```

- `recognition.latex` is the model's reading. **Show it to the student to confirm or
  correct before creating a problem from it**; `note`, when present, says what to check.
  When `containsMath` is false, `latex` and `engineCheck` are null.
- `engineCheck.status` is `READABLE` (with the problem's `kind`, `variables` and the
  `operations` that make sense for it), `UNREADABLE` (the math engine rejects the LaTeX;
  `errorCode` and `errorMessage` say why, using the engine's codes), or `UNAVAILABLE`
  (the engine could not be asked).
- Nothing is solved, and no problem is created. To save it, call `POST /api/v1/problems`
  with the confirmed LaTeX and this `id` as `imageId`.

Fails with `EMPTY_FILE`, `FILE_TOO_LARGE`, `UNSUPPORTED_IMAGE_TYPE`, `AI_NOT_CONFIGURED`,
`AI_UNAVAILABLE`, `AI_DECLINED` or `STORAGE_UNAVAILABLE`; nothing is kept on failure.

### `GET /api/v1/images/{imageId}`

The same description, with `engineCheck` computed afresh.

### `GET /api/v1/images/{imageId}/content`

The image itself, with its `Content-Type`. This is the one endpoint whose body is not the
JSON envelope. It needs the access token like any other, so an `<img>` tag cannot point at
it directly; fetch it and use an object URL.

### `DELETE /api/v1/images/{imageId}`

Deletes the image and its file. `204`. Problems created from it are kept.

### `POST /api/v1/tutor/sessions`

Starts a conversation with the tutor.

```json
{ "problemId": "…", "title": "Optional title" }
```

Both fields are optional. With `problemId` (one of the caller's problems) the tutor is
told the problem and the engine's solutions of it. `201`:

```json
{ "id": "…", "problemId": "…", "title": null, "createdAt": "…" }
```

### `GET /api/v1/tutor/sessions?page=0&size=20`

The caller's sessions, newest first, paged like problems, without messages.

### `GET /api/v1/tutor/sessions/{sessionId}`

One session with `messages`, oldest first:

```json
{ "id": "…", "problemId": null, "title": "How do I solve 2x+5=15?", "createdAt": "…",
  "messages": [ { "id": "…", "role": "USER", "content": "…", "createdAt": "…" },
                { "id": "…", "role": "ASSISTANT", "content": "…", "createdAt": "…" } ] }
```

### `POST /api/v1/tutor/sessions/{sessionId}/messages`

Sends a message and waits for the tutor's reply (not streamed; it can take several
seconds, longer when the tutor consults the math engine).

```json
{ "content": "How do I start?" }
```

`content` is required, at most 4000 characters. `201`:

```json
{ "userMessage":  { "id": "…", "role": "USER", "content": "How do I start?", "createdAt": "…" },
  "tutorMessage": { "id": "…", "role": "ASSISTANT", "content": "…", "createdAt": "…" } }
```

The tutor writes mathematics as LaTeX between `\(` `\)` and `\[` `\]`. If the tutor cannot
answer (`AI_NOT_CONFIGURED`, `AI_UNAVAILABLE`, `AI_DECLINED`) neither message is stored,
so the same message can be sent again. A session takes at most 200 messages
(`CHAT_SESSION_FULL`).

### `DELETE /api/v1/tutor/sessions/{sessionId}`

Deletes the session and its messages. `204`.

### `GET /api/v1/practice/options`

The topics (`topic` and a display `label`), the difficulties and the largest set size.

### `POST /api/v1/practice/sets`

Generates a set of practice questions.

```json
{ "topic": "LINEAR_EQUATIONS", "difficulty": "EASY", "count": 5 }
```

`topic` is one of `LINEAR_EQUATIONS`, `QUADRATIC_EQUATIONS`, `EXPANDING`, `FACTORING`,
`DERIVATIVES`, `INTEGRALS`; `difficulty` is `EASY`, `MEDIUM` or `HARD`; `count` is 1–10
(5 if omitted). `201`:

```json
{
  "id": "…", "topic": "LINEAR_EQUATIONS", "topicLabel": "Linear equations", "difficulty": "EASY",
  "questionCount": 5, "solvedCount": 0, "createdAt": "…",
  "questions": [
    { "id": "…", "position": 1, "instruction": "Solve for x.", "questionLatex": "2 x + 8 = 6",
      "attempts": 0, "solved": false, "answerLatex": null }
  ]
}
```

`answerLatex` stays null until the question is solved or has had three answers.

### `GET /api/v1/practice/sets?page=0&size=20`

The caller's sets, newest first, paged, with `questionCount` and `solvedCount` but
without `questions`.

### `GET /api/v1/practice/sets/{setId}` · `DELETE /api/v1/practice/sets/{setId}`

One set with its questions and their current state, or delete it (`204`).

### `POST /api/v1/practice/sets/{setId}/questions/{questionId}/attempts`

Answers a question.

```json
{ "answerLatex": "x = -1" }
```

`201`:

```json
{ "correct": false, "attemptNumber": 1, "attemptsLeft": 9, "answerLatex": null }
```

- Answers are marked by their mathematics: `2.5` and `\frac{5}{2}` are the same; several
  solutions can be given in any order, separated by commas; `x =` is optional; an
  antiderivative may omit or include `+ C`. Use `no solution` when there is none.
- "Expand" needs the expanded form and "factor" a complete factorisation; an expression
  that is merely equal is marked wrong.
- An answer that cannot be read as mathematics returns `422` with a math-engine code and
  does not count as an attempt.
- `answerLatex` is the correct answer, present once the question is solved or this was at
  least the third attempt.
- `409 ALREADY_SOLVED` once solved; `409 NO_ATTEMPTS_LEFT` after ten answers.

### `GET /api/v1/practice/progress`

How the caller is doing, per topic (every topic is listed) and in total.

```json
{
  "topics": [ { "topic": "LINEAR_EQUATIONS", "label": "Linear equations",
                "questions": 5, "attempted": 1, "solved": 1, "solvedFirstTry": 0 } ],
  "questions": 20, "attempted": 1, "solved": 1, "solvedFirstTry": 0
}
```

`questions` counts questions generated, `attempted` those answered at least once,
`solved` those eventually answered correctly, `solvedFirstTry` those right first time.

### `POST /api/v1/graphs/plot`

Samples a function of one variable so the client can draw it.

```json
{ "latex": "\\frac{1}{x}", "xMin": -2, "xMax": 2, "points": 5 }
```

Only `latex` is required; the range defaults to −10…10 and `points` to 300 (2–1000).

```json
{ "inputLatex": "\\frac{1}{x}", "variable": "x", "xMin": -2.0, "xMax": 2.0,
  "points": [[-2.0, -0.5], [-1.0, -1.0], [0.0, null], [1.0, 1.0], [2.0, 0.5]] }
```

`y` is `null` where the function has no real value or is too large to draw; break the line
there. Equations, expressions in several variables, and unevaluated integrals or
derivatives return `422` with a math-engine code.

### History

There is no separate history endpoint. A student's history is `GET /api/v1/problems`
(with each problem's solutions under it), `GET /api/v1/tutor/sessions` and
`GET /api/v1/practice/sets`.

### `GET /api/v1/system/status` (public)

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

### `GET /actuator/health` (public)

Spring Boot health endpoint, used by the container health check.

## Frontend (`http://localhost:3000`)

These are the web application's own endpoints, used by its pages. They authenticate with
the session cookies, not a bearer token, and requests that change something must come
from the site itself (`403 FORBIDDEN` otherwise). API clients should call the backend
directly.

### `POST /api/auth/login` · `POST /api/auth/register`

Same request bodies as the backend's endpoints. On success the tokens are stored in
httpOnly cookies and the response's `data` is the user only. Failures are the backend's,
unchanged.

### `POST /api/auth/logout`

Revokes the refresh token and removes the cookies. `204`.

### `POST /api/auth/password-reset/request` · `/password-reset/confirm` · `/email-verification/confirm`

The backend's endpoints of the same names, passed through. A successful
`password-reset/confirm` also removes this browser's session cookies.

### `/api/backend/<path>`

Any method. Forwarded to the backend's `/api/v1/<path>` with the signed-in user's access
token, refreshing it first if it has expired; the backend's response is returned as is.
`<path>` cannot start with `auth`. If the backend cannot be reached the answer is
`503 BACKEND_UNAVAILABLE`.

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

### `POST /v1/compute`

```json
{ "operation": "solve", "latex": "2x+5=15", "variable": null }
```

`operation` is the lower-case form of the backend's operations. `200`:

```json
{
  "operation": "solve",
  "input_latex": "2 x + 5 = 15",
  "variable": "x",
  "result_latex": "x = 5",
  "verified": true,
  "verification": "The solution satisfies the original equation when substituted back in.",
  "steps": [ { "description": "…", "expression_latex": "2 x = 10", "verified": true } ]
}
```

### `POST /v1/inspect`

```json
{ "latex": "2x+5=15" }
```

Reads a problem without working on it. `200`:

```json
{ "input_latex": "2 x + 5 = 15", "kind": "equation", "variables": ["x"], "operations": ["solve"] }
```

`kind` is `equation`, `inequality` or `expression`. `operations` lists what makes sense
for it. `422` and `503` as for `/v1/compute`.

### `POST /v1/practice/generate`

```json
{ "topic": "linear_equations", "difficulty": "easy", "count": 5, "seed": null }
```

Returns `questions`, each with `question_latex`, `operation`, `variable`, `instruction`
and the verified `answer_latex`. The same `seed` gives the same questions.

### `POST /v1/practice/check`

```json
{ "operation": "solve", "question_latex": "2 x + 5 = 15", "answer_latex": "x = 5", "variable": "x" }
```

Returns `{ "correct": true, "expected_latex": "x = 5" }`. `422` if the answer cannot be
read.

### `POST /v1/plot`

```json
{ "latex": "x^2", "x_min": -10, "x_max": 10, "points": 300 }
```

Returns `input_latex`, `variable` and `points` as `[x, y]` pairs, with `y` null where the
function has no real value.

### Errors

`422` with `{ "error": { "code": "…", "message": "…" } }` when the problem cannot be worked
out (the codes are the ones listed for the backend's solutions endpoint). `503` with the
same shape and code `ENGINE_BUSY` or `ENGINE_FAILURE` when every worker is occupied or a
worker crashed.
