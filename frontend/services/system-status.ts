import "server-only";

import { connection } from "next/server";

import { getBackendUrl } from "@/lib/env";
import type { ApiResponse } from "@/types/api";
import type { SystemStatus } from "@/types/system";

export type SystemStatusResult =
  | { reachable: true; status: SystemStatus }
  | { reachable: false; message: string };

const REQUEST_TIMEOUT_MS = 5000;

/** Asks the backend for live service health. Never cached: always a fresh probe. */
export async function fetchSystemStatus(): Promise<SystemStatusResult> {
  await connection();

  try {
    const response = await fetch(`${getBackendUrl()}/api/v1/system/status`, {
      cache: "no-store",
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
    if (!response.ok) {
      return { reachable: false, message: `Backend responded with HTTP ${response.status}.` };
    }

    const body = (await response.json()) as ApiResponse<SystemStatus>;
    if (!body.success || !body.data?.components) {
      return { reachable: false, message: "Backend returned an unexpected response." };
    }
    return { reachable: true, status: body.data };
  } catch {
    return { reachable: false, message: "Backend is unreachable." };
  }
}
