"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";

import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { TextField } from "@/components/ui/field";
import { sessionQuery } from "@/hooks/use-session";
import { ApiRequestError, auth } from "@/lib/api";

/** Where a reset link leads: choose a new password for the account the link belongs to. */
export function ResetPasswordForm() {
  const token = useSearchParams().get("token") ?? "";
  const queryClient = useQueryClient();
  const [password, setPassword] = useState("");

  const reset = useMutation({
    mutationFn: () => auth.resetPassword({ token, password }),
    onSuccess: () => {
      // The new password ended every session, this browser's included.
      queryClient.clear();
      queryClient.setQueryData(sessionQuery.queryKey, null);
    },
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    reset.mutate();
  }

  const newLink = (
    <Link href="/forgot-password" className="font-medium text-primary underline-offset-4 hover:underline">
      Request a new link
    </Link>
  );

  if (!token) {
    return (
      <div className="space-y-5">
        <Notice tone="error">This link is incomplete. Open the link from the e-mail again, or request a new one.</Notice>
        <p className="text-center text-sm">{newLink}</p>
      </div>
    );
  }

  if (reset.isSuccess) {
    return (
      <div className="space-y-5">
        <Notice>Your password has been changed. You were signed out everywhere.</Notice>
        <Button asChild size="lg" className="w-full">
          <Link href="/login">Sign in</Link>
        </Button>
      </div>
    );
  }

  const fields = reset.error instanceof ApiRequestError ? reset.error.fields : {};
  const invalidLink = reset.error instanceof ApiRequestError && reset.error.code === "INVALID_LINK";

  return (
    <form onSubmit={onSubmit} className="space-y-5" noValidate>
      <TextField
        label="New password"
        name="password"
        type="password"
        autoComplete="new-password"
        value={password}
        onChange={(event) => setPassword(event.target.value)}
        error={fields.password}
        hint="At least 8 characters."
        required
      />

      {Object.keys(fields).length === 0 && <ErrorNotice error={reset.error} />}

      <Button type="submit" size="lg" className="w-full" disabled={reset.isPending}>
        {reset.isPending ? "Saving…" : "Set new password"}
      </Button>
      {invalidLink && <p className="text-center text-sm">{newLink}</p>}
    </form>
  );
}
