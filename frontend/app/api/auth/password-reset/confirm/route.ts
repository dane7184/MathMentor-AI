import { forwardPublic } from "@/lib/server/auth-routes";
import { clearTokens } from "@/lib/server/session";

export async function POST(request: Request) {
  const response = await forwardPublic(request, "/auth/password-reset/confirm");
  // A new password ends every session of the account, so this browser's is over too.
  if (response.ok) await clearTokens();
  return response;
}
