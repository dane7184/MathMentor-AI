import Link from "next/link";

import { Logo } from "@/components/logo";
import { Button } from "@/components/ui/button";

export default function NotFound() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col items-start justify-center gap-6 px-6 py-16">
      <Logo />
      <div className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Page not found</h1>
        <p className="text-muted-foreground">
          There is nothing at this address. It may have moved, or the link may be mistyped.
        </p>
      </div>
      <Button asChild>
        <Link href="/">Back to the home page</Link>
      </Button>
    </main>
  );
}
