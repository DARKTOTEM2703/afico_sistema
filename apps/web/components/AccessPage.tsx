import type { ReactNode } from "react";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";

/** Marco de las pantallas sin menú: activar cuenta, cambiar contraseña y resultado de pago. */
export function AccessPage({ title, subtitle, children }: { title: string; subtitle?: string; children?: ReactNode }) {
  return (
    <div className="relative flex min-h-dvh items-center justify-center bg-background px-4 py-16 text-foreground">
      <div className="absolute top-4 right-4">
        <AccessibilityToolbar />
      </div>
      <main id="main-content" className="w-full max-w-md space-y-6 rounded-2xl border border-border bg-card p-8 shadow-sm">
        <AficoLogo />
        <div className="space-y-2">
          <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
          {subtitle && <p className="text-sm text-muted-foreground">{subtitle}</p>}
        </div>
        {children}
      </main>
    </div>
  );
}
