/** Único cliente HTTP de la app: token vigente, un reintento tras renovar la sesión y errores legibles. */
import { envConfig } from "@/lib/config/env.config";
import { SessionExpiredError, validToken } from "@/lib/session";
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

type Params = Record<string, string | number | boolean | null | undefined>;

export function queryString(params: Params = {}): string {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== "");
  return entries.length ? `?${new URLSearchParams(entries.map(([k, v]) => [k, String(v)]))}` : "";
}

async function toApiError(response: Response): Promise<ApiError> {
  const body = await response.json().catch(() => ({}));
  const message =
    body.message || body.error || DEFAULT_MESSAGES[response.status] || "El servidor no pudo completar la operación.";
  return new ApiError(response.status, message, body.fields);
}

async function send(method: string, path: string, body: unknown, token: string | null, timeoutMs: number): Promise<Response> {
  const headers: Record<string, string> = {};
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (token) headers.Authorization = `Bearer ${token}`;
  return fetch(`${envConfig.apiUrl}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(timeoutMs),
  });
}

async function request(method: string, path: string, body?: unknown, anonymous = false, timeoutMs = TIMEOUT_MS): Promise<Response> {
  try {
    const token = anonymous ? null : await validToken();
    let response = await send(method, path, body, token, timeoutMs);
    if (response.status === 401 && token) {
      response = await send(method, path, body, await validToken(token), timeoutMs);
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
  post: async <T>(path: string, body?: unknown, timeoutMs?: number) => json<T>(await request("POST", path, body, false, timeoutMs)),
  put: async <T>(path: string, body?: unknown) => json<T>(await request("PUT", path, body)),
  delete: async <T = void>(path: string) => json<T>(await request("DELETE", path)),

  /** Listados: el cuerpo es el arreglo y el total viaja en X-Total-Count. */
  async getPage<T>(path: string, params?: Params): Promise<Page<T>> {
    const response = await request("GET", path + queryString(params));
    const items: T[] = await response.json();
    return { items, total: Number(response.headers.get("X-Total-Count") ?? items.length) };
  },

  /** Rutas públicas (inicio de sesión, portal del cliente): nunca envían el token del personal. */
  public: {
    get: async <T>(path: string) => json<T>(await request("GET", path, undefined, true)),
    post: async <T>(path: string, body?: unknown) => json<T>(await request("POST", path, body, true)),
  },
};

export default apiService;
