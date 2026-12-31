"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  LayoutDashboard,
  CreditCard,
  MapPin,
  Users,
  Wallet,
  UserCog,
  UserCircle,
  LogOut,
  Menu,
  Calculator,
  X,
} from "lucide-react";
import { useState } from "react";
import { useAuth } from "@/lib/hooks/useAuth";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";
import { AuthGate } from "@/components/AuthGate";
import { SimulatedDateNotice } from "@/components/simulation/SimulatedDate";
import { ROLE_LABELS, rolesFor } from "@/lib/roles";

const NAV_ITEMS = [
  { href: "/admin/dashboard", label: "Resumen", icon: LayoutDashboard },
  { href: "/admin/clientes", label: "Clientes", icon: Users },
  { href: "/admin/prestamos", label: "Préstamos", icon: Wallet },
  { href: "/admin/pagos", label: "Pagos", icon: CreditCard },
  { href: "/admin/finanzas", label: "Simulación", icon: Calculator },
  { href: "/admin/usuarios", label: "Usuarios", icon: UserCog },
  { href: "/admin/rastreo", label: "Rastreo GPS", icon: MapPin },
  { href: "/admin/perfil", label: "Mi perfil", icon: UserCircle },
];

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();
  const [mobileOpen, setMobileOpen] = useState(false);

  const visibleItems = NAV_ITEMS.filter((item) => user && rolesFor(item.href)?.includes(user.role));

  const handleLogout = async () => {
    await logout();
    router.replace("/login");
  };

  const sidebarContent = (
    <div className="flex h-full flex-col justify-between border-r border-border bg-[#0B2B48] px-4 py-6 text-white dark:bg-[#0B111E]">
      <div className="space-y-8">
        <Link href="/admin/dashboard" className="block px-2">
          <div className="inline-flex items-center gap-3">
            <AficoLogo size={36} showText={false} />
            <div>
              <p className="text-sm font-semibold tracking-tight text-white">AFICO</p>
              <p className="text-xs text-slate-300">Core Banking</p>
            </div>
          </div>
        </Link>

        <nav aria-label="Navegación principal" className="space-y-1">
          {visibleItems.map((item) => {
            const active = pathname === item.href || pathname.startsWith(`${item.href}/`);
            const Icon = item.icon;
            return (
              <Link
                key={item.href}
                href={item.href}
                aria-current={active ? "page" : undefined}
                onClick={() => setMobileOpen(false)}
                className={`flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                  active
                    ? "bg-white/10 text-white shadow-xs"
                    : "text-slate-300 hover:bg-white/5 hover:text-white"
                }`}
              >
                <Icon className={`h-4 w-4 ${active ? "text-[#E6A65D]" : "text-slate-400"}`} />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>
      </div>

      <div className="space-y-3 border-t border-white/10 pt-4">
        <div className="px-2">
          <p className="truncate text-xs font-medium text-white">
            {user?.fullName}
          </p>
          <p className="truncate text-xs text-slate-300">{user && ROLE_LABELS[user.role]}</p>
        </div>
        <button
          type="button"
          onClick={handleLogout}
          className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium text-slate-300 transition-colors hover:bg-white/5 hover:text-white"
        >
          <LogOut className="h-4 w-4 text-slate-400" />
          <span>Cerrar sesión</span>
        </button>
      </div>
    </div>
  );

  return (
    <AuthGate>
    <div className="flex min-h-screen bg-background text-foreground">
      <aside className="hidden w-64 shrink-0 lg:block">{sidebarContent}</aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="w-64">{sidebarContent}</div>
          <div
            className="flex-1 bg-black/50 backdrop-blur-xs"
            onClick={() => setMobileOpen(false)}
          />
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-border bg-card/80 px-4 backdrop-blur-md md:px-8">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Abrir menú de navegación"
              className="rounded-lg border border-border p-2 text-foreground hover:bg-muted lg:hidden"
            >
              {mobileOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
            </button>
            <span className="text-sm font-medium text-muted-foreground">
              Panel de Administración
            </span>
          </div>

          <AccessibilityToolbar />
        </header>
        <SimulatedDateNotice />

        <main id="main-content" className="mx-auto w-full max-w-[1440px] flex-1 p-5 md:p-8">
          {children}
        </main>
      </div>
    </div>
    </AuthGate>
  );
}
