"use client"

import { useState } from "react"
import { Home, Map, DollarSign, User } from "lucide-react"

export function BottomNavigation() {
  const [active, setActive] = useState("home")

  const navItems = [
    { id: "home", label: "Dashboard", icon: Home },
    { id: "map", label: "Map", icon: Map },
    { id: "closeout", label: "Closeout", icon: DollarSign },
    { id: "profile", label: "Profile", icon: User },
  ]

  return (
    <div className="fixed bottom-0 left-1/2 transform -translate-x-1/2 w-full max-w-[420px] bg-white border-t border-gray-200 px-4 py-3 flex items-center justify-around">
      {navItems.map((item) => {
        const Icon = item.icon
        const isActive = active === item.id

        return (
          <button
            key={item.id}
            onClick={() => setActive(item.id)}
            className="flex flex-col items-center justify-center gap-1 p-2 rounded-lg transition-colors cursor-pointer min-h-[44px] min-w-[44px]"
            aria-label={item.label}
          >
            <Icon size={24} className={isActive ? "text-emerald-500" : "text-gray-400 hover:text-gray-600"} />
            <span className={`text-xs font-medium ${isActive ? "text-emerald-500" : "text-gray-500"}`}>
              {item.label}
            </span>
          </button>
        )
      })}
    </div>
  )
}
