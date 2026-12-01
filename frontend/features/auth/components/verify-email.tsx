"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { sessionQuery } from "@/hooks/use-session";
import { auth } from "@/lib/api";

/**
 * Where a verification link leads. The address is confirmed when the button is pressed,
 * not when the page opens: mail programs open links on their own to scan them.
 */
export function VerifyEmail() {
  const token = useSearchParams().get("token") ?? "";
  const queryClient = useQueryClient();

  const confirm = useMutation({
    mutationFn: () => auth.confirmEmail(token),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: sessionQuery.queryKey }),
  });

  if (!token) {
    return <Notice tone="error">This link is incomplete. Open the link from the e-mail again.</Notice>;
  }

  if (confirm.isSuccess) {
    return (
      <div className="space-y-5">
        <Notice>Your e-mail address is confirmed.</Notice>
        <Button asChild size="lg" className="w-full">
          <Link href="/dashboard">Continue</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="space-y-5">
      <ErrorNotice error={confirm.error} />
      <Button size="lg" className="w-full" disabled={confirm.isPending} onClick={() => confirm.mutate()}>
        {confirm.isPending ? "Confirming…" : "Confirm my address"}
      </Button>
      {confirm.isError && (
        <p className="text-center text-sm text-muted-foreground">
          Sign in and use “Send again” on the dashboard to get a new link.
        </p>
      )}
    </div>
  );
}
