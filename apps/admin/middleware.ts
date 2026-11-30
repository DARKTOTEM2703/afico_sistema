import { NextResponse } from "next/server"
import type { NextRequest } from "next/server"

// Rutas públicas que no requieren autenticación
const publicRoutes = ["/login", "/forgot-password", "/reset-password"]

// Rutas de API que no requieren autenticación
const publicApiRoutes = ["/api/auth"]

// Roles permitidos para acceder al panel de administración
const ALLOWED_ROLES = ["ADMIN", "GERENTE", "OPERADOR"]

// Rutas protegidas por rol específico
const roleProtectedRoutes: Record<string, string[]> = {
  "/usuarios": ["ADMIN"],
  "/configuracion": ["ADMIN"],
  "/reportes/financieros": ["ADMIN", "GERENTE"],
}

interface JwtPayload {
  sub: string
  roles: string
  exp: number
  iat: number
}

function decodeJwt(token: string): JwtPayload | null {
  try {
    const parts = token.split(".")
    if (parts.length !== 3) return null
    
    // Decodificar payload (parte 2)
    const payload = JSON.parse(atob(parts[1]))
    return payload
  } catch {
    return null
  }
}

function isTokenExpired(payload: JwtPayload): boolean {
  return payload.exp * 1000 < Date.now()
}

function hasRequiredRole(userRole: string, requiredRoles: string[]): boolean {
  return requiredRoles.some(role => role.toUpperCase() === userRole.toUpperCase())
}

export function middleware(request: NextRequest) {
  const { pathname } = request.nextUrl

  // Permitir archivos estáticos y rutas de API internas de Next.js
  if (
    pathname.startsWith("/_next") ||
    pathname.startsWith("/favicon") ||
    pathname.startsWith("/manifest") ||
    pathname.startsWith("/service-worker") ||
    pathname.includes(".")
  ) {
    return NextResponse.next()
  }

  // Verificar si es ruta pública
  const isPublicRoute = publicRoutes.some(route => pathname.startsWith(route))
  const isPublicApiRoute = publicApiRoutes.some(route => pathname.startsWith(route))

  if (isPublicRoute || isPublicApiRoute) {
    return NextResponse.next()
  }

  // Verificar token en cookies o header
  const token = request.cookies.get("token")?.value ||
    request.headers.get("authorization")?.replace("Bearer ", "")

  // Si no hay token, redirigir a login
  if (!token) {
    const loginUrl = new URL("/login", request.url)
    loginUrl.searchParams.set("redirect", pathname)
    return NextResponse.redirect(loginUrl)
  }

  // Decodificar y validar JWT
  const payload = decodeJwt(token)
  
  if (!payload) {
    // Token inválido
    const loginUrl = new URL("/login", request.url)
    loginUrl.searchParams.set("error", "invalid_token")
    const response = NextResponse.redirect(loginUrl)
    response.cookies.delete("token")
    return response
  }

  // Verificar expiración
  if (isTokenExpired(payload)) {
    const loginUrl = new URL("/login", request.url)
    loginUrl.searchParams.set("expired", "true")
    loginUrl.searchParams.set("redirect", pathname)
    const response = NextResponse.redirect(loginUrl)
    response.cookies.delete("token")
    return response
  }

  // Verificar rol base para acceso al panel admin
  const userRole = payload.roles?.toUpperCase() || ""
  if (!hasRequiredRole(userRole, ALLOWED_ROLES)) {
    const loginUrl = new URL("/login", request.url)
    loginUrl.searchParams.set("error", "unauthorized")
    const response = NextResponse.redirect(loginUrl)
    response.cookies.delete("token")
    return response
  }

  // Verificar rutas protegidas por rol específico
  for (const [route, roles] of Object.entries(roleProtectedRoutes)) {
    if (pathname.startsWith(route) && !hasRequiredRole(userRole, roles)) {
      // Redirigir a dashboard si no tiene permisos para esta ruta
      return NextResponse.redirect(new URL("/dashboard?error=forbidden", request.url))
    }
  }

  // Agregar headers de seguridad
  const response = NextResponse.next()
  response.headers.set("X-Content-Type-Options", "nosniff")
  response.headers.set("X-Frame-Options", "DENY")
  response.headers.set("X-XSS-Protection", "1; mode=block")
  response.headers.set("Referrer-Policy", "strict-origin-when-cross-origin")
  
  return response
}

export const config = {
  matcher: [
    /*
     * Match all request paths except:
     * - _next/static (static files)
     * - _next/image (image optimization files)
     * - favicon.ico (favicon file)
     * - public folder
     */
    "/((?!_next/static|_next/image|favicon.ico|public).*)",
  ],
}
