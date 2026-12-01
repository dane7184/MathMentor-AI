import { getBackendUrl } from "@/lib/env";
import { crossSiteRejection } from "@/lib/server/http";
import { clearTokens, readRefreshToken } from "@/lib/server/session";

/** Ends the session: revokes the refresh token at the backend and removes the cookies. */
export async function POST(request: Request) {
  const rejection = crossSiteRejection(request);
  if (rejection) return rejection;

  const refreshToken = await readRefreshToken();
  if (refreshToken) {
    try {
      await fetch(`${getBackendUrl()}/api/v1/auth/logout`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ refreshToken }),
        cache: "no-store",
      });
    } catch {
      // The backend is unreachable. The cookies are removed regardless, which signs this
      // browser out; the refresh token then expires unused.
    }
  }
  await clearTokens();
  return new Response(null, { status: 204 });
}
