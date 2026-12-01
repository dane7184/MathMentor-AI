import { signIn } from "@/lib/server/auth-routes";

export function POST(request: Request) {
  return signIn(request, "/auth/register");
}
