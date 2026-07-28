const configuredApiUrl = import.meta.env.VITE_API_BASE_URL?.trim();
export const API_BASE_URL = (configuredApiUrl || window.location.origin).replace(/\/$/, "");
export const WS_URL = import.meta.env.VITE_WS_URL || `${API_BASE_URL.replace(/^http/, "ws")}/ws`;
export const apiUrl = (path: string) => `${API_BASE_URL}${path}`;
