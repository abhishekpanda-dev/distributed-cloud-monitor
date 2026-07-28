export type ServerStatus = "UP" | "DOWN";

export interface Summary {
  totalServers: number;
  upServers: number;
  downServers: number;
  activeAlerts: number;
}

export interface Server {
  id: string;
  hostname: string;
  ipAddress: string;
  osName: string;
  status: ServerStatus;
  registeredAt: string;
  lastHeartbeatAt: string | null;
}

export interface Metrics {
  heartbeatId?: string;
  id?: string;
  serverId: string;
  cpuUsage: number;
  memoryUsage: number;
  diskUsage: number;
  recordedAt: string;
  receivedAt: string;
}

export interface Alert {
  id: string;
  serverId: string;
  alertType: string;
  severity: "INFO" | "WARNING" | "CRITICAL";
  status: string;
  message: string;
  createdAt: string;
  resolvedAt: string | null;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
}

export interface HeartbeatEvent extends Metrics {
  eventType: "HEARTBEAT_ACCEPTED";
  hostname: string;
}

export interface StatusEvent {
  eventType: "SERVER_DOWN" | "SERVER_RECOVERED";
  serverId: string;
  hostname: string;
  status: ServerStatus;
  previousStatus: ServerStatus;
  occurredAt: string;
}

export interface AlertEvent extends Omit<Alert, "id"> {
  eventType: "ALERT_OPENED" | "ALERT_RESOLVED";
  alertId: string;
  occurredAt: string;
}
