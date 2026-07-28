import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import App from "../App";
import { AuthProvider } from "../auth";

const realtimeHandlers = vi.hoisted(() => ({ current: null as null | {
  heartbeat: (value: unknown) => void;
  alert: (value: unknown) => void;
  status: (value: unknown) => void;
  connection?: (value: boolean) => void;
} }));

vi.mock("../realtime", () => ({
  connectRealtime: (_token: string, handlers: typeof realtimeHandlers.current) => {
    realtimeHandlers.current = handlers;
    handlers?.connection?.(true);
    return () => undefined;
  }
}));

function renderApp(route = "/") {
  return render(<MemoryRouter initialEntries={[route]}><AuthProvider><App /></AuthProvider></MemoryRouter>);
}

const server = {
  id: "server-1", hostname: "edge-prod-01", ipAddress: "10.0.0.12", osName: "Ubuntu 24.04",
  status: "UP", registeredAt: "2026-07-28T09:00:00Z", lastHeartbeatAt: new Date().toISOString()
};

function mockDashboardFetch() {
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
    const path = String(input);
    let body: unknown = {};
    if (path.includes("/dashboard/summary")) body = { totalServers: 1, upServers: 1, downServers: 0, activeAlerts: 0 };
    else if (path.includes("/metrics/latest")) body = { serverId: "server-1", cpuUsage: 21.4, memoryUsage: 54.2, diskUsage: 68.8, recordedAt: new Date().toISOString(), receivedAt: new Date().toISOString() };
    else if (path.includes("/servers?")) body = { content: [server], totalElements: 1, totalPages: 1 };
    else if (path.includes("/alerts?")) body = { content: [], totalElements: 0, totalPages: 0 };
    return { ok: true, json: async () => body } as Response;
  }));
}

describe("monitoring dashboard", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("logs in and stores the access token", async () => {
    vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
      if (String(input).includes("/auth/login")) return { ok: true, json: async () => ({ accessToken: "jwt-token" }) } as Response;
      return { ok: true, json: async () => ({ content: [], totalServers: 0, upServers: 0, downServers: 0, activeAlerts: 0 }) } as Response;
    }));
    renderApp("/login");
    await userEvent.type(screen.getByLabelText("Username"), "admin");
    await userEvent.type(screen.getByLabelText("Password"), "secret");
    await userEvent.click(screen.getByRole("button", { name: /sign in/i }));
    await waitFor(() => expect(sessionStorage.getItem("monitoring.accessToken")).toBe("jwt-token"));
    expect(await screen.findByText("Infrastructure overview")).toBeInTheDocument();
  });

  it("renders servers and their latest metrics from REST", async () => {
    sessionStorage.setItem("monitoring.accessToken", "jwt-token");
    mockDashboardFetch();
    renderApp();
    expect(await screen.findByText("edge-prod-01")).toBeInTheDocument();
    expect(screen.getByText("21.4%")).toBeInTheDocument();
    expect(screen.getByText("54.2%")).toBeInTheDocument();
    expect(screen.getByText("68.8%")).toBeInTheDocument();
    expect(screen.getAllByText("Healthy").length).toBeGreaterThan(0);
  });

  it("applies authenticated real-time heartbeat and status events", async () => {
    sessionStorage.setItem("monitoring.accessToken", "jwt-token");
    mockDashboardFetch();
    renderApp();
    await screen.findByText("edge-prod-01");
    fireEvent(window, new Event("focus"));
    realtimeHandlers.current!.heartbeat({
      eventType: "HEARTBEAT_ACCEPTED", serverId: "server-1", hostname: "edge-prod-01",
      cpuUsage: 92.6, memoryUsage: 61.1, diskUsage: 70.2, recordedAt: new Date().toISOString(), receivedAt: new Date().toISOString()
    });
    realtimeHandlers.current!.status({
      eventType: "SERVER_DOWN", serverId: "server-1", hostname: "edge-prod-01",
      previousStatus: "UP", status: "DOWN", occurredAt: new Date().toISOString()
    });
    expect((await screen.findAllByText("92.6%")).length).toBeGreaterThan(0);
    expect(screen.getAllByText("Offline").length).toBeGreaterThan(0);
  });
});
