"use client";

import { LayoutDashboard, LogOut, Route, UserCircle, type LucideIcon } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";
import { AuthGate } from "@/components/AuthGate";
import { LocationReporter } from "@/components/LocationReporter";
import { SimulatedDateNotice } from "@/components/simulation/SimulatedDate";
import { useAuth } from "@/lib/hooks/useAuth";
import { OFFICE_ROLES } from "@/lib/roles";

interface NavItem {
  href: string;
  label: string;
  icon: LucideIcon;
  /** Otra sección que también marca este enlace como actual. */
  also?: string;
}

const NAV: NavItem[] = [
  { href: "/cobrador/ruta", label: "Ruta del día", icon: Route, also: "/cobrador/cobrar" },
  { href: "/cobrador/perfil", label: "Mi perfil", icon: UserCircle },
];
const OFFICE_NAV: NavItem = { href: "/admin/dashboard", label: "Oficina", icon: LayoutDashboard };

export default function CobradorLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();
  const items = user && OFFICE_ROLES.includes(user.role) ? [...NAV, OFFICE_NAV] : NAV;

  const links = (active: string, idle: string, base: string) =>
    items.map(({ href, label, icon: Icon, also }) => {
      const current = pathname.startsWith(href) || (!!also && pathname.startsWith(also));
      return (
        <Link key={href} href={href} aria-current={current ? "page" : undefined} className={`${base} ${current ? active : idle}`}>
          <Icon className="h-5 w-5 md:h-4 md:w-4" aria-hidden="true" />
          {label}
        </Link>
      );
    });

  const handleLogout = async () => {
    await logout();
    router.replace("/login");
  };
  const logoutContent = (
    <>
      <LogOut className="h-5 w-5 md:h-4 md:w-4" aria-hidden="true" />
      Salir
    </>
  );

  return (
    <AuthGate>
      <LocationReporter />
      <div className="min-h-dvh bg-background pb-24 text-foreground md:pb-8">
        <header className="sticky top-0 z-30 border-b border-border bg-card/80 backdrop-blur-md">
          <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 md:px-6">
            <div className="flex items-center gap-6">
              <Link href="/cobrador/ruta">
                <AficoLogo size={32} subtitle="Cobranza" />
              </Link>
              <nav aria-label="Principal" className="hidden items-center gap-1 md:flex">
                {links(
                  "bg-primary/10 text-foreground",
                  "text-muted-foreground hover:bg-muted hover:text-foreground",
                  "inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium"
                )}
              </nav>
            </div>
            <div className="flex items-center gap-2">
              <AccessibilityToolbar />
              <button type="button" onClick={handleLogout} className="hidden min-h-10 items-center gap-1.5 rounded-lg border border-border bg-card px-3 text-sm font-medium text-muted-foreground hover:text-foreground md:inline-flex">
                {logoutContent}
              </button>
            </div>
          </div>
        </header>
        <SimulatedDateNotice />

        <main id="main-content" className="mx-auto max-w-6xl px-4 py-6 md:px-6">
          {children}
        </main>

        <nav aria-label="Principal" className="fixed inset-x-0 bottom-0 z-40 border-t border-border bg-card pb-[env(safe-area-inset-bottom)] md:hidden">
          <div className="mx-auto flex max-w-md text-xs font-medium *:flex-1">
            {links("text-foreground", "text-muted-foreground", "flex min-h-14 flex-col items-center justify-center gap-1")}
            <button type="button" onClick={handleLogout} className="flex min-h-14 flex-col items-center justify-center gap-1 text-muted-foreground">
              {logoutContent}
            </button>
          </div>
        </nav>
      </div>
    </AuthGate>
  );
}
