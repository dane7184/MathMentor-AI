import { forwardPublic } from "@/lib/server/auth-routes";

export function POST(request: Request) {
  return forwardPublic(request, "/auth/email-verification/confirm");
}
