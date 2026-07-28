export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080").replace(/\/$/, "");
export const WS_URL = import.meta.env.VITE_WS_URL || `${API_BASE_URL.replace(/^http/, "ws")}/ws`;
export const apiUrl = (path: string) => `${API_BASE_URL}${path}`;
