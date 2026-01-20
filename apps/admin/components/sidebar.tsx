"use client"

import { LayoutGrid, Users, CreditCard, UserCog, Settings } from "lucide-react"
import type { NavItem } from "@/app/page"

interface SidebarProps {
  activeNav: NavItem
  setActiveNav: (nav: NavItem) => void
}

const navItems: Array<{ icon: any; label: string; value: NavItem }> = [
  { icon: LayoutGrid, label: "Dashboard", value: "dashboard" },
  { icon: Users, label: "Clients", value: "clients" },
  { icon: CreditCard, label: "Loans", value: "loans" },
  { icon: UserCog, label: "Users", value: "users" },
  { icon: Settings, label: "Settings", value: "settings" },
]

export function Sidebar({ activeNav, setActiveNav }: SidebarProps) {
  return (
    <aside className="w-64 bg-sidebar text-sidebar-foreground border-r border-sidebar-border p-6 flex flex-col">
      {/* Logo */}
      <div className="mb-8">
        <h1 className="text-2xl font-bold text-sidebar-primary">Afico</h1>
        <p className="text-xs text-sidebar-foreground/60 mt-1">Enterprise</p>
      </div>

      {/* Navigation */}
      <nav className="space-y-2 flex-1">
        {navItems.map((item) => (
          <button
            key={item.value}
            onClick={() => setActiveNav(item.value)}
            className={`w-full flex items-center gap-3 px-4 py-3 rounded-lg transition-colors ${
              activeNav === item.value
                ? "bg-sidebar-primary text-sidebar-primary-foreground"
                : "text-sidebar-foreground hover:bg-sidebar-accent"
            }`}
          >
            <item.icon className="w-5 h-5" />
            <span className="text-sm font-medium">{item.label}</span>
          </button>
        ))}
      </nav>

      {/* Footer */}
      <div className="pt-4 border-t border-sidebar-border">
        <p className="text-xs text-sidebar-foreground/50">v1.0.0</p>
      </div>
    </aside>
  )
}
