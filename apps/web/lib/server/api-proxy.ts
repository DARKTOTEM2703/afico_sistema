/**
 * Puerta única entre el navegador y la API. El navegador solo habla con este sitio y se identifica con cookies
 * httpOnly; aquí se cambian por el token que espera la API, y los tokens que ella devuelve nunca salen en el cuerpo.
 */
import { NextResponse, type NextRequest } from "next/server";
import type { SessionUser } from "@/lib/types/auth.types";
import { accessToken, closeSession, openSession, refreshToken } from "./session-cookies";

const PREFIX = "/api/v1";
const REQUEST_HEADERS = ["accept", "accept-language", "content-type", "user-agent"];
const RESPONSE_HEADERS = ["content-type", "content-disposition", "retry-after", "x-total-count"];

interface ApiAuthResponse {
  token?: string;
  refreshToken?: string;
  user?: SessionUser;
}

const apiUrl = () => (process.env.API_URL || "http://localhost:8888/afico-core").replace(/\/$/, "");

function reply(status: number, body: unknown): NextResponse {
  return NextResponse.json(body, { status, headers: { "Cache-Control": "no-store" } });
}

/** Otro sitio no debe poder dar órdenes con la sesión de la persona (CSRF). Se suma a SameSite=Strict. */
function isSameOrigin(request: NextRequest): boolean {
  const site = request.headers.get("sec-fetch-site");
  if (site) return site === "same-origin";
  if (request.method === "GET") return true; // navegadores sin Fetch Metadata: en lecturas basta SameSite
  const origin = request.headers.get("origin");
  return !!origin && URL.canParse(origin) && new URL(origin).host === request.headers.get("host");
}

function forwardedHeaders(request: NextRequest): Headers {
  const headers = new Headers();
  for (const name of REQUEST_HEADERS) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  // Vercel sobrescribe este encabezado con la IP real; fuera de ahí lo podría inventar quien llama
  const ip = process.env.VERCEL ? request.headers.get("x-forwarded-for")?.split(",")[0].trim() : undefined;
  if (ip && process.env.WEB_PROXY_KEY) {
    headers.set("X-Afico-Client-Ip", ip);
    headers.set("X-Afico-Web-Key", process.env.WEB_PROXY_KEY);
  }
  return headers;
}

async function callApi(request: NextRequest, path: string, headers: Headers, body?: BodyInit): Promise<NextResponse> {
  try {
    const upstream = await fetch(`${apiUrl()}${path}${request.nextUrl.search}`, {
      method: request.method,
      headers,
      body,
      cache: "no-store",
      redirect: "manual",
      signal: request.signal,
    });
    const response = new NextResponse(upstream.body, { status: upstream.status });
    for (const name of RESPONSE_HEADERS) {
      const value = upstream.headers.get(name);
      if (value) response.headers.set(name, value);
    }
    response.headers.set("Cache-Control", "no-store");
    return response;
  } catch {
    return reply(502, { message: "El servidor no respondió. Inténtalo de nuevo en un momento." });
  }
}

/** Inicio y renovación de sesión: los tokens pasan a cookies y al navegador solo le llega quién es la persona. */
async function startSession(request: NextRequest, api: NextResponse): Promise<NextResponse> {
  if (!api.ok) return api;
  const { token, refreshToken: refresh, user, ...rest }: ApiAuthResponse = await api.json();
  const response = reply(200, { ...rest, user });
  // Los clientes usan su enlace personal: no se les abre sesión del personal
  if (token && refresh && user && user.role !== "CLIENT") openSession(request, response, token, refresh, user.role);
  return response;
}

async function renew(request: NextRequest, headers: Headers): Promise<NextResponse> {
  const refresh = refreshToken(request);
  headers.set("content-type", "application/json");
  const api = refresh
    ? await callApi(request, `${PREFIX}/auth/refresh`, headers, JSON.stringify({ refreshToken: refresh }))
    : reply(401, { message: "No hay sesión" });
  const response = await startSession(request, api);
  if (api.status === 401 || api.status === 403) closeSession(request, response);
  return response;
}

/** Las cookies se borran aunque la API no responda: en un equipo compartido la sesión no puede quedar abierta. */
async function logout(request: NextRequest, headers: Headers): Promise<NextResponse> {
  const refresh = refreshToken(request);
  headers.set("content-type", "application/json");
  if (refresh) await callApi(request, `${PREFIX}/auth/logout`, headers, JSON.stringify({ refreshToken: refresh }));
  const response = new NextResponse(null, { status: 204 });
  closeSession(request, response);
  return response;
}

export async function proxyToApi(request: NextRequest): Promise<NextResponse> {
  if (!isSameOrigin(request)) return reply(403, { message: "Solicitud no permitida desde otro sitio" });
  const path = request.nextUrl.pathname;
  if (!path.startsWith(`${PREFIX}/`)) return reply(404, { message: "No encontrado" });
  const headers = forwardedHeaders(request);
  if (request.method === "POST" && path === `${PREFIX}/auth/refresh`) return renew(request, headers);
  if (request.method === "POST" && path === `${PREFIX}/auth/logout`) return logout(request, headers);

  const body = request.method === "GET" ? undefined : await request.arrayBuffer();
  if (path === `${PREFIX}/auth/login`) return startSession(request, await callApi(request, path, headers, body));
  // Entrega un token en el cuerpo y la web no lo usa
  if (path === `${PREFIX}/auth/verify-magic-link`) return reply(404, { message: "No encontrado" });

  const token = accessToken(request);
  if (token) headers.set("authorization", `Bearer ${token}`);
  return callApi(request, path, headers, body);
}
