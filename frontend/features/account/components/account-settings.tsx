"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Trash2 } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";

import { ErrorNotice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { TextField } from "@/components/ui/field";
import { sessionQuery, useSession } from "@/hooks/use-session";
import { api, ApiRequestError, auth } from "@/lib/api";
import { formatDateTime } from "@/lib/format";

const VERIFICATION_LABELS = {
  VERIFIED: "Confirmed",
  PENDING: "Not confirmed yet",
  UNAVAILABLE: null,
} as const;

/** The signed-in user's details, and the way to delete the account. */
export function AccountSettings() {
  const session = useSession();
  if (session.status !== "signed-in") return null;
  const { user } = session;
  const verification = VERIFICATION_LABELS[user.emailVerification];

  return (
    <div className="max-w-2xl space-y-6">
      <Card>
        <CardHeader>
          <CardTitle as="h2">Your details</CardTitle>
        </CardHeader>
        <CardContent>
          <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-[8rem_minmax(0,1fr)]">
            <dt className="text-muted-foreground">Name</dt>
            <dd>{user.displayName}</dd>
            <dt className="text-muted-foreground">E-mail</dt>
            <dd className="break-all">
              {user.email}
              {verification && <span className="text-muted-foreground"> · {verification}</span>}
            </dd>
            <dt className="text-muted-foreground">Member since</dt>
            <dd>{formatDateTime(user.createdAt)}</dd>
          </dl>
        </CardContent>
      </Card>

      <DeleteAccount />
    </div>
  );
}

function DeleteAccount() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [password, setPassword] = useState("");

  const remove = useMutation({
    mutationFn: async () => {
      await api<void>("/users/me/deletion", { method: "POST", json: { password } });
      // The account is gone; remove this browser's session cookies. If that fails they
      // are for an account that no longer exists, and open nothing.
      await auth.logout().catch(() => undefined);
    },
    onSuccess: () => {
      queryClient.clear();
      queryClient.setQueryData(sessionQuery.queryKey, null);
      router.push("/");
    },
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (
      password !== "" &&
      window.confirm("Delete your account and everything in it? This cannot be undone.")
    ) {
      remove.mutate();
    }
  }

  const wrongPassword = remove.error instanceof ApiRequestError && remove.error.code === "WRONG_PASSWORD";

  return (
    <Card>
      <CardHeader>
        <CardTitle as="h2">Delete account</CardTitle>
        <CardDescription>
          Deletes your account for good, with your problems and their solutions, uploaded photos, practice sets
          and tutor conversations. This cannot be undone.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={onSubmit} className="space-y-4" noValidate>
          <TextField
            label="Your password"
            name="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            error={wrongPassword ? "That is not your password." : undefined}
            hint="To confirm that it is you."
            required
          />
          {!wrongPassword && <ErrorNotice error={remove.error} />}
          <Button
            type="submit"
            variant="outline"
            className="border-danger-foreground text-danger-foreground"
            disabled={remove.isPending || password === ""}
          >
            <Trash2 aria-hidden="true" />
            {remove.isPending ? "Deleting…" : "Delete my account"}
          </Button>
        </form>
      </CardContent>
    </Card>
  );
}
