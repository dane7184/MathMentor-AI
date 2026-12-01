import { Suspense } from "react";

import { AppNav } from "@/components/app-nav";
import { Logo } from "@/components/logo";
import { ThemeToggle } from "@/components/theme-toggle";
import { AccountMenu } from "@/features/auth/components/account-menu";

/** Shell for the app pages (dashboard, workspace): sidebar on desktop, top bar on mobile. */
export default function AppLayout({ children }: LayoutProps<"/">) {
  return (
    <div className="flex flex-1 flex-col lg:flex-row">
      <header className="sticky top-0 z-10 flex flex-col gap-3 border-b bg-background/90 px-4 py-3 backdrop-blur lg:h-dvh lg:w-60 lg:shrink-0 lg:gap-6 lg:border-r lg:border-b-0 lg:px-4 lg:py-5">
        <div className="flex items-center justify-between gap-3">
          <Logo />
          <ThemeToggle />
        </div>
        {/* AppNav reads the current path, which is only known at request time. */}
        <Suspense fallback={<div className="h-9" />}>
          <AppNav />
        </Suspense>
        {/* Who is signed in is only known at request time. */}
        <div className="lg:mt-auto">
          <Suspense fallback={<div className="h-9" />}>
            <AccountMenu />
          </Suspense>
        </div>
      </header>
      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-8 lg:py-10">{children}</main>
    </div>
  );
}
