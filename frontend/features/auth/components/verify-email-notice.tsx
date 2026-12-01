"use client";

import { useMutation } from "@tanstack/react-query";

import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { useSession } from "@/hooks/use-session";
import { api } from "@/lib/api";

/**
 * Reminds a signed-in user who has not confirmed their address to do so. Nothing is
 * blocked until then; a confirmed address is what makes a password reset trustworthy.
 */
export function VerifyEmailNotice() {
  const session = useSession();
  const resend = useMutation({
    mutationFn: () => api<void>("/users/me/email-verification", { method: "POST" }),
  });

  if (session.status !== "signed-in" || session.user.emailVerification !== "PENDING") return null;

  return (
    <div className="space-y-3">
      <Notice>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p>
            Confirm your e-mail address: we sent a link to{" "}
            <strong className="break-all">{session.user.email}</strong>.
          </p>
          {resend.isSuccess ? (
            <span className="text-muted-foreground">Sent. It can take a minute to arrive.</span>
          ) : (
            <Button variant="outline" size="sm" disabled={resend.isPending} onClick={() => resend.mutate()}>
              {resend.isPending ? "Sending…" : "Send again"}
            </Button>
          )}
        </div>
      </Notice>
      <ErrorNotice error={resend.error} />
    </div>
  );
}
