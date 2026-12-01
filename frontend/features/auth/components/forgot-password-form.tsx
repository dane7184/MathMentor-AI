"use client";

import { useMutation } from "@tanstack/react-query";
import Link from "next/link";
import { useState, type FormEvent } from "react";

import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { TextField } from "@/components/ui/field";
import { ApiRequestError, auth } from "@/lib/api";

/** Asks for the address of an account and has a reset link sent to it. */
export function ForgotPasswordForm() {
  const [email, setEmail] = useState("");
  const send = useMutation({ mutationFn: () => auth.requestPasswordReset(email) });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    send.mutate();
  }

  const backToSignIn = (
    <p className="text-center text-sm text-muted-foreground">
      <Link href="/login" className="font-medium text-primary underline-offset-4 hover:underline">
        Back to sign in
      </Link>
    </p>
  );

  if (send.isSuccess) {
    return (
      <div className="space-y-5">
        {/* Says the same for any address, so it does not reveal who has an account. */}
        <Notice>
          If <strong className="break-all">{send.variables ?? email}</strong> has an account, a link to choose a
          new password is on its way. It works for one hour.
        </Notice>
        {backToSignIn}
      </div>
    );
  }

  const fields = send.error instanceof ApiRequestError ? send.error.fields : {};
  const notConfigured = send.error instanceof ApiRequestError && send.error.code === "EMAIL_NOT_CONFIGURED";

  return (
    <form onSubmit={onSubmit} className="space-y-5" noValidate>
      <TextField
        label="E-mail"
        name="email"
        type="email"
        autoComplete="email"
        value={email}
        onChange={(event) => setEmail(event.target.value)}
        error={fields.email}
        required
      />

      {notConfigured ? (
        <Notice tone="error">
          This server cannot send e-mail, so passwords cannot be reset here. Ask whoever runs it for help.
        </Notice>
      ) : (
        Object.keys(fields).length === 0 && <ErrorNotice error={send.error} />
      )}

      <Button type="submit" size="lg" className="w-full" disabled={send.isPending}>
        {send.isPending ? "Sending…" : "Send reset link"}
      </Button>
      {backToSignIn}
    </form>
  );
}
