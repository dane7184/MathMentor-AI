import type { Metadata } from "next";
import { Suspense } from "react";

import {
  MathWorkspace,
  MathWorkspaceSkeleton,
} from "@/features/workspace/components/math-workspace";

export const metadata: Metadata = {
  title: "Workspace",
  description: "Write a mathematics problem and solve it step by step.",
};

export default function WorkspacePage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Workspace</h1>
        <p className="text-muted-foreground">
          Write a problem, check that it reads the way you mean it, then solve it step by step.
        </p>
      </header>
      {/* The workspace reads ?expr= from the URL, which is only known at request time. */}
      <Suspense fallback={<MathWorkspaceSkeleton />}>
        <MathWorkspace />
      </Suspense>
    </div>
  );
}
