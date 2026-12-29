import { vi } from "vitest";
import type { SessionUser, UserRole } from "@/lib/types/auth.types";

/** JWT sin firma válida: el servidor web solo lee la fecha de vencimiento. */
export function jwt(expiresInSeconds: number, id = "t"): string {
  const payload = { exp: Math.floor(Date.now() / 1000) + expiresInSeconds, id };
  return `x.${btoa(JSON.stringify(payload))}.x`;
}

export const person = (role: UserRole = "COBRADOR"): SessionUser => ({
  id: "1",
  email: "persona@prueba.local",
  fullName: "Persona de Prueba",
  role,
  requiresPasswordChange: false,
});

export const reply = (status: number, body: unknown = {}, headers: Record<string, string> = {}) =>
  new Response(status === 204 ? null : JSON.stringify(body), { status, headers });

/** Sustituye fetch; cada llamada queda como "MÉTODO /ruta" . */
export function mockApi(handler: (path: string, init: RequestInit) => Response | Promise<Response>) {
  const spy = vi.spyOn(globalThis, "fetch");
  spy.mockClear(); // si ya estaba sustituido, la cuenta empieza de cero
  return spy.mockImplementation(async (url, init = {}) => {
    const path = String(url).split("/api/v1")[1] ?? "";
    return handler(path, init);
  });
}
