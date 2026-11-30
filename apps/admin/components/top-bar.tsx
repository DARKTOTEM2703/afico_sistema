"use client"

import { Bell, Settings, LogOut, User } from "lucide-react"
import { useState } from "react"
import type { NavItem } from "@/app/page"

interface TopBarProps {
  activeNav: NavItem
}

const titles: Record<NavItem, string> = {
  dashboard: "Dashboard",
  clientes: "Clientes",
  prestamos: "Préstamos",
  mapa: "Mapa GPS",
  auditoria: "Auditoría",
  reportes: "Reportes",
}

export function TopBar({ activeNav }: TopBarProps) {
  const [showProfile, setShowProfile] = useState(false)

  return (
    <header className="bg-card border-b border-border h-16 px-8 flex items-center justify-between">
      <div className="flex items-center gap-4">
        <h2 className="text-lg font-semibold text-foreground">{titles[activeNav]}</h2>
      </div>

      <div className="flex items-center gap-6">
        {/* Notifications */}
        <button className="relative p-2 hover:bg-muted rounded-lg transition-colors">
          <Bell className="w-5 h-5 text-foreground/60" />
          <span className="absolute top-1 right-1 w-2 h-2 bg-destructive rounded-full" />
        </button>

        {/* User Profile Dropdown */}
        <div className="relative">
          <button
            onClick={() => setShowProfile(!showProfile)}
            className="flex items-center gap-3 p-2 hover:bg-muted rounded-lg transition-colors"
          >
            <div className="w-8 h-8 bg-primary rounded-lg flex items-center justify-center">
              <User className="w-4 h-4 text-primary-foreground" />
            </div>
            <span className="text-sm font-medium text-foreground">Admin</span>
          </button>

          {showProfile && (
            <div className="absolute right-0 mt-2 w-48 bg-card border border-border rounded-lg shadow-lg z-50">
              <div className="p-4 border-b border-border">
                <p className="text-sm font-medium">John Doe</p>
                <p className="text-xs text-foreground/60">admin@example.com</p>
              </div>
              <button className="w-full flex items-center gap-2 px-4 py-2 text-sm hover:bg-muted">
                <Settings className="w-4 h-4" />
                Settings
              </button>
              <button className="w-full flex items-center gap-2 px-4 py-2 text-sm hover:bg-muted text-destructive">
                <LogOut className="w-4 h-4" />
                Logout
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  )
}
