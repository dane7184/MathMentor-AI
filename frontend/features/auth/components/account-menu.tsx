"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { LogIn, LogOut } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Button } from "@/components/ui/button";
import { sessionQuery, useSession } from "@/hooks/use-session";
import { auth } from "@/lib/api";

/** Shows who is signed in with a way to sign out, or a sign-in link. */
export function AccountMenu() {
  const session = useSession();
  const router = useRouter();
  const queryClient = useQueryClient();

  const signOut = useMutation({
    mutationFn: auth.logout,
    onSettled: () => {
      // Drop everything that was fetched for this user.
      queryClient.clear();
      queryClient.setQueryData(sessionQuery.queryKey, null);
      router.push("/");
    },
  });

  if (session.status === "loading" || session.status === "unknown") {
    return <div className="h-9" />;
  }

  if (session.status === "signed-out") {
    return (
      <Button asChild variant="outline" size="sm" className="w-full justify-start">
        <Link href="/login">
          <LogIn aria-hidden="true" />
          Sign in
        </Link>
      </Button>
    );
  }

  return (
    <div className="flex items-center justify-between gap-2 lg:flex-col lg:items-stretch">
      <Link
        href="/account"
        aria-label={`Account: ${session.user.displayName}, ${session.user.email}`}
        className="block min-w-0 rounded-lg px-1 py-0.5 hover:bg-muted"
      >
        <span className="block truncate text-sm font-medium">{session.user.displayName}</span>
        <span className="block truncate text-xs text-muted-foreground">{session.user.email}</span>
      </Link>
      <Button
        variant="ghost"
        size="sm"
        className="justify-start text-muted-foreground"
        disabled={signOut.isPending}
        onClick={() => signOut.mutate()}
      >
        <LogOut aria-hidden="true" />
        Sign out
      </Button>
    </div>
  );
}
