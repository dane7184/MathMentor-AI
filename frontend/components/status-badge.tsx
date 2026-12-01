import { Badge, type BadgeProps } from "@/components/ui/badge";
import type { ServiceStatus } from "@/types/system";

const VARIANTS: Record<ServiceStatus, BadgeProps["variant"]> = {
  UP: "success",
  DEGRADED: "warning",
  DOWN: "danger",
};

const LABELS: Record<ServiceStatus, string> = {
  UP: "Up",
  DEGRADED: "Degraded",
  DOWN: "Down",
};

export function StatusBadge({ status }: { status: ServiceStatus }) {
  return <Badge variant={VARIANTS[status]}>{LABELS[status]}</Badge>;
}
