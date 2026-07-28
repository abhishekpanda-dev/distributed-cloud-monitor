import type { Metrics, ServerStatus } from "./types";

export const THRESHOLDS = { warning: 80, critical: 90 } as const;
export type DisplayStatus = "Healthy" | "Warning" | "Critical" | "Offline";
export type MetricKey = "cpuUsage" | "memoryUsage" | "diskUsage";

export function metricState(value?: number | null): Exclude<DisplayStatus, "Offline"> | "Unavailable" {
  if (value == null || !Number.isFinite(value)) return "Unavailable";
  if (value >= THRESHOLDS.critical) return "Critical";
  if (value >= THRESHOLDS.warning) return "Warning";
  return "Healthy";
}

export function displayStatus(status: ServerStatus, metrics?: Metrics): DisplayStatus {
  if (status === "DOWN") return "Offline";
  const states = [metrics?.cpuUsage, metrics?.memoryUsage, metrics?.diskUsage].map(metricState);
  if (states.includes("Critical")) return "Critical";
  if (states.includes("Warning")) return "Warning";
  return "Healthy";
}

export const formatPercent = (value?: number | null) =>
  value == null || !Number.isFinite(value) ? "—" : `${value.toFixed(1)}%`;

export function relativeTime(value: string | null) {
  if (!value) return "Never";
  const seconds = Math.max(0, Math.round((Date.now() - new Date(value).getTime()) / 1000));
  if (seconds < 60) return `${seconds}s ago`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`;
  if (seconds < 86400) return `${Math.floor(seconds / 3600)}h ago`;
  return `${Math.floor(seconds / 86400)}d ago`;
}

export const utcTimestamp = (value: string) =>
  new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", dateStyle: "medium", timeStyle: "medium", hour12: false }).format(new Date(value)) + " UTC";

export const humanize = (value: string) =>
  value.toLowerCase().replaceAll("_", " ").replace(/^\w/, (letter) => letter.toUpperCase());

export const RANGE_MS = { "15m": 15 * 60_000, "1h": 60 * 60_000, "6h": 6 * 60 * 60_000, "24h": 24 * 60 * 60_000 } as const;
export type TimeRange = keyof typeof RANGE_MS;

export function filterRange<T extends { recordedAt: string }>(data: T[], range: TimeRange) {
  const newest = Math.max(Date.now(), ...data.map((item) => new Date(item.recordedAt).getTime()));
  return data.filter((item) => new Date(item.recordedAt).getTime() >= newest - RANGE_MS[range]);
}

export function aggregateFleet(histories: Metrics[][]): Metrics[] {
  const buckets = new Map<number, Metrics[]>();
  histories.flat().forEach((metric) => {
    const bucket = Math.floor(new Date(metric.recordedAt).getTime() / 60_000) * 60_000;
    buckets.set(bucket, [...(buckets.get(bucket) ?? []), metric]);
  });
  return [...buckets.entries()].sort(([a], [b]) => a - b).map(([time, values]) => ({
    serverId: "fleet",
    recordedAt: new Date(time).toISOString(),
    receivedAt: new Date(time).toISOString(),
    cpuUsage: values.reduce((sum, value) => sum + value.cpuUsage, 0) / values.length,
    memoryUsage: values.reduce((sum, value) => sum + value.memoryUsage, 0) / values.length,
    diskUsage: values.reduce((sum, value) => sum + value.diskUsage, 0) / values.length
  }));
}
