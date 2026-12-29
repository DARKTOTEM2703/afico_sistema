/**
 * Cookies de la sesión. Los tokens son httpOnly: ningún script de la página, propio o inyectado, puede leerlos.
 * Con HTTPS llevan prefijo __Host-/__Secure-, para que otro subdominio no pueda sobrescribirlas.
 */
import type { NextRequest, NextResponse } from "next/server";
import type { UserRole } from "@/lib/types/auth.types";

const AUTH_PATH = "/api/v1/auth";
const REFRESH_SECONDS = 7 * 86_400;
const EXPIRY_MARGIN_SECONDS = 30;

function cookies(request: NextRequest) {
  // `next start` y desarrollo corren sobre http://localhost, donde algunos navegadores rechazan cookies Secure
  const secure = !!process.env.VERCEL || request.nextUrl.protocol === "https:";
  const base = { httpOnly: true, secure };
  return {
    access: { ...base, name: `${secure ? "__Host-" : ""}afico_access`, path: "/", sameSite: "strict" as const },
    refresh: { ...base, name: `${secure ? "__Secure-" : ""}afico_refresh`, path: AUTH_PATH, sameSite: "strict" as const },
    // Lax: al llegar desde un enlace externo también debe saberse a qué zona puede entrar
    role: { ...base, name: `${secure ? "__Host-" : ""}afico_role`, path: "/", sameSite: "lax" as const },
  };
}

const read = (request: NextRequest, name: string) => request.cookies.get(name)?.value || undefined;

export const accessToken = (request: NextRequest) => read(request, cookies(request).access.name);
export const refreshToken = (request: NextRequest) => read(request, cookies(request).refresh.name);
export const sessionRole = (request: NextRequest) => read(request, cookies(request).role.name) as UserRole | undefined;

/** Segundos que le quedan al token, para que la cookie desaparezca con él. */
function secondsLeft(jwt: string): number {
  const { exp } = JSON.parse(Buffer.from(jwt.split(".")[1] ?? "", "base64url").toString());
  return Math.max(0, Math.floor(exp - Date.now() / 1000) - EXPIRY_MARGIN_SECONDS);
}

export function openSession(request: NextRequest, response: NextResponse, token: string, refresh: string, role: UserRole) {
  const { access, refresh: refreshCookie, role: roleCookie } = cookies(request);
  response.cookies.set({ ...access, value: token, maxAge: secondsLeft(token) });
  response.cookies.set({ ...refreshCookie, value: refresh, maxAge: REFRESH_SECONDS });
  response.cookies.set({ ...roleCookie, value: role, maxAge: REFRESH_SECONDS });
}

export function closeSession(request: NextRequest, response: NextResponse) {
  Object.values(cookies(request)).forEach((cookie) => response.cookies.set({ ...cookie, value: "", maxAge: 0 }));
}
