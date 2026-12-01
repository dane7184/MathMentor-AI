import { Suspense } from "react";

import {
  SystemStatusPanel,
  SystemStatusSkeleton,
} from "@/features/system-status/components/system-status-panel";

export default function HomePage() {
  return (
    <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-8 px-6 py-16">
      <header className="space-y-2">
        <h1 className="text-3xl font-semibold tracking-tight">MathMentor AI</h1>
        <p className="text-zinc-600 dark:text-zinc-400">
          Project foundation is in place. The learning features are not built yet; this page
          shows the live status of each service.
        </p>
      </header>

      <section aria-labelledby="status-heading" className="space-y-3">
        <h2 id="status-heading" className="text-sm font-medium uppercase tracking-wide text-zinc-500">
          Service status
        </h2>
        <Suspense fallback={<SystemStatusSkeleton />}>
          <SystemStatusPanel />
        </Suspense>
      </section>
    </main>
  );
}
