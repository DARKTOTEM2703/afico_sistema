"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Route, QrCode, LogOut } from "lucide-react";
import { useAuth } from "@/lib/hooks/useAuth";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";

export default function CobradorLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { logout } = useAuth();

  const handleLogout = async () => {
    await logout();
    router.replace("/login");
  };

  return (
    <div className="min-h-screen bg-background pb-20 text-foreground">
      <div className="mx-auto max-w-md">
        <div className="flex items-center justify-between border-b border-border bg-card px-4 py-3">
          <div className="flex items-center gap-2">
            <div className="flex h-7 w-7 items-center justify-center rounded-md bg-primary text-xs font-bold text-primary-foreground">
              A
            </div>
            <span className="text-sm font-semibold text-foreground">AFICO Cobrador</span>
          </div>
          <AccessibilityToolbar />
        </div>
        <main id="main-content">{children}</main>
      </div>

      <nav
        aria-label="Navegación cobrador"
        className="fixed right-0 bottom-0 left-0 z-40 border-t border-border bg-card"
      >
        <div className="mx-auto grid max-w-md grid-cols-3 text-xs font-medium">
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
