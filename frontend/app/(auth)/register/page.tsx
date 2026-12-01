import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { AuthForm } from "@/features/auth/components/auth-form";

export const metadata: Metadata = { title: "Create account" };

export default function RegisterPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="font-display text-2xl font-semibold tracking-tight">Create your account</h1>
        <p className="text-sm text-muted-foreground">It takes a name, an e-mail address and a password.</p>
      </div>
      <Suspense fallback={<Skeleton aria-label="Loading form" className="h-80" />}>
        <AuthForm mode="register" />
      </Suspense>
    </div>
  );
}
