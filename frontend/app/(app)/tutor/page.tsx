import type { Metadata } from "next";

import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { TutorHome } from "@/features/tutor/components/tutor-home";

export const metadata: Metadata = {
  title: "Tutor",
  description: "Ask about a method, a step, or for a hint.",
};

export default function TutorPage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Tutor</h1>
        <p className="text-muted-foreground">Ask about a method, a step, or for a hint.</p>
      </header>
      <SignedIn reason="Conversations with the tutor are kept with your account."><TutorHome /></SignedIn>
    </div>
  );
}
