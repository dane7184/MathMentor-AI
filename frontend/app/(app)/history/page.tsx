import type { Metadata } from "next";

import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { ProblemList } from "@/features/history/components/problem-list";

export const metadata: Metadata = {
  title: "History",
  description: "The problems you have worked on.",
};

export default function HistoryPage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">History</h1>
        <p className="text-muted-foreground">Every problem you have worked on, with its solutions.</p>
      </header>
      <SignedIn reason="Your history is kept with your account."><ProblemList /></SignedIn>
    </div>
  );
}
