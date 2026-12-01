import Link from "next/link";

import { Logo } from "@/components/logo";
import { ThemeToggle } from "@/components/theme-toggle";
import { Button } from "@/components/ui/button";

export default function MarketingLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      <header className="sticky top-0 z-10 border-b bg-background/85 backdrop-blur">
        <div className="mx-auto flex h-16 w-full max-w-6xl items-center justify-between gap-4 px-6">
          <Logo />
          <nav aria-label="Main" className="flex items-center gap-1">
            <Link
              href="/#how-it-works"
              className="hidden rounded-lg px-3 py-2 text-sm text-muted-foreground hover:text-foreground sm:block"
            >
              How it works
            </Link>
            <Link
              href="/#features"
              className="hidden rounded-lg px-3 py-2 text-sm text-muted-foreground hover:text-foreground sm:block"
            >
              Features
            </Link>
            <ThemeToggle />
            <Button asChild size="sm" className="ml-1">
              <Link href="/dashboard">Open app</Link>
            </Button>
          </nav>
        </div>
      </header>

      <main className="flex-1">{children}</main>

      <footer className="border-t">
        <div className="mx-auto flex w-full max-w-6xl flex-col gap-2 px-6 py-8 text-sm text-muted-foreground sm:flex-row sm:items-center sm:justify-between">
          <p>MathMentor AI — learn the method, not just the answer.</p>
          <nav aria-label="Footer" className="flex gap-4">
            <Link href="/dashboard" className="hover:text-foreground">
              Dashboard
            </Link>
            <Link href="/workspace" className="hover:text-foreground">
              Workspace
            </Link>
            <Link href="/formulas" className="hover:text-foreground">
              Formulas
            </Link>
          </nav>
        </div>
      </footer>
    </>
  );
}
