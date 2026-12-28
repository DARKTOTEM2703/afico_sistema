/** Sesión del navegador: guarda los tokens, los renueva una sola vez a la vez y avisa a la interfaz de los cambios. */
import { envConfig } from "@/lib/config/env.config";
import { ROLE_COOKIE } from "@/lib/roles";
import type { AuthResponse, SessionUser, UserRole } from "@/lib/types/auth.types";

const TOKEN = "token";
const REFRESH = "refreshToken";
const USER = "user";
const COOKIE_DAYS = 7;
const EXPIRY_MARGIN_MS = 30_000;

export class SessionExpiredError extends Error {
  constructor() {
    super("Tu sesión terminó. Vuelve a iniciar sesión.");
    this.name = "SessionExpiredError";
  }
}

const listeners = new Set<() => void>();
const notify = () => listeners.forEach((listener) => listener());

/** El middleware solo necesita el rol para decidir la navegación; el token nunca viaja al servidor web. */
function writeRoleCookie(role: UserRole | null) {
  const secure = window.location.protocol === "https:" ? "; Secure" : "";
  const maxAge = role ? COOKIE_DAYS * 86_400 : 0;
  document.cookie = `${ROLE_COOKIE}=${role ?? ""}; path=/; max-age=${maxAge}; SameSite=Lax${secure}`;
}

export function isExpired(token: string, now = Date.now()): boolean {
  try {
    const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(atob(payload)).exp * 1000 - EXPIRY_MARGIN_MS <= now;
  } catch {
    return true;
  }
}

export const session = {
  subscribe(listener: () => void) {
    listeners.add(listener);
    window.addEventListener("storage", listener); // otra pestaña inició o cerró sesión
    return () => {
      listeners.delete(listener);
      window.removeEventListener("storage", listener);
    };
  },

  /** Texto crudo para que useSyncExternalStore compare por valor. */
  userSnapshot: () => localStorage.getItem(USER),
  refreshToken: () => localStorage.getItem(REFRESH),

  save(auth: AuthResponse) {
    const user: SessionUser = auth.user;
    localStorage.setItem(TOKEN, auth.token);
    localStorage.setItem(REFRESH, auth.refreshToken);
    localStorage.setItem(USER, JSON.stringify(user));
    writeRoleCookie(user.role);
    notify();
  },

  clear() {
    [TOKEN, REFRESH, USER].forEach((key) => localStorage.removeItem(key));
    writeRoleCookie(null);
    notify();
  },
};

let renewal: Promise<string> | null = null;

/** Devuelve un token vigente. `rejected` es el token que la API acaba de rechazar. */
export async function validToken(rejected?: string): Promise<string | null> {
  const token = localStorage.getItem(TOKEN);
  if (!token) return null;
  if (token !== rejected && !isExpired(token)) return token;
  renewal ??= withTabLock(() => renew(token)).finally(() => {
    renewal = null;
  });
  return renewal;
}

/** El refresh token es de un solo uso: dos pestañas no deben gastarlo a la vez. */
function withTabLock<T>(task: () => Promise<T>): Promise<T> {
  return navigator.locks ? (navigator.locks.request("afico-session", task) as Promise<T>) : task();
}

async function renew(stale: string): Promise<string> {
  const current = localStorage.getItem(TOKEN);
  if (current && current !== stale && !isExpired(current)) return current; // otra pestaña ya la renovó

  const refreshToken = localStorage.getItem(REFRESH);
  if (refreshToken) {
    const response = await fetch(`${envConfig.apiUrl}/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken }),
    });
    if (response.ok) {
      const auth: AuthResponse = await response.json();
      session.save(auth);
      return auth.token;
    }
    // Un 5xx o un 429 es pasajero: no se cierra la sesión por una falla del servidor
    if (response.status >= 500 || response.status === 429) {
      throw new Error("El servidor no respondió. Inténtalo de nuevo en un momento.");
    }
  }
  session.clear();
  throw new SessionExpiredError();
}
