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
