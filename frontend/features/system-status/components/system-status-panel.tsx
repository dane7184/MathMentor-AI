"use client";

import { useQuery } from "@tanstack/react-query";
import { RefreshCw } from "lucide-react";

import { StatusBadge } from "@/components/status-badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { systemStatusQuery } from "@/features/system-status/queries";
import type { ServiceStatus } from "@/types/system";

const COMPONENT_LABELS: Record<string, string> = {
  database: "PostgreSQL",
  mathEngine: "Math engine",
};

function StatusRow({ name, status, detail }: { name: string; status: ServiceStatus; detail: string }) {
  return (
    <li className="flex items-center justify-between gap-4 py-3">
      <div className="min-w-0">
        <p className="text-sm font-medium">{name}</p>
        <p className="truncate text-sm text-muted-foreground">{detail}</p>
      </div>
      <StatusBadge status={status} />
    </li>
  );
}

/** Live health of the backend and the services behind it. */
export function SystemStatusPanel() {
  const { data, isPending, isError, isFetching, refetch } = useQuery(systemStatusQuery);

  if (isPending) return <SystemStatusSkeleton />;

  return (
    <div>
      <ul className="divide-y">
        {isError ? (
          <StatusRow name="Backend API" status="DOWN" detail="The status check could not be completed." />
        ) : data.reachable ? (
          <>
            <StatusRow
              name="Backend API"
              status="UP"
              detail={`${data.status.application} v${data.status.version}`}
            />
            {Object.entries(data.status.components).map(([key, component]) => (
              <StatusRow
                key={key}
                name={COMPONENT_LABELS[key] ?? key}
                status={component.status}
                detail={component.detail}
              />
            ))}
          </>
        ) : (
          <StatusRow name="Backend API" status="DOWN" detail={data.message} />
        )}
      </ul>
      <Button
        variant="ghost"
        size="sm"
        className="mt-2 -ml-3 text-muted-foreground"
        disabled={isFetching}
        onClick={() => void refetch()}
      >
        <RefreshCw className={isFetching ? "animate-spin" : undefined} aria-hidden="true" />
        {isFetching ? "Checking…" : "Check again"}
      </Button>
    </div>
  );
}

export function SystemStatusSkeleton() {
  return <Skeleton aria-label="Checking services" className="h-52" />;
}
