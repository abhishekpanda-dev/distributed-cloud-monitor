import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from "react";
import { Navigate, Route, Routes, useNavigate, useParams } from "react-router-dom";
import {
  Activity, AlertTriangle, ArrowLeft, CheckCircle2, ChevronRight, CircleGauge,
  Clock3, Cpu, Database, HardDrive, LogOut, MemoryStick, RefreshCw, Server as ServerIcon, ShieldCheck
} from "lucide-react";
import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { api } from "./api";
import { useAuth } from "./auth";
import { connectRealtime } from "./realtime";
import type { Alert, AlertEvent, HeartbeatEvent, Metrics, Server, StatusEvent, Summary } from "./types";

function LoginPage() {
  const { login, token } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  if (token) return <Navigate to="/" replace />;

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      await login(username, password);
      navigate("/");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to sign in.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="login-page">
      <div className="login-brand">
        <Logo />
        <div className="login-copy">
          <p className="eyebrow">Infrastructure intelligence</p>
          <h1>Every signal.<br /><em>One clear view.</em></h1>
          <p>See the health of your infrastructure in real time, before a small issue becomes an outage.</p>
        </div>
        <div className="signal-preview" aria-hidden="true">
          <div><span>Live signal</span><strong>All systems nominal</strong></div>
          <div className="signal-bars">{Array.from({ length: 25 }, (_, i) => <i key={i} style={{ height: `${18 + ((i * 17) % 55)}%` }} />)}</div>
        </div>
      </div>
      <section className="login-panel">
        <form onSubmit={submit} className="login-form">
          <div>
            <p className="eyebrow">Welcome back</p>
            <h2>Sign in to Pulseboard</h2>
            <p className="muted">Use your administrator credentials to continue.</p>
          </div>
          <label>Username<input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} placeholder="admin" required /></label>
          <label>Password<input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Enter your password" required /></label>
          {error && <div className="form-error" role="alert"><AlertTriangle size={16} />{error}</div>}
          <button className="primary-button" disabled={busy}>{busy ? <><RefreshCw className="spin" size={17} />Signing in…</> : <>Sign in <ChevronRight size={18} /></>}</button>
          <p className="secure-note"><ShieldCheck size={14} /> Encrypted session · Restricted access</p>
        </form>
      </section>
    </main>
  );
}

function Logo() {
  return <div className="logo"><span><Activity size={19} /></span><strong>Pulseboard</strong></div>;
}

function AppShell({ children, connected }: { children: ReactNode; connected: boolean }) {
  const { logout } = useAuth();
  return (
    <div className="app-shell">
      <header>
        <Logo />
        <div className="header-actions">
          <span className={`live-pill ${connected ? "" : "offline"}`}><i />{connected ? "Live" : "Reconnecting"}</span>
          <button className="icon-button" onClick={logout} title="Log out" aria-label="Log out"><LogOut size={18} /></button>
        </div>
      </header>
      {children}
    </div>
  );
}

function useDashboardData(token: string) {
  const [summary, setSummary] = useState<Summary | null>(null);
  const [servers, setServers] = useState<Server[]>([]);
  const [metrics, setMetrics] = useState<Record<string, Metrics>>({});
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [connected, setConnected] = useState(false);

  async function load() {
    setLoading(true); setError("");
    try {
      const [summaryData, serverPage, alertPage] = await Promise.all([api.summary(token), api.servers(token), api.alerts(token)]);
      const latestEntries = await Promise.all(serverPage.content.map(async (server) => {
        try { return [server.id, await api.latest(token, server.id)] as const; } catch { return null; }
      }));
      setSummary(summaryData); setServers(serverPage.content); setAlerts(alertPage.content);
      setMetrics(Object.fromEntries(latestEntries.filter((entry): entry is readonly [string, Metrics] => Boolean(entry))));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load monitoring data.");
    } finally { setLoading(false); }
  }

  useEffect(() => { void load(); }, [token]);
  useEffect(() => connectRealtime(token, {
    connection: setConnected,
    heartbeat: (event: HeartbeatEvent) => setMetrics((current) => ({ ...current, [event.serverId]: event })),
    status: (event: StatusEvent) => {
      setServers((current) => current.map((server) => server.id === event.serverId ? { ...server, status: event.status } : server));
      setSummary((current) => current ? {
        ...current,
        upServers: current.upServers + (event.status === "UP" ? 1 : -1),
        downServers: current.downServers + (event.status === "DOWN" ? 1 : -1)
      } : current);
    },
    alert: (event: AlertEvent) => {
      const alert: Alert = { ...event, id: event.alertId };
      setAlerts((current) => [alert, ...current.filter((item) => item.id !== alert.id)].slice(0, 20));
      setSummary((current) => current ? { ...current, activeAlerts: Math.max(0, current.activeAlerts + (event.eventType === "ALERT_OPENED" ? 1 : -1)) } : current);
    }
  }), [token]);
  return { summary, servers, metrics, alerts, loading, error, connected, reload: load };
}

