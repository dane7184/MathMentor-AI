import "server-only";

/** Builds the error envelope the backend uses, for errors that originate in this server. */
export function errorResponse(status: number, code: string, message: string): Response {
  return Response.json(
    { success: false, error: { code, message }, timestamp: new Date().toISOString() },
    { status, headers: { "Cache-Control": "no-store" } },
  );
}

export function backendUnreachable(): Response {
  return errorResponse(503, "BACKEND_UNAVAILABLE", "The server is not reachable right now. Try again in a moment.");
}

/**
 * Rejects requests that change something and were sent by another site.
 *
 * These endpoints authenticate with a cookie, which a browser attaches to requests from
 * any page. SameSite=Lax already stops cross-site POSTs in current browsers; this is the
 * second lock. A browser states where a request came from in the Origin header, and it
 * must be this site. Requests without an Origin are not from a browser page.
 */
export function crossSiteRejection(request: Request): Response | null {
  const origin = request.headers.get("origin");
  if (!origin) {
    return request.headers.get("sec-fetch-site") === "cross-site"
      ? errorResponse(403, "FORBIDDEN", "Cross-site requests are not allowed.")
      : null;
  }
  const host = request.headers.get("x-forwarded-host") ?? request.headers.get("host");
  let originHost: string;
  try {
    originHost = new URL(origin).host;
  } catch {
    return errorResponse(403, "FORBIDDEN", "Cross-site requests are not allowed.");
  }
  return originHost === host ? null : errorResponse(403, "FORBIDDEN", "Cross-site requests are not allowed.");
}

/** Passes a backend response through to the browser unchanged, apart from hop-specific headers. */
export async function relay(response: Response): Promise<Response> {
  const headers = new Headers({ "Cache-Control": response.headers.get("cache-control") ?? "no-store" });
  for (const name of ["content-type", "retry-after", "x-content-type-options", "content-security-policy"]) {
    const value = response.headers.get(name);
    if (value) headers.set(name, value);
  }
  const body = response.status === 204 ? null : await response.arrayBuffer();
  return new Response(body, { status: response.status, headers });
}
