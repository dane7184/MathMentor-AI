# Deployment

How to run MathMentor AI on a server, and how the pipeline that supports it works.

## Pipeline

| Workflow                        | Runs on                         | Does                                              |
| ------------------------------- | ------------------------------- | ------------------------------------------------- |
| `.github/workflows/ci.yml`      | every push to `main`, every PR  | Backend, math engine and frontend tests; then builds the images, starts the whole stack and runs `scripts/smoke_test.py` against it |
| `.github/workflows/release.yml` | a tag `vX.Y.Z`                  | Builds the three images and pushes them to the GitHub Container Registry as `ghcr.io/<owner>/mathmentor-<service>:X.Y.Z` and `:latest` |

Releasing is `git tag v1.0.0 && git push origin v1.0.0`. **Deploying is manual**: the
release workflow publishes images and stops. Nothing in this repository connects to a
server. The steps are under [Updating](#updating).

The images are private by default. Either make the packages public in the repository's
package settings, or run `docker login ghcr.io` on the server with a token that has the
`read:packages` scope.

## What you need

- A Linux server with Docker and the Compose plugin. 2 CPUs and 4 GB of memory are a
  reasonable minimum: the backend's JVM and the math engine's worker processes each need
  several hundred MB.
- A domain name whose DNS points at the server.
- Ports 80 and 443 open to the internet. The proxy needs both to obtain its certificate.

## First deployment

On the server, in a directory of its own:

```bash
# The Compose file and the proxy configuration are all that is needed from the repository.
git clone https://github.com/<owner>/MathMentor-AI.git && cd MathMentor-AI

cp .env.example .env
chmod 600 .env
```

Edit `.env`. In addition to what `.env.example` explains:

| Variable            | Value                                                                  |
| ------------------- | ---------------------------------------------------------------------- |
| `DOMAIN`            | The public host name, e.g. `mathmentor.example.com`. No scheme.          |
| `IMAGE_REGISTRY`    | `ghcr.io/<owner>` in lower case                                         |
| `IMAGE_TAG`         | The release to run, e.g. `1.0.0`. Pin it; `latest` moves under you.     |
| `POSTGRES_PASSWORD` | A long random value: `openssl rand -hex 24`                             |
| `JWT_SECRET`        | A long random value: `openssl rand -base64 48`                          |
| `LLM_PROVIDER`, `LLM_API_KEY` | To switch the tutor and photo reading on (optional)           |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | Your SMTP server, for password reset and address verification. Set `MAIL_START_TLS=true`. **Change these: the values in `.env.example` point at a development mail catcher that does not exist here.** Leave `MAIL_HOST` empty to run without e-mail. |

Then:

```bash
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
docker compose -f docker-compose.prod.yml ps        # everything should become healthy
python3 scripts/smoke_test.py https://mathmentor.example.com
```

The first start takes a minute longer while the proxy obtains its certificate. The smoke
test creates one account named `smoke-test-…@example.com` and leaves it.

To build the images on the server instead of pulling them, use `build` in place of `pull`.

### What is exposed

Only the proxy publishes ports. It serves the web application, and passes `/api/v1/*` to
the backend for API clients. The web application itself does not use that route: its
pages call its own server under `/api/auth` and `/api/backend`, which calls the backend
inside the Docker network. PostgreSQL, the math engine, and the backend's health endpoint are reachable
only inside the Docker network.

## Updating

```bash
git pull                                   # for changes to the Compose file or proxy config
# set IMAGE_TAG in .env to the new release
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
python3 scripts/smoke_test.py https://mathmentor.example.com
```

Database migrations run when the backend starts. They only move forward: to go back to an
older release after a migration has run, restore the database backup taken before the
update. **Take a backup before every update.**

Expect a pause of up to a minute while the backend restarts. There is one instance of each
service and no rolling update.

## Backups

Two things hold data: the PostgreSQL volume, and the image volume (unless
`STORAGE_TYPE=s3`).

```bash
# Database. Run from cron; keep the files somewhere other than this server.
docker compose -f docker-compose.prod.yml exec -T postgres \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom' > mathmentor-$(date +%F).dump

# Uploaded images.
docker run --rm -v mathmentor-prod_image-data:/data:ro -v "$PWD":/backup alpine \
  tar czf /backup/images-$(date +%F).tar.gz -C /data .
```

Restore the database into an empty one:

```bash
docker compose -f docker-compose.prod.yml stop backend
docker compose -f docker-compose.prod.yml exec -T postgres \
  sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' < mathmentor-2026-12-01.dump
docker compose -f docker-compose.prod.yml start backend
```

A backup that has never been restored is a guess. Restore one to a scratch server before
relying on them.

Also keep a copy of `.env`. Without `JWT_SECRET` everyone is signed out, which is
recoverable; without `POSTGRES_PASSWORD` the database volume cannot be opened by a new
container.

## Operating

```bash
docker compose -f docker-compose.prod.yml logs -f backend     # or proxy, math-engine, frontend
docker compose -f docker-compose.prod.yml ps
curl https://mathmentor.example.com/api/v1/system/status      # what the backend can reach
```

**Rate limits** are per minute and set in `.env`:

| Variable                        | Default | Applies to                                         |
| ------------------------------- | ------- | -------------------------------------------------- |
| `RATE_LIMIT_AUTH_PER_MINUTE`    | 20      | Login, registration, token refresh and e-mailed links, per client address |
| `RATE_LIMIT_AI_PER_MINUTE`      | 20      | Explanations, tutor messages and photo uploads, per user |
| `RATE_LIMIT_COMPUTE_PER_MINUTE` | 60      | Solving, practice and graphs, per user              |

A request over the limit gets `429` with a `Retry-After` header. Students behind one
school network share an address, so raise the first limit if a whole class signs in at
once.

**E-mail.** Password reset and address verification need an SMTP server that accepts
STARTTLS on the port you set (usually 587); a port that expects TLS from the first byte
(465) is not supported. Messages are sent in the background, so a wrong setting does not
fail any request: after deploying, use "Forgot your password?" on your own account and
check that the message arrives. Failures are in the backend log as "Could not send".
Links point to `https://<DOMAIN>`. An account receives at most one message of each kind
per minute. Without `MAIL_HOST` both features are off and say so.

**Cost.** With a language model configured, each explanation, tutor message and photo is a
paid call. The per-user limit caps the rate, not the total: there is no daily or monthly
budget. Set a spending limit with the model provider.

## Known limits

Read these before putting real users on it.

- **The tutor and photo reading have never run against a real model.** They are tested
  against a stand-in for the provider's API, and their screens only as far as "not
  switched on". Try them yourself before offering them to anyone.
- **One instance of everything.** Rate-limit counters are in the backend's memory, and the
  sharing of token refreshes is in the frontend's, so a second instance of either would
  need a shared store first.
- **Browser tests cover the main paths only.** CI drives a real browser through signing
  in, solving, graphs, history, practice and the formula reference
  (`frontend/e2e`). Photo input, the tutor's replies and explanations are not covered,
  because they need a language model; nor are small screens or browsers other than
  Chromium.
- **E-mail is plain and unconfirmed.** Messages are plain text in English, and nothing
  tells you when one bounces or cannot be sent except the backend log. Address
  verification is a reminder on the dashboard, not a gate: an unverified account can do
  everything. An address cannot be changed after registration.
- **Deleting a user in the database leaves their image files.** Users delete their own
  accounts on the Account page, which removes the files too. If you delete a row from
  `users` yourself, the rest of the database follows but the uploaded image files stay in
  storage. A file that could not be removed during a deletion is named in the backend log
  ("Could not delete stored image") and is not retried.
- **No monitoring or alerting** beyond container health checks and logs on the server.
- **Access tokens cannot be revoked.** Signing out revokes the refresh token; an access
  token stays valid until it expires, at most 15 minutes.
- **The proxy must be the only way in.** The backend trusts the `X-Forwarded-For` header
  to identify clients for rate limiting, which is safe only because nothing else can reach
  it. Do not publish the backend's port.
