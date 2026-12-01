import type { Metadata } from "next";

import { AccountSettings } from "@/features/account/components/account-settings";
import { SignedIn } from "@/features/auth/components/sign-in-gate";

export const metadata: Metadata = {
  title: "Account",
  description: "Your account, and how to delete it.",
};

export default function AccountPage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Account</h1>
        <p className="text-muted-foreground">Who you are signed in as, and how to delete your account.</p>
      </header>
      <SignedIn reason="Sign in to see your account."><AccountSettings /></SignedIn>
    </div>
  );
}
