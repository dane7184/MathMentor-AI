import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { VerifyEmail } from "@/features/auth/components/verify-email";

export const metadata: Metadata = { title: "Confirm your e-mail address" };

export default function VerifyEmailPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="font-display text-2xl font-semibold tracking-tight">Confirm your e-mail address</h1>
        <p className="text-sm text-muted-foreground">One step, so we know the address is yours.</p>
      </div>
      {/* Reads ?token= from the URL, which is only known at request time. */}
      <Suspense fallback={<Skeleton aria-label="Loading" className="h-24" />}>
        <VerifyEmail />
      </Suspense>
    </div>
  );
}
