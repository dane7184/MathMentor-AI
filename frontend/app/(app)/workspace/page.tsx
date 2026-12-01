import type { Metadata } from "next";
import { Suspense } from "react";

import {
  MathWorkspace,
  MathWorkspaceSkeleton,
} from "@/features/workspace/components/math-workspace";

export const metadata: Metadata = {
  title: "Workspace",
  description: "Write and preview a mathematics problem.",
};

export default function WorkspacePage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Workspace</h1>
        <p className="text-muted-foreground">
          Write a problem with the math editor and check that it reads the way you mean it.
        </p>
      </header>
      {/* The workspace reads ?expr= from the URL, which is only known at request time. */}
      <Suspense fallback={<MathWorkspaceSkeleton />}>
        <MathWorkspace />
      </Suspense>
    </div>
  );
}
