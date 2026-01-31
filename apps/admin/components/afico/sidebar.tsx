"use client"

import { LayoutGrid, Users, Wallet, MapPin, FileBarChart, LogOut, Eye } from "lucide-react"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import { AuthContext } from "@/lib/contexts/AuthContext"
import type { UserRole } from "@/lib/types/auth.types"
import type { NavItem } from "@/app/page"
import { useContext } from "react"

interface SidebarProps {
  activeNav: NavItem
  setActiveNav: (nav: NavItem) => void
}

const navItems: Array<{
  icon: typeof LayoutGrid
  label: string
  value: NavItem
  roles: UserRole[]
}> = [
    { icon: LayoutGrid, label: "Dashboard", value: "dashboard", roles: ["ADMIN", "SECRETARIA"] },
    { icon: Users, label: "Clientes", value: "clientes", roles: ["ADMIN", "SECRETARIA"] },
    { icon: Wallet, label: "Préstamos", value: "prestamos", roles: ["ADMIN", "SECRETARIA"] },
    { icon: MapPin, label: "Mapa GPS", value: "mapa", roles: ["ADMIN"] },
    { icon: Eye, label: "Auditoría", value: "auditoria", roles: ["ADMIN"] },
    { icon: FileBarChart, label: "Reportes", value: "reportes", roles: ["ADMIN"] },
  ]

export function AficoSidebar({ activeNav, setActiveNav }: SidebarProps) {
  const { role, isDemo, setDemoRole } = useAdminRole()
  const { state, logout } = useContext(AuthContext)
  const user = state.user

  const filteredNavItems = navItems.filter((item) => item.roles.includes(role))

  const displayName = user?.fullName ?? (role === "SECRETARIA" ? "Secretaria" : "Super Admin")
  const displayEmail = user?.email ?? (isDemo ? `Modo demo (${role})` : "admin@example.com")
  const initials = displayName
    .split(" ")
    .map((n) => n[0])
    .join("")
    .slice(0, 2)
    .toUpperCase()

  return (
    <aside className="w-64 bg-[#0B2B48] text-white flex flex-col">
      {/* Logo */}
      <div className="p-6 border-b border-white/10">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 bg-[#E6A65D] rounded-lg flex items-center justify-center">
            <span className="text-[#0B2B48] font-bold text-xl">A</span>
          </div>
          <div>
            <h1 className="text-xl font-bold text-[#E6A65D]">Afico</h1>
            <p className="text-xs text-white/50">Sistema de Créditos</p>
          </div>
        </div>
      </div>

      {/* Navigation */}
      <nav className="flex-1 p-4 space-y-1">
        {filteredNavItems.map((item) => (
          <button
            key={item.value}
            onClick={() => setActiveNav(item.value)}
            className={`w-full flex items-center gap-3 px-4 py-3 rounded-lg transition-all duration-200 ${activeNav === item.value
                ? "bg-[#E6A65D] text-[#0B2B48] font-semibold shadow-lg"
                : "text-white/80 hover:bg-white/10 hover:text-white"
              }`}
          >
            <item.icon className="w-5 h-5" />
            <span className="text-sm">{item.label}</span>
          </button>
        ))}
      </nav>

      {/* Demo role switcher - solo cuando no hay auth */}
      {isDemo && (
        <div className="px-4 py-2 border-t border-white/10">
          <p className="text-xs text-white/50 mb-2">Modo demo</p>
          <div className="flex gap-1">
            <button
              onClick={() => setDemoRole("ADMIN")}
              className={`flex-1 px-2 py-1.5 rounded text-xs font-medium transition-colors ${role === "ADMIN" ? "bg-[#E6A65D] text-[#0B2B48]" : "bg-white/10 text-white/80 hover:bg-white/20"
                }`}
            >
              Admin
            </button>
            <button
              onClick={() => setDemoRole("SECRETARIA")}
              className={`flex-1 px-2 py-1.5 rounded text-xs font-medium transition-colors ${role === "SECRETARIA" ? "bg-[#E6A65D] text-[#0B2B48]" : "bg-white/10 text-white/80 hover:bg-white/20"
                }`}
            >
              Secretaria
            </button>
          </div>
        </div>
      )}

      {/* User Section */}
      <div className="p-4 border-t border-white/10">
        <div className="flex items-center gap-3 px-4 py-3">
          <div className="w-9 h-9 bg-[#E6A65D]/20 rounded-full flex items-center justify-center">
            <span className="text-[#E6A65D] font-semibold text-sm">{initials}</span>
          </div>
          <div className="flex-1 min-w-0">
            <p className="text-sm font-medium text-white truncate">{displayName}</p>
            <p className="text-xs text-white/50 truncate">{displayEmail}</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => logout()}
          className="w-full flex items-center gap-3 px-4 py-2 mt-2 rounded-lg text-white/60 hover:bg-white/5 hover:text-white/80 transition-colors"
        >
          <LogOut className="w-4 h-4" />
          <span className="text-sm">Cerrar Sesión</span>
        </button>
      </div>

      {/* Version */}
      <div className="px-6 py-3 border-t border-white/10">
        <p className="text-xs text-white/30">v2.2.0 - {role === "SECRETARIA" ? "Secretaria" : "Enterprise"}</p>
      </div>
    </aside>
  )
}
