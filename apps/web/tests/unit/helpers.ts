import { vi } from "vitest";
import type { AuthResponse, UserRole } from "@/lib/types/auth.types";

/** JWT sin firma válida: el navegador solo lee la fecha de vencimiento. */
export function jwt(expiresInSeconds: number, id = "t"): string {
  const payload = { exp: Math.floor(Date.now() / 1000) + expiresInSeconds, id };
  return `x.${btoa(JSON.stringify(payload))}.x`;
}

export function auth(token: string, refreshToken: string, role: UserRole = "COBRADOR"): AuthResponse {
  return {
    success: true,
    message: "",
    token,
    refreshToken,
    user: { id: "1", email: "persona@prueba.local", fullName: "Persona de Prueba", role, requiresPasswordChange: false },
  };
}

export const reply = (status: number, body: unknown = {}, headers: Record<string, string> = {}) =>
  new Response(status === 204 ? null : JSON.stringify(body), { status, headers });

/** Sustituye fetch; cada llamada queda como "MÉTODO /ruta" con su token. */
export function mockApi(handler: (path: string, init: RequestInit) => Response | Promise<Response>) {
  return vi.spyOn(globalThis, "fetch").mockImplementation(async (url, init = {}) => {
    const path = String(url).split("/api/v1")[1];
    return handler(path, init);
  });
}

export const bearer = (init: RequestInit) => (init.headers as Record<string, string>).Authorization;
