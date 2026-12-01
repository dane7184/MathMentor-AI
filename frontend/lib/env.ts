import "server-only";

/**
 * Base URL the Next.js server uses to reach the backend. Read at request time, so one
 * built image works in any environment. Inside Docker Compose this is the service name
 * (http://backend:8080); it is never sent to the browser.
 */
export function getBackendUrl(): string {
  return process.env.BACKEND_INTERNAL_URL ?? "http://localhost:8080";
}
