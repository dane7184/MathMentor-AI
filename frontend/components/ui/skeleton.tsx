import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

/** Placeholder block shown while content loads. Pass `aria-label` to announce what is loading. */
export function Skeleton({ className, ...props }: ComponentProps<"div">) {
  return (
    <div
      role={props["aria-label"] ? "status" : undefined}
      className={cn("animate-pulse rounded-lg bg-muted", className)}
      {...props}
    />
  );
}
