"use client"

import { Home, Map, Wallet, User } from "lucide-react"
import { cn } from "@/lib/utils"

interface BottomNavProps {
  activeTab: "home" | "map" | "wallet" | "profile"
  onTabChange: (tab: "home" | "map" | "wallet" | "profile") => void
}

export function BottomNav({ activeTab, onTabChange }: BottomNavProps) {
  const tabs = [
    { id: "home" as const, icon: Home, label: "Ruta" },
    { id: "map" as const, icon: Map, label: "Mapa" },
    { id: "wallet" as const, icon: Wallet, label: "Cierre" },
    { id: "profile" as const, icon: User, label: "Perfil" },
  ]

  return (
    <nav className="bg-white border-t border-gray-200 px-2 py-2 fixed bottom-0 left-0 right-0 max-w-[430px] md:max-w-[768px] lg:max-w-[1024px] mx-auto">
      <div className="flex items-center justify-around">
        {tabs.map((tab) => {
          const Icon = tab.icon
          const isActive = activeTab === tab.id
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => onTabChange(tab.id)}
              className={cn(
                "flex flex-col items-center gap-1 px-4 py-2 rounded-lg transition-colors min-w-[64px]",
                isActive
                  ? "text-[var(--color-afico-navy)]"
                  : "text-gray-400 hover:text-gray-600"
              )}
            >
              <Icon className={cn("w-6 h-6", isActive && "stroke-[2.5]")} />
              <span className={cn("text-xs", isActive ? "font-semibold" : "font-medium")}>
                {tab.label}
              </span>
            </button>
          )
        })}
      </div>
    </nav>
  )
}
