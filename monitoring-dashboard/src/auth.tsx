import { createContext, useContext, useMemo, useState, type ReactNode } from "react";
import { apiUrl } from "./config";

const TOKEN_KEY = "monitoring.accessToken";

interface AuthContextValue {
  token: string | null;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => sessionStorage.getItem(TOKEN_KEY));

  const value = useMemo<AuthContextValue>(() => ({
    token,
    async login(username, password) {
      const response = await fetch(apiUrl("/api/v1/auth/login"), {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password })
      });
      if (!response.ok) throw new Error(response.status === 401 ? "Incorrect username or password." : "Unable to sign in. Try again.");
      const body = await response.json();
      sessionStorage.setItem(TOKEN_KEY, body.accessToken);
      setToken(body.accessToken);
    },
    logout() {
      sessionStorage.removeItem(TOKEN_KEY);
      setToken(null);
    }
  }), [token]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be inside AuthProvider");
  return value;
}
