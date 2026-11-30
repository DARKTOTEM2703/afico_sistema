"use client"

import { useState, useEffect } from "react"
import { AficoSidebar } from "@/components/afico/sidebar"
import { AficoTopBar } from "@/components/afico/top-bar"
import { RoleGuard } from "@/components/RoleGuard"
import { DashboardView } from "@/components/afico/views/dashboard-view"
import { ClientesView } from "@/components/afico/views/clientes-view"
import { PrestamosView } from "@/components/afico/views/prestamos-view"
import { MapaGPSView } from "@/components/afico/views/mapa-gps-view"
import { MapaAuditoriaView } from "@/components/afico/views/mapa-auditoria-view"
import { ReportesView } from "@/components/afico/views/reportes-view"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"

export type NavItem = "dashboard" | "clientes" | "prestamos" | "mapa" | "auditoria" | "reportes"

const ROLE_NAV: Record<NavItem, ("ADMIN" | "SECRETARIA")[]> = {
  dashboard: ["ADMIN", "SECRETARIA"],
  clientes: ["ADMIN", "SECRETARIA"],
  prestamos: ["ADMIN", "SECRETARIA"],
  mapa: ["ADMIN"],
  auditoria: ["ADMIN"],
  reportes: ["ADMIN"],
}

export default function AficoAdmin() {
  const { role } = useAdminRole()
  const [activeNav, setActiveNav] = useState<NavItem>("dashboard")

  // Si el rol no tiene acceso a la vista actual, redirigir al primero permitido
  useEffect(() => {
    const allowed = (Object.entries(ROLE_NAV) as [NavItem, ("ADMIN" | "SECRETARIA")[]][]).find(
      ([, roles]) => roles.includes(role as "ADMIN" | "SECRETARIA")
    )
    const firstAllowed: NavItem = allowed?.[0] ?? "dashboard"
    if (!ROLE_NAV[activeNav]?.includes(role as "ADMIN" | "SECRETARIA")) {
      setActiveNav(firstAllowed)
    }
  }, [role, activeNav])

  return (
    <div className="flex h-screen bg-background">
      <AficoSidebar activeNav={activeNav} setActiveNav={setActiveNav} />
      <div className="flex-1 flex flex-col overflow-hidden">
        <AficoTopBar activeNav={activeNav} />
        <main className="flex-1 overflow-auto bg-muted/30">
          {activeNav === "dashboard" && <DashboardView />}
          {activeNav === "clientes" && <ClientesView />}
          {activeNav === "prestamos" && <PrestamosView />}
          {activeNav === "mapa" && (
            <RoleGuard roles={["ADMIN"]}>
              <MapaGPSView />
            </RoleGuard>
          )}
          {activeNav === "auditoria" && (
            <RoleGuard roles={["ADMIN"]}>
              <MapaAuditoriaView />
            </RoleGuard>
          )}
          {activeNav === "reportes" && (
            <RoleGuard roles={["ADMIN"]}>
              <ReportesView />
            </RoleGuard>
          )}
        </main>
      </div>
    </div>
  )
}
