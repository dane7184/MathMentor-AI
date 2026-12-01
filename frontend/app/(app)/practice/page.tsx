import type { Metadata } from "next";

import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { PracticeHome } from "@/features/practice/components/practice-home";

export const metadata: Metadata = {
  title: "Practice",
  description: "Work through generated questions and see where you improve.",
};

export default function PracticePage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Practice</h1>
        <p className="text-muted-foreground">Work through generated questions and see where you improve.</p>
      </header>
      <SignedIn reason="Practice sets and your progress are kept with your account."><PracticeHome /></SignedIn>
    </div>
  );
}
