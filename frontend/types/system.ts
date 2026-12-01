export type ServiceStatus = "UP" | "DEGRADED" | "DOWN";

export interface ComponentStatus {
  status: ServiceStatus;
  detail: string;
}

export interface SystemStatus {
  application: string;
  version: string;
  status: ServiceStatus;
  components: Record<string, ComponentStatus>;
}

/** What the frontend knows about the backend: its status report, or why it has none. */
export type SystemStatusResult =
  | { reachable: true; status: SystemStatus }
  | { reachable: false; message: string };
