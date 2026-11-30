"use client"

import { Bell, Search, Settings, HelpCircle } from "lucide-react"
import { useState, useContext } from "react"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import { AuthContext } from "@/lib/contexts/AuthContext"
import type { NavItem } from "@/app/page"

interface TopBarProps {
  activeNav: NavItem
}

const titles: Record<NavItem, { title: string; subtitle: string }> = {
  dashboard: { title: "Dashboard", subtitle: "Resumen general del sistema" },
  clientes: { title: "Clientes", subtitle: "Gestión de clientes registrados" },
  prestamos: { title: "Préstamos", subtitle: "Administración de créditos" },
  mapa: { title: "Mapa GPS", subtitle: "Ubicación de cobradores en tiempo real" },
  auditoria: { title: "Auditoría", subtitle: "Historial y trazabilidad" },
  reportes: { title: "Reportes", subtitle: "Análisis y estadísticas" },
}

export function AficoTopBar({ activeNav }: TopBarProps) {
  const [showNotifications, setShowNotifications] = useState(false)
  const { role } = useAdminRole()
  const authContext = useContext(AuthContext)
  const user = authContext?.state?.user ?? null
  const { title, subtitle } = titles[activeNav] ?? { title: "Dashboard", subtitle: "" }

  const displayName = user?.fullName ?? (role === "SECRETARIA" ? "Secretaria" : "Super Admin")
  const initials = displayName
    .split(" ")
    .map((n) => n[0])
    .join("")
    .slice(0, 2)
    .toUpperCase()

  const notifications = [
    { id: 1, message: "Nuevo crédito aprobado - $15,000", time: "Hace 5 min", type: "success" },
    { id: 2, message: "Pago vencido - Cliente #1234", time: "Hace 15 min", type: "error" },
    { id: 3, message: "Meta del día alcanzada al 85%", time: "Hace 1 hora", type: "info" },
  ]

  return (
    <header className="bg-white border-b border-border h-16 px-6 flex items-center justify-between shadow-sm">
      <div className="flex items-center gap-4">
        <div>
          <h2 className="text-lg font-semibold text-[#0B2B48]">{title}</h2>
          <p className="text-xs text-muted-foreground">{subtitle}</p>
        </div>
      </div>

      <div className="flex items-center gap-4">
        {/* Search */}
        <div className="relative hidden md:block">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <input
            type="text"
            placeholder="Buscar cliente, préstamo..."
            className="w-64 pl-10 pr-4 py-2 text-sm bg-muted/50 border border-border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#E6A65D]/50 focus:border-[#E6A65D]"
          />
        </div>

        {/* Help */}
        <button className="p-2 hover:bg-muted rounded-lg transition-colors">
          <HelpCircle className="w-5 h-5 text-muted-foreground" />
        </button>

        {/* Settings - solo Admin */}
        {role === "ADMIN" && (
          <button className="p-2 hover:bg-muted rounded-lg transition-colors">
            <Settings className="w-5 h-5 text-muted-foreground" />
          </button>
        )}

        {/* Notifications */}
        <div className="relative">
          <button
            onClick={() => setShowNotifications(!showNotifications)}
            className="relative p-2 hover:bg-muted rounded-lg transition-colors"
          >
            <Bell className="w-5 h-5 text-muted-foreground" />
            <span className="absolute top-1 right-1 w-2.5 h-2.5 bg-[#EF4444] rounded-full border-2 border-white" />
          </button>

          {showNotifications && (
            <div className="absolute right-0 mt-2 w-80 bg-white border border-border rounded-xl shadow-xl z-50 overflow-hidden">
              <div className="p-4 border-b border-border bg-muted/30">
                <div className="flex items-center justify-between">
                  <h3 className="font-semibold text-[#0B2B48]">Notificaciones</h3>
                  <span className="text-xs text-[#E6A65D] font-medium cursor-pointer hover:underline">
                    Marcar todas como leídas
                  </span>
                </div>
              </div>
              <div className="max-h-64 overflow-y-auto">
                {notifications.map((notif) => (
                  <div key={notif.id} className="p-4 border-b border-border last:border-0 hover:bg-muted/30 cursor-pointer">
                    <div className="flex items-start gap-3">
                      <div
                        className={`w-2 h-2 mt-2 rounded-full ${notif.type === "success" ? "bg-[#22C55E]" : notif.type === "error" ? "bg-[#EF4444]" : "bg-[#3B82F6]"
                          }`}
                      />
                      <div className="flex-1 min-w-0">
                        <p className="text-sm text-foreground">{notif.message}</p>
                        <p className="text-xs text-muted-foreground mt-1">{notif.time}</p>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
              <div className="p-3 border-t border-border bg-muted/30">
                <button className="w-full text-center text-sm text-[#E6A65D] font-medium hover:underline">
                  Ver todas las notificaciones
                </button>
              </div>
            </div>
          )}
        </div>

        {/* User Profile */}
        <div className="flex items-center gap-3 pl-4 border-l border-border">
          <div className="w-9 h-9 bg-[#0B2B48] rounded-full flex items-center justify-center">
            <span className="text-[#E6A65D] font-semibold text-sm">{initials}</span>
          </div>
          <div className="hidden lg:block">
            <p className="text-sm font-medium text-foreground">{displayName}</p>
            <p className="text-xs text-muted-foreground">
              {role === "SECRETARIA" ? "Secretaria" : "Super Admin"}
            </p>
          </div>
        </div>
      </div>
    </header>
  )
}
