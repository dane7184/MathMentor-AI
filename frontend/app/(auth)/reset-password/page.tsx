import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { ResetPasswordForm } from "@/features/auth/components/reset-password-form";

export const metadata: Metadata = { title: "Choose a new password" };

export default function ResetPasswordPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="font-display text-2xl font-semibold tracking-tight">Choose a new password</h1>
        <p className="text-sm text-muted-foreground">For the account this link was sent to.</p>
      </div>
      {/* The form reads ?token= from the URL, which is only known at request time. */}
      <Suspense fallback={<Skeleton aria-label="Loading" className="h-48" />}>
        <ResetPasswordForm />
      </Suspense>
    </div>
  );
}
