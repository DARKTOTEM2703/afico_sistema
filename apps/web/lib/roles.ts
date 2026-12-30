import type { UserRole } from "@/lib/types/auth.types";

export const OFFICE_ROLES: readonly UserRole[] = ["ADMIN", "GERENTE", "OPERADOR"];
export const STAFF_ROLES: readonly UserRole[] = [...OFFICE_ROLES, "COBRADOR"];

export const ROLE_LABELS: Record<UserRole, string> = {
  ADMIN: "Administrador",
  GERENTE: "Gerente",
  OPERADOR: "Operador",
  COBRADOR: "Cobrador",
  CLIENT: "Cliente",
};

/** Reglas de navegación, de la más específica a la más general. La API vuelve a validar cada permiso. */
const ROUTE_ROLES: [prefix: string, roles: readonly UserRole[]][] = [
  ["/admin/usuarios", ["ADMIN"]],
  ["/admin/finanzas", ["ADMIN", "GERENTE"]],
  ["/admin", OFFICE_ROLES],
  ["/cobrador", STAFF_ROLES],
  ["/cambiar-contrasena", STAFF_ROLES],
];

const under = (path: string, prefix: string) => path === prefix || path.startsWith(`${prefix}/`);

export function rolesFor(path: string): readonly UserRole[] | null {
  return ROUTE_ROLES.find(([prefix]) => under(path, prefix))?.[1] ?? null;
}

export function homeFor(role: UserRole | null | undefined): string {
  if (role === "COBRADOR") return "/cobrador/ruta";
  return role && OFFICE_ROLES.includes(role) ? "/admin/dashboard" : "/login";
}

/** Destino tras iniciar sesión: solo rutas internas que ese rol puede abrir. */
export function destinationAfterLogin(redirect: string | null, role: UserRole): string {
  const home = homeFor(role);
  if (!redirect) return home;
  try {
    const base = "http://interno.invalid";
    const url = new URL(redirect, base);
    const allowed = url.origin === base && rolesFor(url.pathname)?.includes(role);
    return allowed ? url.pathname + url.search : home;
  } catch {
    return home;
  }
}
