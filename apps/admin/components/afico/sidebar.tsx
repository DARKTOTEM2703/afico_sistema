"use client"

import { LayoutGrid, Users, Wallet, MapPin, FileBarChart, LogOut, Eye } from "lucide-react"
import { useRouter } from "next/navigation"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import { useAuth } from "@/lib/hooks/useAuth"
import type { UserRole } from "@/lib/types/auth.types"
import type { NavItem } from "@/app/page"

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
  const router = useRouter()
  const { role, isDemo, setDemoRole } = useAdminRole()
  const { state, logout } = useAuth()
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

  const handleLogout = async () => {
    try {
      await logout()
      router.push("/login")
      router.refresh()
    } catch (error) {
      console.error("Logout failed:", error)
      // Redirigir de todas formas en caso de error
      router.push("/login")
    }
  }

  return (
    <aside className="w-full sm:w-64 bg-[#0B2B48] text-white flex flex-col h-auto sm:h-screen">
      {/* Logo */}
      <div className="p-4 sm:p-6 border-b border-white/10">
        <div className="flex items-center gap-3">
          <div className="w-8 sm:w-10 h-8 sm:h-10 bg-[#E6A65D] rounded-lg flex items-center justify-center flex-shrink-0">
            <span className="text-[#0B2B48] font-bold text-lg sm:text-xl">A</span>
          </div>
          <div className="min-w-0 flex-1">
            <h1 className="text-lg sm:text-xl font-bold text-[#E6A65D]">Afico</h1>
            <p className="text-xs text-white/50">Sistema de Créditos</p>
          </div>
        </div>
      </div>

      {/* Navigation - Horizontal on mobile, vertical on desktop */}
      <nav className="flex-1 p-3 sm:p-4 space-y-1 overflow-x-auto sm:overflow-x-visible">
        <div className="flex sm:flex-col gap-1 sm:space-y-1 min-w-min sm:min-w-0">
          {filteredNavItems.map((item) => (
            <button
              key={item.value}
              onClick={() => setActiveNav(item.value)}
              className={`flex items-center gap-2 sm:gap-3 px-3 sm:px-4 py-2 sm:py-3 rounded-lg transition-all duration-200 whitespace-nowrap flex-shrink-0 sm:flex-shrink ${activeNav === item.value
                ? "bg-[#E6A65D] text-[#0B2B48] font-semibold shadow-lg"
                : "text-white/80 hover:bg-white/10 hover:text-white"
                }`}
            >
              <item.icon className="w-4 h-4 sm:w-5 sm:h-5 flex-shrink-0" />
              <span className="text-xs sm:text-sm">{item.label}</span>
            </button>
          ))}
        </div>
      </nav>

      {/* Demo role switcher - solo cuando no hay auth */}
      {isDemo && (
        <div className="px-3 sm:px-4 py-2 border-t border-white/10">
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

      {/* User Section - Hidden on very small screens */}
      <div className="p-3 sm:p-4 border-t border-white/10 hidden sm:block">
        <div className="flex items-center gap-3 px-4 py-3">
          <div className="w-9 h-9 bg-[#E6A65D]/20 rounded-full flex items-center justify-center flex-shrink-0">
            <span className="text-[#E6A65D] font-semibold text-sm">{initials}</span>
          </div>
          <div className="flex-1 min-w-0">
            <p className="text-sm font-medium text-white truncate">{displayName}</p>
            <p className="text-xs text-white/50 truncate">{displayEmail}</p>
          </div>
        </div>
        <button
          type="button"
          onClick={handleLogout}
          className="w-full flex items-center gap-3 px-4 py-2 mt-2 rounded-lg text-white/60 hover:bg-white/5 hover:text-white/80 transition-colors"
        >
          <LogOut className="w-4 h-4" />
          <span className="text-sm">Cerrar Sesión</span>
        </button>
      </div>

      {/* Mobile logout button */}
      <div className="sm:hidden p-3 border-t border-white/10">
        <button
          type="button"
          onClick={handleLogout}
          className="w-full flex items-center gap-2 px-3 py-2 rounded-lg text-white/60 hover:bg-white/5 hover:text-white/80 transition-colors text-sm"
        >
          <LogOut className="w-4 h-4" />
          <span>Cerrar Sesión</span>
        </button>
      </div>

      {/* Version */}
      <div className="px-4 sm:px-6 py-2 sm:py-3 border-t border-white/10 hidden sm:block">
        <p className="text-xs text-white/30">v2.2.0 - {role === "SECRETARIA" ? "Secretaria" : "Enterprise"}</p>
      </div>
    </aside>
  )
}