function DashboardPage() {
  const { token } = useAuth();
  const navigate = useNavigate();
  const data = useDashboardData(token!);
  if (data.loading) return <AppShell connected={false}><LoadingState /></AppShell>;
  if (data.error) return <AppShell connected={false}><ErrorState message={data.error} retry={data.reload} /></AppShell>;
  const cards = [
    ["Total servers", data.summary?.totalServers ?? 0, ServerIcon, "neutral"],
    ["Operational", data.summary?.upServers ?? 0, CheckCircle2, "good"],
    ["Attention needed", data.summary?.downServers ?? 0, AlertTriangle, "bad"],
    ["Active alerts", data.summary?.activeAlerts ?? 0, CircleGauge, "warn"]
  ] as const;
  return (
    <AppShell connected={data.connected}>
      <main className="content">
        <div className="page-title">
          <div><p className="eyebrow">Operations overview</p><h1>System health</h1><p className="muted">Live infrastructure status and resource signals.</p></div>
          <p className="timestamp"><Clock3 size={15} /> Updated {new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}</p>
        </div>
        <section className="summary-grid">
          {cards.map(([label, value, Icon, tone]) => <article className={`summary-card ${tone}`} key={label}><div><p>{label}</p><strong>{value.toString().padStart(2, "0")}</strong></div><span><Icon size={20} /></span></article>)}
        </section>
        <div className="dashboard-grid">
          <section className="panel server-panel">
            <div className="panel-heading"><div><h2>Server fleet</h2><p>Current load across all registered machines</p></div><span>{data.servers.length} nodes</span></div>
            {data.servers.length === 0 ? <EmptyState icon={<ServerIcon />} title="No servers yet" text="Registered servers will appear here." /> :
              <div className="table-wrap"><table>
                <thead><tr><th>Server</th><th>Status</th><th>CPU</th><th>Memory</th><th>Disk</th><th>Last signal</th><th /></tr></thead>
                <tbody>{data.servers.map((server) => {
                  const metric = data.metrics[server.id];
                  return <tr key={server.id} onClick={() => navigate(`/servers/${server.id}`)}>
                    <td><strong>{server.hostname}</strong><small>{server.ipAddress} · {server.osName}</small></td>
                    <td><StatusBadge status={server.status} /></td>
                    <td><MetricCell value={metric?.cpuUsage} /></td><td><MetricCell value={metric?.memoryUsage} /></td><td><MetricCell value={metric?.diskUsage} /></td>
                    <td className="muted">{relativeTime(server.lastHeartbeatAt)}</td><td><ChevronRight size={16} /></td>
                  </tr>;
                })}</tbody>
              </table></div>}
          </section>
          <AlertFeed alerts={data.alerts} servers={data.servers} />
        </div>
      </main>
    </AppShell>
  );
}

function StatusBadge({ status }: { status: "UP" | "DOWN" }) {
  return <span className={`status-badge ${status.toLowerCase()}`}><i />{status}</span>;
}

function MetricCell({ value }: { value?: number }) {
  if (value == null) return <span className="muted">—</span>;
  return <div className="metric-cell"><span>{value.toFixed(1)}%</span><i><b style={{ width: `${Math.min(value, 100)}%` }} /></i></div>;
}

function AlertFeed({ alerts, servers }: { alerts: Alert[]; servers: Server[] }) {
  const names = useMemo(() => Object.fromEntries(servers.map((server) => [server.id, server.hostname])), [servers]);
  return <aside className="panel alerts-panel">
    <div className="panel-heading"><div><h2>Alert feed</h2><p>Most recent events</p></div><span className="alert-count">{alerts.filter((a) => a.status !== "RESOLVED").length}</span></div>
    {alerts.length === 0 ? <EmptyState icon={<CheckCircle2 />} title="All quiet" text="No alerts to show." /> :
      <div className="alert-list">{alerts.map((alert) => <article className={`alert-row ${alert.severity.toLowerCase()}`} key={alert.id}>
        <span className="alert-icon"><AlertTriangle size={15} /></span>
        <div><div><strong>{humanize(alert.alertType)}</strong><time>{relativeTime(alert.createdAt)}</time></div><p>{alert.message}</p><small>{names[alert.serverId] || "Unknown server"} · {humanize(alert.status)}</small></div>
      </article>)}</div>}
  </aside>;
}

