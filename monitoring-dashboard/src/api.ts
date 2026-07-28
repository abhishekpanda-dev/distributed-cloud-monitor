import { apiUrl } from "./config";
import type { Alert, Metrics, Page, Server, Summary } from "./types";

async function request<T>(path: string, token: string): Promise<T> {
  const response = await fetch(apiUrl(path), { headers: { Authorization: `Bearer ${token}` } });
  if (!response.ok) {
    if (response.status === 401) throw new Error("Your session has expired.");
    throw new Error("Monitoring data is temporarily unavailable.");
  }
  return response.json();
}

export const api = {
  summary: (token: string) => request<Summary>("/api/v1/dashboard/summary", token),
  servers: (token: string) => request<Page<Server>>("/api/v1/servers?size=100", token),
  server: (token: string, id: string) => request<Server>(`/api/v1/servers/${id}`, token),
  latest: (token: string, id: string) => request<Metrics>(`/api/v1/servers/${id}/metrics/latest`, token),
  history: (token: string, id: string) => request<Page<Metrics>>(`/api/v1/servers/${id}/metrics/history?size=100`, token),
  alerts: (token: string) => request<Page<Alert>>("/api/v1/alerts?size=20", token),
  serverAlerts: (token: string, id: string) => request<Alert[]>(`/api/v1/servers/${id}/alerts`, token)
};
