import type { Metadata } from "next";
import { Suspense } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { TutorChat } from "@/features/tutor/components/tutor-chat";

export const metadata: Metadata = { title: "Conversation" };

export default function TutorChatPage() {
  return (
    // The id comes from the URL, which is only known at request time.
    <Suspense fallback={<Skeleton aria-label="Loading conversation" className="h-64" />}>
      <SignedIn reason="Conversations with the tutor are kept with your account."><TutorChat /></SignedIn>
    </Suspense>
  );
}
