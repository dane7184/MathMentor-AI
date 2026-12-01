# Docker infrastructure

Each application's `Dockerfile` lives next to its source (`frontend/`, `backend/`,
`math-engine/`) so the build context stays small and each app can be built on its own.
The services are wired together by `docker-compose.yml` at the repository root.

This directory is for shared infrastructure files that do not belong to a single app
(for example database init scripts or a reverse-proxy configuration). It is empty for now.
