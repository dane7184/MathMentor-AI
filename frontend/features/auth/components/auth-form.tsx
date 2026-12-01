"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";

import { ErrorNotice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { TextField } from "@/components/ui/field";
import { sessionQuery } from "@/hooks/use-session";
import { ApiRequestError, auth } from "@/lib/api";

/**
 * Where to go after signing in. Only a path on this site is accepted, so a crafted link
 * cannot send a freshly signed-in user to another site.
 */
export function safeNextPath(next: string | null): string {
  return next && next.startsWith("/") && !next.startsWith("//") && !next.includes("\\") ? next : "/dashboard";
}

/** The sign-in form, or with `mode="register"` the form that creates an account. */
export function AuthForm({ mode }: { mode: "login" | "register" }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const next = safeNextPath(useSearchParams().get("next"));
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  const submit = useMutation({
    mutationFn: () =>
      mode === "login" ? auth.login({ email, password }) : auth.register({ email, password, displayName }),
    onSuccess: (user) => {
      // Everything cached belonged to nobody, or to someone else.
      queryClient.clear();
      queryClient.setQueryData(sessionQuery.queryKey, user);
      router.push(next);
    },
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    submit.mutate();
  }

  const fields = submit.error instanceof ApiRequestError ? submit.error.fields : {};
  const hasFieldErrors = Object.keys(fields).length > 0;
  const other = mode === "login" ? "register" : "login";
  const otherHref = next === "/dashboard" ? `/${other}` : `/${other}?next=${encodeURIComponent(next)}`;

  return (
    <form onSubmit={onSubmit} className="space-y-5" noValidate>
      {mode === "register" && (
        <TextField
          label="Name"
          name="displayName"
          autoComplete="name"
          value={displayName}
          onChange={(event) => setDisplayName(event.target.value)}
          error={fields.displayName}
          required
        />
      )}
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
      <TextField
        label="Password"
        name="password"
        type="password"
        autoComplete={mode === "login" ? "current-password" : "new-password"}
        value={password}
        onChange={(event) => setPassword(event.target.value)}
        error={fields.password}
        hint={mode === "register" ? "At least 8 characters." : undefined}
        required
      />

      {mode === "login" && (
        <p className="-mt-2 text-right text-sm">
          <Link href="/forgot-password" className="font-medium text-primary underline-offset-4 hover:underline">
            Forgot your password?
          </Link>
        </p>
      )}

      {/* Field errors are shown on the fields; anything else (wrong password, ...) here. */}
      {!hasFieldErrors && <ErrorNotice error={submit.error} />}

      <Button type="submit" size="lg" className="w-full" disabled={submit.isPending}>
        {submit.isPending
          ? mode === "login"
            ? "Signing in…"
            : "Creating account…"
          : mode === "login"
            ? "Sign in"
            : "Create account"}
      </Button>

      <p className="text-center text-sm text-muted-foreground">
        {mode === "login" ? "No account yet? " : "Already have an account? "}
        <Link href={otherHref} className="font-medium text-primary underline-offset-4 hover:underline">
          {mode === "login" ? "Create one" : "Sign in"}
        </Link>
      </p>
    </form>
  );
}
