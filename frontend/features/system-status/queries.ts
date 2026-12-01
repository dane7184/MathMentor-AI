import { queryOptions } from "@tanstack/react-query";

import type { SystemStatusResult } from "@/types/system";

async function getSystemStatus(signal: AbortSignal): Promise<SystemStatusResult> {
  const response = await fetch("/api/system-status", { signal });
  if (!response.ok) throw new Error(`Status request failed with HTTP ${response.status}.`);
  return (await response.json()) as SystemStatusResult;
}

/** Live service health, refreshed every 30 seconds while the page is open. */
export const systemStatusQuery = queryOptions({
  queryKey: ["system-status"] as const,
  queryFn: ({ signal }) => getSystemStatus(signal),
  staleTime: 10_000,
  refetchInterval: 30_000,
});
