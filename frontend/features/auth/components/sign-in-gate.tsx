"use client";

import { LogIn } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";

import { Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useSession } from "@/hooks/use-session";

/** Card inviting an anonymous visitor to sign in, returning them to the current page. */
export function SignInPrompt({ reason }: { reason: string }) {
  const pathname = usePathname();
  const next = `?next=${encodeURIComponent(pathname)}`;
  return (
    <div className="flex flex-col items-start gap-4 rounded-xl border border-dashed p-6">
      <div className="space-y-1">
        <h2 className="font-semibold">Sign in to continue</h2>
        <p className="text-sm text-muted-foreground">{reason}</p>
      </div>
      <div className="flex flex-wrap gap-2">
        <Button asChild>
          <Link href={`/login${next}`}>
            <LogIn aria-hidden="true" />
            Sign in
          </Link>
        </Button>
        <Button asChild variant="outline">
          <Link href={`/register${next}`}>Create an account</Link>
        </Button>
      </div>
    </div>
  );
}

/**
 * Renders its content for a signed-in user, and a sign-in prompt for anyone else.
 * `reason` says what signing in is needed for on this page.
 */
export function SignedIn({ reason, children }: { reason: string; children: ReactNode }) {
  const session = useSession();
  if (session.status === "loading") return <Skeleton aria-label="Loading" className="h-40" />;
  if (session.status === "unknown") {
    return <Notice tone="error">The server could not be reached. Reload the page to try again.</Notice>;
  }
  if (session.status === "signed-out") return <SignInPrompt reason={reason} />;
  return <>{children}</>;
}
