import { NextResponse, type NextRequest } from "next/server";
import { homeFor, rolesFor } from "@/lib/roles";
import { sessionRole } from "@/lib/server/session-cookies";

const DEV = process.env.NODE_ENV === "development";

/**
 * Política de contenido con nonce por petición: aunque alguien lograra inyectar HTML, el navegador no ejecutaría
 * sus scripts ni enviaría datos a otro servidor.
 */
function contentSecurityPolicy(nonce: string): string {
  return [
    "default-src 'self'",
    `script-src 'self' 'nonce-${nonce}' 'strict-dynamic'${DEV ? " 'unsafe-eval'" : ""}`,
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob:",
    "media-src 'self' blob:",
    `connect-src 'self'${DEV ? " ws:" : ""}`,
    "object-src 'none'",
    "base-uri 'none'",
    "form-action 'self'",
    "frame-ancestors 'none'",
  ].join("; ");
}

/** Solo decide la navegación según el rol guardado en la cookie; los datos los protege la API con el token. */
function redirectFor(request: NextRequest): URL | null {
  const { pathname, search } = request.nextUrl;
  const allowed = rolesFor(pathname);
  if (!allowed) return null;
  const role = sessionRole(request);
  if (role && allowed.includes(role)) return null;
  const target = new URL(homeFor(role), request.url);
  if (target.pathname === "/login") target.searchParams.set("redirect", pathname + search);
  return target;
}

export function middleware(request: NextRequest) {
  const redirect = redirectFor(request);
  if (redirect) return NextResponse.redirect(redirect);

  const csp = contentSecurityPolicy(btoa(crypto.randomUUID()));
  const headers = new Headers(request.headers);
  headers.set("Content-Security-Policy", csp); // Next lee de aquí el nonce para sus propios scripts
  const response = NextResponse.next({ request: { headers } });
  response.headers.set("Content-Security-Policy", csp);
  return response;
}

export const config = {
  matcher: ["/((?!api/|_next/static|_next/image|.*\\.(?:svg|png|jpg|jpeg|gif|webp|ico|txt|webmanifest)$).*)"],
};
