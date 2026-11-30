"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Route, QrCode, LogOut } from "lucide-react";
import { useAuth } from "@/lib/hooks/useAuth";

export default function CobradorLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { logout } = useAuth();

  const handleLogout = async () => {
    await logout();
    router.replace("/login");
  };

  return (
    <div className="min-h-screen bg-[#F8FAFC] pb-20">
      <div className="mx-auto max-w-md">{children}</div>

      <nav className="fixed right-0 bottom-0 left-0 z-40 border-t border-slate-200 bg-white">
        <div className="mx-auto grid max-w-md grid-cols-3 text-xs font-medium">
          <Link
            href="/cobrador/ruta"
            className={`flex flex-col items-center gap-1 py-3 ${
              pathname.startsWith("/cobrador/ruta") ? "text-[#0B2B48]" : "text-slate-400"
            }`}
          >
            <Route className="h-5 w-5" />
            <span>Ruta</span>
          </Link>
          <Link
            href="/cobrador/scan-qr"
            className={`flex flex-col items-center gap-1 py-3 ${
              pathname.startsWith("/cobrador/scan-qr") ? "text-[#0B2B48]" : "text-slate-400"
            }`}
          >
            <QrCode className="h-5 w-5" />
            <span>Cobrar QR</span>
          </Link>
          <button
            type="button"
            onClick={handleLogout}
            className="flex flex-col items-center gap-1 py-3 text-slate-400 hover:text-slate-600"
          >
            <LogOut className="h-5 w-5" />
            <span>Salir</span>
          </button>
        </div>
      </nav>
    </div>
  );
}
