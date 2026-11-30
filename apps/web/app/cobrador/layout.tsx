"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Route, QrCode, UserCircle, LogOut } from "lucide-react";
import { useAuth } from "@/lib/hooks/useAuth";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";

export default function CobradorLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { logout } = useAuth();

  const handleLogout = async () => {
    await logout();
    router.replace("/login");
  };

  return (
    <div className="min-h-screen bg-background pb-20 text-foreground md:pb-8">
      <header className="sticky top-0 z-30 border-b border-border bg-card/80 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 md:px-6">
          <div className="flex items-center gap-6">
            <Link href="/cobrador/ruta">
              <AficoLogo size={32} subtitle="Cobrador" />
            </Link>

            <nav aria-label="Navegación cobrador escritorio" className="hidden items-center gap-1 md:flex">
              <Link
                href="/cobrador/ruta"
                aria-current={pathname.startsWith("/cobrador/ruta") ? "page" : undefined}
                className={`inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                  pathname.startsWith("/cobrador/ruta")
                    ? "bg-primary/10 text-primary"
                    : "text-muted-foreground hover:bg-muted hover:text-foreground"
                }`}
              >
                <Route className="h-4 w-4" />
                <span>Ruta del día</span>
              </Link>
              <Link
                href="/cobrador/scan-qr"
                aria-current={pathname.startsWith("/cobrador/scan-qr") ? "page" : undefined}
                className={`inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                  pathname.startsWith("/cobrador/scan-qr")
                    ? "bg-primary/10 text-primary"
                    : "text-muted-foreground hover:bg-muted hover:text-foreground"
                }`}
              >
                <QrCode className="h-4 w-4" />
                <span>Cobrar QR</span>
              </Link>
              <Link
                href="/cobrador/perfil"
                aria-current={pathname.startsWith("/cobrador/perfil") ? "page" : undefined}
                className={`inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                  pathname.startsWith("/cobrador/perfil")
                    ? "bg-primary/10 text-primary"
                    : "text-muted-foreground hover:bg-muted hover:text-foreground"
                }`}
              >
                <UserCircle className="h-4 w-4" />
                <span>Mi perfil</span>
              </Link>
            </nav>
          </div>

          <div className="flex items-center gap-2">
            <AccessibilityToolbar />
            <button
              type="button"
              onClick={handleLogout}
              className="hidden h-9 items-center gap-1.5 rounded-lg border border-border bg-card px-3 text-xs font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground md:inline-flex"
            >
              <LogOut className="h-4 w-4" />
              <span>Salir</span>
            </button>
          </div>
        </div>
      </header>

      <main id="main-content" className="mx-auto max-w-6xl px-4 py-6 md:px-6">
        {children}
      </main>

      {/* Mobile Bottom Nav */}
      <nav
        aria-label="Navegación cobrador móvil"
        className="fixed right-0 bottom-0 left-0 z-40 border-t border-border bg-card md:hidden"
      >
        <div className="mx-auto grid max-w-md grid-cols-4 text-xs font-medium">
          <Link
            href="/cobrador/ruta"
            aria-current={pathname.startsWith("/cobrador/ruta") ? "page" : undefined}
            className={`flex flex-col items-center gap-1 py-3 ${
              pathname.startsWith("/cobrador/ruta") ? "text-accent" : "text-muted-foreground"
            }`}
          >
            <Route className="h-5 w-5" />
            <span>Ruta</span>
          </Link>
          <Link
            href="/cobrador/scan-qr"
            aria-current={pathname.startsWith("/cobrador/scan-qr") ? "page" : undefined}
            className={`flex flex-col items-center gap-1 py-3 ${
              pathname.startsWith("/cobrador/scan-qr") ? "text-accent" : "text-muted-foreground"
            }`}
          >
            <QrCode className="h-5 w-5" />
            <span>Cobrar QR</span>
          </Link>
          <Link
            href="/cobrador/perfil"
            aria-current={pathname.startsWith("/cobrador/perfil") ? "page" : undefined}
            className={`flex flex-col items-center gap-1 py-3 ${
              pathname.startsWith("/cobrador/perfil") ? "text-accent" : "text-muted-foreground"
            }`}
          >
            <UserCircle className="h-5 w-5" />
            <span>Perfil</span>
          </Link>
          <button
            type="button"
            onClick={handleLogout}
            className="flex flex-col items-center gap-1 py-3 text-muted-foreground hover:text-foreground"
          >
            <LogOut className="h-5 w-5" />
            <span>Salir</span>
          </button>
        </div>
      </nav>
    </div>
  );
}
