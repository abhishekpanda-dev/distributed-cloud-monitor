import { useMemo, useState, type KeyboardEvent, type ReactNode } from "react";
import { AlertTriangle, CheckCircle2, RefreshCw } from "lucide-react";
import {
  CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis
} from "recharts";
import type { Alert, Metrics, Server } from "./types";
import {
  THRESHOLDS, displayStatus, filterRange, formatPercent, humanize, metricState,
  relativeTime, utcTimestamp, type DisplayStatus, type MetricKey, type TimeRange
} from "./monitoring";

export function StatusBadge({ status }: { status: DisplayStatus }) {
  return <span className={`status-badge status-${status.toLowerCase()}`}><i />{status}</span>;
}

export function UtilizationCell({ value, label }: { value?: number; label: string }) {
  if (value == null) return <span className="muted" aria-label={`${label} unavailable`}>—</span>;
  const state = metricState(value).toLowerCase();
  return <div className={`utilization utilization-${state}`} aria-label={`${label} ${value.toFixed(1)} percent, ${state}`}>
    <span>{formatPercent(value)}</span><i role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={value}><b style={{ width: `${Math.min(value, 100)}%` }} /></i>
  </div>;
}

export function SummaryMetricCard({ label, value, supporting, tone = "" }: { label: string; value: number; supporting: string; tone?: string }) {
  return <article className={`summary-card ${tone}`}><p>{label}</p><strong>{value}</strong><small>{supporting}</small></article>;
}

const metricMeta: Record<MetricKey, { label: string; color: string }> = {
  cpuUsage: { label: "CPU", color: "#58a6ff" },
  memoryUsage: { label: "Memory", color: "#a371f7" },
  diskUsage: { label: "Disk", color: "#3fb950" }
};

export function ResourceUsageChart({ data, subtitle }: { data: Metrics[]; subtitle: string }) {
  const [enabled, setEnabled] = useState<MetricKey[]>(["cpuUsage", "memoryUsage", "diskUsage"]);
  const [range, setRange] = useState<TimeRange>("1h");
  const primary = enabled[0] ?? "cpuUsage";
  const ranged = useMemo(() => filterRange(data, range), [data]);
  const values = ranged.map((item) => item[primary]).filter(Number.isFinite);
  const current = values.at(-1);
  const peak = values.length ? Math.max(...values) : undefined;
  const average = values.length ? values.reduce((a, b) => a + b, 0) / values.length : undefined;
  return <div className="resource-chart">
    <div className="chart-copy"><div><h2>Resource usage</h2><p>{subtitle}</p></div><span className="timezone">UTC</span></div>
    <ChartControls enabled={enabled} range={range} onMetric={(key) => setEnabled((current) => current.includes(key) ? (current.length === 1 ? current : current.filter((item) => item !== key)) : [...current, key])} onRange={setRange} />
    {ranged.length === 0 ? <EmptyState title="Waiting for data" text="Metrics will appear after the first heartbeat." /> : <>
      <div className="chart-summary"><span>CPU</span> Current <strong>{formatPercent(current)}</strong><i /> Peak <strong>{formatPercent(peak)}</strong><i /> Average <strong>{formatPercent(average)}</strong></div>
      <div className="chart-container"><ResponsiveContainer width="100%" height="100%"><LineChart data={ranged} margin={{ top: 12, right: 24, bottom: 4, left: 0 }}>
        <CartesianGrid stroke="#30363d" strokeOpacity={.55} vertical={false} />
        <XAxis dataKey="recordedAt" tickFormatter={(v) => new Date(v).toLocaleTimeString("en-GB", { timeZone: "UTC", hour: "2-digit", minute: "2-digit" })} tick={{ fill: "#8b949e", fontSize: 12 }} tickLine={false} axisLine={false} minTickGap={40} />
        <YAxis domain={[0, 100]} ticks={[0, 25, 50, 75, 100]} tickFormatter={(v) => `${v}%`} tick={{ fill: "#8b949e", fontSize: 12 }} tickLine={false} axisLine={false} width={44} />
        <Tooltip cursor={{ stroke: "#8b949e", strokeDasharray: "3 3" }} content={<ChartTooltip />} />
        <ReferenceLine y={THRESHOLDS.warning} stroke="#d29922" strokeDasharray="4 5" label={{ value: "Warning", fill: "#d29922", fontSize: 11, position: "insideTopRight" }} />
        <ReferenceLine y={THRESHOLDS.critical} stroke="#f85149" strokeDasharray="4 5" label={{ value: "Critical", fill: "#f85149", fontSize: 11, position: "insideTopRight" }} />
        {enabled.map((key) => <Line key={key} type="linear" dataKey={key} name={metricMeta[key].label} stroke={metricMeta[key].color} strokeWidth={2} dot={false} activeDot={{ r: 4 }} connectNulls={false} isAnimationActive={false} />)}
      </LineChart></ResponsiveContainer></div>
    </>}
  </div>;
}

