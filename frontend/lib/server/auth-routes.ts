import "server-only";

import { getBackendUrl } from "@/lib/env";
import { backendUnreachable, crossSiteRejection, errorResponse } from "@/lib/server/http";
import { forwardedHeaders, storeTokens, type Tokens } from "@/lib/server/session";

interface AuthData extends Tokens {
  user: unknown;
}

/**
 * Shared by login and registration: passes the credentials to the backend, keeps the
 * tokens it returns in cookies, and gives the browser only the user.
 */
export async function signIn(request: Request, backendPath: "/auth/login" | "/auth/register"): Promise<Response> {
  const rejection = crossSiteRejection(request);
  if (rejection) return rejection;

  let credentials: string;
  try {
    credentials = JSON.stringify(await request.json());
  } catch {
    return errorResponse(400, "MALFORMED_REQUEST", "The request body is missing or is not valid JSON.");
  }

  let response: Response;
  try {
    response = await fetch(`${getBackendUrl()}/api/v1${backendPath}`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...(await forwardedHeaders()) },
      body: credentials,
      cache: "no-store",
    });
  } catch {
    return backendUnreachable();
  }

  const body = (await response.json().catch(() => null)) as { success?: boolean; data?: AuthData } | null;
  if (!response.ok || !body?.success || !body.data) {
    // Validation errors, wrong credentials, rate limiting: pass the backend's answer on.
    const headers = new Headers({ "Cache-Control": "no-store" });
    const retryAfter = response.headers.get("retry-after");
    if (retryAfter) headers.set("Retry-After", retryAfter);
    return Response.json(body ?? { success: false, error: { code: "BACKEND_UNAVAILABLE", message: "Unexpected response." } }, {
      status: response.ok ? 502 : response.status,
      headers,
    });
  }

  await storeTokens(body.data);
  return Response.json(
    { success: true, data: body.data.user, timestamp: new Date().toISOString() },
    { status: response.status, headers: { "Cache-Control": "no-store" } },
  );
}
