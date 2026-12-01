import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { PracticeSet } from "@/features/practice/components/practice-set";

export const metadata: Metadata = { title: "Practice set" };

export default function PracticeSetPage() {
  return (
    // The id comes from the URL, which is only known at request time.
    <Suspense fallback={<Skeleton aria-label="Loading practice set" className="h-64" />}>
      <SignedIn reason="Practice sets are kept with your account."><PracticeSet /></SignedIn>
    </Suspense>
  );
}
