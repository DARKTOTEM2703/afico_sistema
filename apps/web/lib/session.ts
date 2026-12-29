/**
 * Sesión vista desde el navegador. Los tokens viven en cookies httpOnly que solo maneja el servidor web; aquí queda
 * quién es la persona, para pintar la interfaz, y la coordinación entre pestañas.
 */
import type { SessionUser } from "@/lib/types/auth.types";

export const API_PATH = "/api/v1";
const USER = "user";
const OPENED_AT = "sessionOpenedAt";
const LOGOUT_PENDING = "logoutPending";

export class SessionExpiredError extends Error {
  constructor() {
    super("Tu sesión terminó. Vuelve a iniciar sesión.");
    this.name = "SessionExpiredError";
  }
}

const listeners = new Set<() => void>();
const notify = () => listeners.forEach((listener) => listener());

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

  save(user: SessionUser) {
    localStorage.setItem(USER, JSON.stringify(user));
    localStorage.setItem(OPENED_AT, String(Date.now()));
    localStorage.removeItem(LOGOUT_PENDING);
    notify();
  },

  clear() {
    localStorage.removeItem(USER);
    notify();
  },

  /** La API avisó que la contraseña es temporal: la interfaz lleva a cambiarla. */
  requirePasswordChange() {
    const user = localStorage.getItem(USER);
    if (!user) return;
    localStorage.setItem(USER, JSON.stringify({ ...JSON.parse(user), requiresPasswordChange: true }));
    notify();
  },
};

/** Abrir, renovar y cerrar sesión cambian las mismas cookies: nunca dos a la vez, ni en pestañas distintas. */
export function withSessionLock<T>(task: () => Promise<T>): Promise<T> {
  return navigator.locks ? (navigator.locks.request("afico-session", task) as Promise<T>) : task();
}

let renewal: Promise<void> | null = null;

/** Renueva la sesión tras un 401. `since` es cuándo salió la petición rechazada. */
export function renewSession(since: number): Promise<void> {
  renewal ??= withSessionLock(() => renew(since)).finally(() => {
    renewal = null;
  });
  return renewal;
}

async function renew(since: number): Promise<void> {
  if (Number(localStorage.getItem(OPENED_AT)) > since) return; // ya la renovó otra petición u otra pestaña
  const response = await fetch(`${API_PATH}/auth/refresh`, { method: "POST" });
  if (response.ok) {
    session.save((await response.json()).user);
    return;
  }
  // Un 5xx o un 429 es pasajero: no se cierra la sesión por una falla del servidor
  if (response.status >= 500 || response.status === 429) {
    throw new Error("El servidor no respondió. Inténtalo de nuevo en un momento.");
  }
  session.clear();
  throw new SessionExpiredError();
}

/** Cierra la sesión en pantalla de inmediato. Sin red las cookies no se pueden borrar: queda anotado para después. */
export function endSession(): Promise<void> {
  localStorage.setItem(LOGOUT_PENDING, "1");
  session.clear();
  return finishPendingLogout();
}

/** Completa un cierre de sesión que se quedó sin red. */
export function finishPendingLogout(): Promise<void> {
  if (!localStorage.getItem(LOGOUT_PENDING)) return Promise.resolve();
  return withSessionLock(async () => {
    if (!localStorage.getItem(LOGOUT_PENDING)) return; // entretanto alguien inició sesión
    const response = await fetch(`${API_PATH}/auth/logout`, { method: "POST" }).catch(() => null);
    if (response?.ok) localStorage.removeItem(LOGOUT_PENDING);
  });
}
