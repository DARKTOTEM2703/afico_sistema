import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";

const PUBLIC_PREFIXES = ["/login", "/portal", "/api/auth"];
const ADMIN_ROLES = ["ADMIN", "GERENTE", "OPERADOR"];
const COLLECTOR_ROLES = ["COBRADOR", "ADMIN", "GERENTE", "OPERADOR"];

interface JwtPayload {
  sub: string;
  roles: string;
  exp: number;
}

function decodeJwt(token: string): JwtPayload | null {
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    return JSON.parse(atob(parts[1]));
  } catch {
    return null;
  }
}

export function middleware(request: NextRequest) {
  const { pathname } = request.nextUrl;

  if (
    pathname.startsWith("/_next") ||
    pathname.startsWith("/favicon") ||
    pathname.includes(".") ||
    PUBLIC_PREFIXES.some((p) => pathname === p || pathname.startsWith(`${p}/`))
  ) {
    return NextResponse.next();
  }

  const token = request.cookies.get("accessToken")?.value;
  if (!token) {
    const loginUrl = new URL("/login", request.url);
    if (pathname !== "/") loginUrl.searchParams.set("redirect", pathname);
    return NextResponse.redirect(loginUrl);
  }

  const payload = decodeJwt(token);
  if (!payload || (payload.exp && payload.exp < Math.floor(Date.now() / 1000))) {
    const loginUrl = new URL("/login", request.url);
    const res = NextResponse.redirect(loginUrl);
    res.cookies.delete("accessToken");
    return res;
  }

  const roles = (payload.roles || "").split(",").map((r) => r.trim().toUpperCase());

  if (pathname.startsWith("/admin") && !roles.some((r) => ADMIN_ROLES.includes(r))) {
    return NextResponse.redirect(
      new URL(roles.includes("COBRADOR") ? "/cobrador/ruta" : "/login", request.url)
    );
  }

  if (pathname.startsWith("/cobrador") && !roles.some((r) => COLLECTOR_ROLES.includes(r))) {
    return NextResponse.redirect(new URL("/login", request.url));
  }

  return NextResponse.next();
}

export const config = {
  matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|gif|webp)$).*)"],
};
