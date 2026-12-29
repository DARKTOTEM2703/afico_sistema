/** Único cliente HTTP de la app: un reintento tras renovar la sesión y errores legibles. La sesión viaja en cookies. */
import { API_PATH, SessionExpiredError, renewSession, session } from "@/lib/session";
import type { Page } from "@/lib/types/api.types";

/** Cloud Run escala a cero: el primer arranque puede tardar. */
const TIMEOUT_MS = 45_000;

export class ApiError extends Error {
  constructor(
    /** 0 cuando no hubo respuesta del servidor. */
    public readonly status: number,
    message: string,
    public readonly fields: Record<string, string> = {}
  ) {
    super(message);
    this.name = "ApiError";
  }
}

const DEFAULT_MESSAGES: Record<number, string> = {
  403: "No tienes permiso para esta acción.",
  404: "No se encontró la información.",
  429: "Demasiados intentos. Espera un momento.",
};

/** Aquí un 401 significa credenciales incorrectas, no una sesión por renovar. */
const LOGIN = "/auth/login";

type Params = Record<string, string | number | boolean | null | undefined>;

export function queryString(params: Params = {}): string {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== "");
  return entries.length ? `?${new URLSearchParams(entries.map(([k, v]) => [k, String(v)]))}` : "";
}

async function toApiError(response: Response): Promise<ApiError> {
  const body = await response.json().catch(() => ({}));
  if (body.code === "PASSWORD_CHANGE_REQUIRED") session.requirePasswordChange();
  const message =
    body.message || body.error || DEFAULT_MESSAGES[response.status] || "El servidor no pudo completar la operación.";
  return new ApiError(response.status, message, body.fields);
}

function send(method: string, path: string, body: unknown, credentials: RequestCredentials, timeoutMs: number): Promise<Response> {
  return fetch(`${API_PATH}${path}`, {
    method,
    credentials,
    headers: body === undefined ? undefined : { "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(timeoutMs),
  });
}

async function request(method: string, path: string, body?: unknown, credentials: RequestCredentials = "same-origin", timeoutMs = TIMEOUT_MS): Promise<Response> {
  try {
    const startedAt = Date.now();
    let response = await send(method, path, body, credentials, timeoutMs);
    if (response.status === 401 && credentials !== "omit" && path !== LOGIN && session.userSnapshot()) {
      await renewSession(startedAt);
      response = await send(method, path, body, credentials, timeoutMs);
    }
    if (!response.ok) throw await toApiError(response);
    return response;
  } catch (error) {
    if (error instanceof ApiError) throw error;
    if (error instanceof SessionExpiredError) throw new ApiError(401, error.message);
    throw new ApiError(0, "No hay conexión con el servidor. Revisa tu internet e inténtalo de nuevo.");
  }
}

async function json<T>(response: Response): Promise<T> {
  return response.status === 204 ? (undefined as T) : response.json();
}

export const apiService = {
  get: async <T>(path: string, params?: Params) => json<T>(await request("GET", path + queryString(params))),
  post: async <T>(path: string, body?: unknown, timeoutMs?: number) => json<T>(await request("POST", path, body, undefined, timeoutMs)),
  put: async <T>(path: string, body?: unknown) => json<T>(await request("PUT", path, body)),
  delete: async <T = void>(path: string) => json<T>(await request("DELETE", path)),

  /** Listados: el cuerpo es el arreglo y el total viaja en X-Total-Count. */
  async getPage<T>(path: string, params?: Params): Promise<Page<T>> {
    const response = await request("GET", path + queryString(params));
    const items: T[] = await response.json();
    return { items, total: Number(response.headers.get("X-Total-Count") ?? items.length) };
  },

  /** Portal del cliente y activación de cuenta: nunca envían la sesión del personal. */
  public: {
    get: async <T>(path: string) => json<T>(await request("GET", path, undefined, "omit")),
    post: async <T>(path: string, body?: unknown) => json<T>(await request("POST", path, body, "omit")),
  },
};

export default apiService;