function ServerDetailPage() {
  const { id = "" } = useParams();
  const { token } = useAuth();
  const navigate = useNavigate();
  const [server, setServer] = useState<Server | null>(null);
  const [history, setHistory] = useState<Metrics[]>([]);
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [connected, setConnected] = useState(false);
  const load = async () => {
    setLoading(true); setError("");
    try {
      const [serverData, historyData, alertData] = await Promise.all([api.server(token!, id), api.history(token!, id), api.serverAlerts(token!, id)]);
      setServer(serverData); setHistory([...historyData.content].reverse()); setAlerts(alertData);
    } catch (reason) { setError(reason instanceof Error ? reason.message : "Unable to load server."); }
    finally { setLoading(false); }
  };
  useEffect(() => { void load(); }, [id, token]);
  useEffect(() => connectRealtime(token!, {
    connection: setConnected,
    heartbeat: (event) => event.serverId === id && setHistory((current) => [...current, event].slice(-100)),
    status: (event) => event.serverId === id && setServer((current) => current ? { ...current, status: event.status } : current),
    alert: (event) => event.serverId === id && setAlerts((current) => [{ ...event, id: event.alertId }, ...current.filter((item) => item.id !== event.alertId)])
  }), [id, token]);
  if (loading) return <AppShell connected={false}><LoadingState /></AppShell>;
  if (error || !server) return <AppShell connected={false}><ErrorState message={error || "Server not found."} retry={load} /></AppShell>;
  const latest = history.at(-1);
  return <AppShell connected={connected}><main className="content">
    <button className="back-button" onClick={() => navigate("/")}><ArrowLeft size={16} /> System health</button>
    <div className="detail-title"><div><p className="eyebrow">Server detail</p><h1>{server.hostname}</h1><p className="muted">{server.ipAddress} · {server.osName}</p></div><StatusBadge status={server.status} /></div>
    <section className="detail-metrics">
      <MetricCard icon={<Cpu />} label="CPU usage" value={latest?.cpuUsage} />
      <MetricCard icon={<MemoryStick />} label="Memory usage" value={latest?.memoryUsage} />
      <MetricCard icon={<HardDrive />} label="Disk usage" value={latest?.diskUsage} />
    </section>
    <section className="panel chart-panel">
      <div className="panel-heading"><div><h2>Resource history</h2><p>Latest {history.length} heartbeat samples</p></div><div className="legend"><span className="cpu">CPU</span><span className="memory">Memory</span><span className="disk">Disk</span></div></div>
      {history.length === 0 ? <EmptyState icon={<Database />} title="No metrics recorded" text="Historical samples will appear after the first heartbeat." /> :
        <div className="chart-container"><ResponsiveContainer width="100%" height="100%"><LineChart data={history}>
          <CartesianGrid stroke="#252a31" vertical={false} /><XAxis dataKey="recordedAt" tickFormatter={(v) => new Date(v).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })} stroke="#717881" tickLine={false} axisLine={false} />
          <YAxis domain={[0, 100]} stroke="#717881" tickFormatter={(v) => `${v}%`} tickLine={false} axisLine={false} />
          <Tooltip contentStyle={{ background: "#171a1f", border: "1px solid #30353d", borderRadius: 10 }} labelFormatter={(v) => new Date(v).toLocaleString()} formatter={(v) => [`${Number(v).toFixed(1)}%`]} />
          <Line type="monotone" dataKey="cpuUsage" name="CPU" stroke="#d8ff3e" strokeWidth={2} dot={false} />
          <Line type="monotone" dataKey="memoryUsage" name="Memory" stroke="#8b7cff" strokeWidth={2} dot={false} />
          <Line type="monotone" dataKey="diskUsage" name="Disk" stroke="#48c7e8" strokeWidth={2} dot={false} />
        </LineChart></ResponsiveContainer></div>}
    </section>
    <AlertFeed alerts={alerts} servers={[server]} />
  </main></AppShell>;
}

function MetricCard({ icon, label, value }: { icon: ReactNode; label: string; value?: number }) {
  return <article className="detail-metric"><span>{icon}</span><div><p>{label}</p><strong>{value == null ? "—" : `${value.toFixed(1)}%`}</strong></div><i><b style={{ width: `${Math.min(value || 0, 100)}%` }} /></i></article>;
}

function LoadingState() {
  return <main className="state-page" aria-label="Loading"><RefreshCw className="spin" /><h2>Reading system signals</h2><p>Building the latest infrastructure snapshot…</p></main>;
}
function ErrorState({ message, retry }: { message: string; retry: () => void }) {
  return <main className="state-page"><AlertTriangle /><h2>We lost the signal</h2><p>{message}</p><button className="primary-button compact" onClick={retry}><RefreshCw size={16} />Try again</button></main>;
}
function EmptyState({ icon, title, text }: { icon: ReactNode; title: string; text: string }) {
  return <div className="empty-state">{icon}<strong>{title}</strong><p>{text}</p></div>;
}
function relativeTime(value: string | null) {
  if (!value) return "Never";
  const seconds = Math.max(0, Math.round((Date.now() - new Date(value).getTime()) / 1000));
  if (seconds < 60) return `${seconds}s ago`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`;
  return `${Math.floor(seconds / 3600)}h ago`;
}
const humanize = (value: string) => value.toLowerCase().replaceAll("_", " ").replace(/^\w/, (letter) => letter.toUpperCase());

function ProtectedRoutes() {
  const { token } = useAuth();
  if (!token) return <Navigate to="/login" replace />;
  return <Routes><Route path="/" element={<DashboardPage />} /><Route path="/servers/:id" element={<ServerDetailPage />} /><Route path="*" element={<Navigate to="/" replace />} /></Routes>;
}

export default function App() {
  return <Routes><Route path="/login" element={<LoginPage />} /><Route path="/*" element={<ProtectedRoutes />} /></Routes>;
}
