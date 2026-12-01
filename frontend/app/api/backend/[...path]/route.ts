import { backendUnreachable, crossSiteRejection, errorResponse, relay } from "@/lib/server/http";
import { callBackend } from "@/lib/server/session";

/**
 * The browser's way to the backend API. A request to /api/backend/problems becomes a
 * request to the backend's /api/v1/problems, made by this server with the signed-in
 * user's access token attached. The token itself never leaves the server.
 */
async function forward(request: Request, context: RouteContext<"/api/backend/[...path]">): Promise<Response> {
  const { path } = await context.params;
  // Signing in and out go through /api/auth, which keeps the tokens out of the response.
  if (path[0] === "auth") {
    return errorResponse(404, "NOT_FOUND", "Not Found.");
  }
  if (request.method !== "GET") {
    const rejection = crossSiteRejection(request);
    if (rejection) return rejection;
  }

  const target = "/" + path.map(encodeURIComponent).join("/") + new URL(request.url).search;
  const hasBody = request.method !== "GET" && request.method !== "DELETE";
  try {
    return await relay(
      await callBackend({
        method: request.method,
        path: target,
        // Read fully so the request can be sent again after a token refresh. The content
        // type is passed on as is; for an upload it carries the multipart boundary.
        body: hasBody ? await request.arrayBuffer() : undefined,
        contentType: hasBody ? (request.headers.get("content-type") ?? undefined) : undefined,
      }),
    );
  } catch {
    return backendUnreachable();
  }
}

export { forward as GET, forward as POST, forward as PATCH, forward as PUT, forward as DELETE };
