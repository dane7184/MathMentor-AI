import Link from "next/link";

import { cn } from "@/lib/utils";

/** Product mark (a radical sign) and wordmark, linking to the landing page. */
export function Logo({ className }: { className?: string }) {
  return (
    <Link
      href="/"
      className={cn("inline-flex items-center gap-2 rounded-md font-semibold tracking-tight", className)}
    >
      <svg viewBox="0 0 32 32" className="size-8" aria-hidden="true">
        <rect width="32" height="32" rx="8" className="fill-primary" />
        <path
          d="M6.5 17.5h3.2l3.1 6 4.6-15h8.1"
          fill="none"
          strokeWidth="2.4"
          strokeLinecap="round"
          strokeLinejoin="round"
          className="stroke-primary-foreground"
        />
      </svg>
      <span>
        MathMentor <span className="text-muted-foreground">AI</span>
      </span>
    </Link>
  );
}
