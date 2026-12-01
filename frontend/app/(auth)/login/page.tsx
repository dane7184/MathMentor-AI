import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { AuthForm } from "@/features/auth/components/auth-form";

export const metadata: Metadata = { title: "Sign in" };

export default function LoginPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="font-display text-2xl font-semibold tracking-tight">Sign in</h1>
        <p className="text-sm text-muted-foreground">Solve problems, practise and keep your history.</p>
      </div>
      {/* The form reads ?next= from the URL, which is only known at request time. */}
      <Suspense fallback={<Skeleton aria-label="Loading form" className="h-64" />}>
        <AuthForm mode="login" />
      </Suspense>
    </div>
  );
}
