import { fetchSystemStatus } from "@/services/system-status";

/**
 * Same-origin endpoint the browser polls for service health. The Next.js server makes the
 * backend call, so the backend address never reaches browser JavaScript. Always HTTP 200:
 * an unreachable backend is a result, not a failure of this endpoint.
 */
export async function GET() {
  const result = await fetchSystemStatus();
  return Response.json(result, { headers: { "Cache-Control": "no-store" } });
}
