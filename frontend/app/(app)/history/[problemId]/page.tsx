import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { ProblemDetail } from "@/features/history/components/problem-detail";

export const metadata: Metadata = { title: "Problem" };

export default function ProblemPage() {
  return (
    // The problem id comes from the URL, which is only known at request time.
    <Suspense fallback={<Skeleton aria-label="Loading problem" className="h-64" />}>
      <SignedIn reason="Your problems are kept with your account."><ProblemDetail /></SignedIn>
    </Suspense>
  );
}
