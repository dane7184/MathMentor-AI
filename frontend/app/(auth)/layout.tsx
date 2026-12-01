import { Logo } from "@/components/logo";
import { ThemeToggle } from "@/components/theme-toggle";

/** Centered card used by the sign-in and registration pages. */
export default function AuthLayout({ children }: LayoutProps<"/">) {
  return (
    <div className="bg-grid flex flex-1 flex-col">
      <header className="flex items-center justify-between px-6 py-4">
        <Logo />
        <ThemeToggle />
      </header>
      <main className="flex flex-1 items-start justify-center px-4 py-10 sm:items-center">
        <div className="w-full max-w-sm rounded-xl border bg-card p-6 shadow-lg sm:p-8">{children}</div>
      </main>
    </div>
  );
}
