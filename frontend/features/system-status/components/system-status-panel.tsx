import { StatusBadge } from "@/components/status-badge";
import { fetchSystemStatus } from "@/services/system-status";
import type { ServiceStatus } from "@/types/system";

const COMPONENT_LABELS: Record<string, string> = {
  database: "PostgreSQL",
  mathEngine: "Math engine",
};

function StatusRow({ name, status, detail }: { name: string; status: ServiceStatus; detail: string }) {
  return (
    <li className="flex items-center justify-between gap-4 px-5 py-4">
      <div className="min-w-0">
        <p className="font-medium">{name}</p>
        <p className="truncate text-sm text-zinc-500 dark:text-zinc-400">{detail}</p>
      </div>
      <StatusBadge status={status} />
    </li>
  );
}

export async function SystemStatusPanel() {
  const result = await fetchSystemStatus();

  return (
    <ul className="divide-y divide-zinc-200 rounded-xl border border-zinc-200 bg-white shadow-sm dark:divide-zinc-800 dark:border-zinc-800 dark:bg-zinc-900">
      <StatusRow name="Frontend" status="UP" detail="Next.js is serving this page" />
      {result.reachable ? (
        <>
          <StatusRow
            name="Backend API"
            status="UP"
            detail={`${result.status.application} v${result.status.version}`}
          />
          {Object.entries(result.status.components).map(([key, component]) => (
            <StatusRow
              key={key}
              name={COMPONENT_LABELS[key] ?? key}
              status={component.status}
              detail={component.detail}
            />
          ))}
        </>
      ) : (
        <StatusRow name="Backend API" status="DOWN" detail={result.message} />
      )}
    </ul>
  );
}

export function SystemStatusSkeleton() {
  return (
    <div
      role="status"
      aria-label="Checking services"
      className="h-72 animate-pulse rounded-xl border border-zinc-200 bg-zinc-100 dark:border-zinc-800 dark:bg-zinc-900"
    />
  );
}
