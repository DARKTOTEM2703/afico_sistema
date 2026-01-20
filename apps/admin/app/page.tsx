"use client"

import { useState } from "react"
import { AficoSidebar } from "@/components/afico/sidebar"
import { AficoTopBar } from "@/components/afico/top-bar"
import { DashboardView } from "@/components/afico/views/dashboard-view"
import { ClientesView } from "@/components/afico/views/clientes-view"
import { PrestamosView } from "@/components/afico/views/prestamos-view"
import { MapaGPSView } from "@/components/afico/views/mapa-gps-view"
import { MapaAuditoriaView } from "@/components/afico/views/mapa-auditoria-view"
import { ReportesView } from "@/components/afico/views/reportes-view"

export type NavItem = "dashboard" | "clientes" | "prestamos" | "mapa" | "auditoria" | "reportes"

export default function AficoAdmin() {
  const [activeNav, setActiveNav] = useState<NavItem>("dashboard")

  return (
    <div className="flex h-screen bg-background">
      <AficoSidebar activeNav={activeNav} setActiveNav={setActiveNav} />
      <div className="flex-1 flex flex-col overflow-hidden">
        <AficoTopBar activeNav={activeNav} />
        <main className="flex-1 overflow-auto bg-muted/30">
          {activeNav === "dashboard" && <DashboardView />}
          {activeNav === "clientes" && <ClientesView />}
          {activeNav === "prestamos" && <PrestamosView />}
          {activeNav === "mapa" && <MapaGPSView />}
          {activeNav === "auditoria" && <MapaAuditoriaView />}
          {activeNav === "reportes" && <ReportesView />}
        </main>
      </div>
    </div>
  )
}
