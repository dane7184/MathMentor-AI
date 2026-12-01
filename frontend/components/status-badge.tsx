import type { ServiceStatus } from "@/types/system";

const STYLES: Record<ServiceStatus, string> = {
  UP: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300",
  DEGRADED: "bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300",
  DOWN: "bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300",
};

const LABELS: Record<ServiceStatus, string> = {
  UP: "Up",
  DEGRADED: "Degraded",
  DOWN: "Down",
};

export function StatusBadge({ status }: { status: ServiceStatus }) {
  return (
    <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${STYLES[status]}`}>
      {LABELS[status]}
    </span>
  );
}