function ChartTooltip({ active, label, payload }: { active?: boolean; label?: string; payload?: Array<{ name: string; value: number; color: string }> }) {
  if (!active || !payload?.length || !label) return null;
  return <div className="chart-tooltip"><strong>{utcTimestamp(label)}</strong>{payload.map((item) => <div key={item.name}><span><i style={{ background: item.color }} />{item.name}</span><b>{formatPercent(item.value)}</b><em>{metricState(item.value)}</em></div>)}</div>;
}

function ChartControls({ enabled, range, onMetric, onRange }: { enabled: MetricKey[]; range: TimeRange; onMetric: (key: MetricKey) => void; onRange: (range: TimeRange) => void }) {
  return <div className="chart-controls">
    <div className="segmented" aria-label="Metrics">{(Object.keys(metricMeta) as MetricKey[]).map((key) => <button type="button" key={key} onClick={() => onMetric(key)} className={enabled.includes(key) ? "active" : ""} aria-pressed={enabled.includes(key)}>{metricMeta[key].label}</button>)}</div>
    <div className="segmented" aria-label="Time range">{(["15m", "1h", "6h", "24h"] as TimeRange[]).map((item) => <button type="button" key={item} onClick={() => onRange(item)} className={range === item ? "active" : ""} aria-pressed={range === item}>{item}</button>)}</div>
  </div>;
}

export function IncidentList({ alerts, servers, limit = 5 }: { alerts: Alert[]; servers: Server[]; limit?: number }) {
  const names = Object.fromEntries(servers.map((server) => [server.id, server.hostname]));
  const active = alerts.filter((alert) => alert.status !== "RESOLVED").slice(0, limit);
  return <div className="incident-list">{active.length === 0 ? <EmptyState title="No active incidents" text="All monitored servers are currently within configured thresholds." icon={<CheckCircle2 />} /> :
    active.map((alert) => <article className="incident-row" key={alert.id}>
      <span className={`severity severity-${alert.severity.toLowerCase()}`}>{humanize(alert.severity)}</span>
      <strong>{humanize(alert.alertType)}</strong>
      <p className="muted mono">{names[alert.serverId] || "Unknown server"} · {relativeTime(alert.createdAt)}</p>
      <small>{humanize(alert.status)}</small>
    </article>)}</div>;
}

export function ServerTable({ servers, metrics, onOpen }: { servers: Server[]; metrics: Record<string, Metrics>; onOpen: (id: string) => void }) {
  const open = (event: KeyboardEvent<HTMLTableRowElement>, id: string) => {
    if (event.key === "Enter" || event.key === " ") { event.preventDefault(); onOpen(id); }
  };
  return <div className="table-wrap"><table><thead><tr><th>Name</th><th>Status</th><th>CPU</th><th>Memory</th><th>Disk</th><th>Active alerts</th><th>Last heartbeat</th></tr></thead>
    <tbody>{servers.map((server) => { const metric = metrics[server.id]; return <tr key={server.id} tabIndex={0} onClick={() => onOpen(server.id)} onKeyDown={(e) => open(e, server.id)} aria-label={`Open ${server.hostname}`}>
      <td><strong className="mono">{server.hostname}</strong><small className="mono">{server.ipAddress} · {server.osName}</small></td>
      <td><StatusBadge status={displayStatus(server.status, metric)} /></td>
      <td><UtilizationCell value={metric?.cpuUsage} label={`${server.hostname} CPU`} /></td><td><UtilizationCell value={metric?.memoryUsage} label={`${server.hostname} memory`} /></td><td><UtilizationCell value={metric?.diskUsage} label={`${server.hostname} disk`} /></td>
      <td>—</td><td title={server.lastHeartbeatAt ? utcTimestamp(server.lastHeartbeatAt) : undefined}>{relativeTime(server.lastHeartbeatAt)}</td>
    </tr>; })}</tbody></table></div>;
}

export function EmptyState({ icon, title, text }: { icon?: ReactNode; title: string; text: string }) {
  return <div className="empty-state">{icon}<strong>{title}</strong><p>{text}</p></div>;
}
export function ErrorState({ message, retry }: { message: string; retry: () => void }) {
  return <main className="state-page" role="alert"><AlertTriangle /><h2>Unable to load monitoring data</h2><p>{message}</p><button className="primary-button compact" onClick={retry}><RefreshCw size={16} />Retry</button></main>;
}
export function LoadingState() {
  return <main className="content" aria-label="Loading monitoring data"><div className="skeleton title-skeleton" /><div className="summary-grid">{[1,2,3,4].map((i) => <div className="skeleton card-skeleton" key={i} />)}</div><div className="skeleton chart-skeleton" /></main>;
}
