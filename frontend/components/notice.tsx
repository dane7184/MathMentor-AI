import { CircleAlert, Info } from "lucide-react";
import type { ReactNode } from "react";

import { ApiRequestError } from "@/lib/api";
import { cn } from "@/lib/utils";

/** A short message set apart from the content: an error, or something worth knowing. */
export function Notice({
  tone = "info",
  children,
  className,
}: {
  tone?: "info" | "error";
  children: ReactNode;
  className?: string;
}) {
  const Icon = tone === "error" ? CircleAlert : Info;
  return (
    <div
      role={tone === "error" ? "alert" : "status"}
      className={cn(
        "flex items-start gap-2.5 rounded-lg px-3.5 py-3 text-sm",
        tone === "error" ? "bg-danger text-danger-foreground" : "bg-muted text-foreground",
        className,
      )}
    >
      <Icon className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
      <div className="min-w-0">{children}</div>
    </div>
  );
}

/** What to tell the user about a failed request. */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiRequestError) {
    if (error.unauthenticated) return "Your session has ended. Sign in again to continue.";
    return error.message;
  }
  return "Something went wrong. Try again.";
}

/** Shows a failed request, if there is one. */
export function ErrorNotice({ error, className }: { error: unknown; className?: string }) {
  if (!error) return null;
  return (
    <Notice tone="error" className={className}>
      {errorMessage(error)}
    </Notice>
  );
}
