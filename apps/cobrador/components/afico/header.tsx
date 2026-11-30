"use client"

import { Bell, Menu } from "lucide-react"

interface HeaderProps {
  userName: string
  showMenu?: boolean
  unreadNotifications?: number
  onMenuClick?: () => void
  onNotificationsClick?: () => void
}

export function AficoHeader({
  userName,
  showMenu = true,
  unreadNotifications = 0,
  onMenuClick,
  onNotificationsClick
}: HeaderProps) {
  return (
    <header className="bg-[var(--color-afico-navy)] text-white px-4 py-3 flex items-center justify-between">
      <div className="flex items-center gap-3">
        {showMenu && (
          <button
            type="button"
            onClick={onMenuClick}
            className="p-2 -ml-2 hover:bg-white/10 rounded-lg transition-colors"
          >
            <Menu className="w-6 h-6" />
          </button>
        )}
        <div className="flex items-center gap-2">
          <span className="text-xl font-bold tracking-tight">Afico</span>
        </div>
      </div>
      <div className="flex items-center gap-3">
        <span className="text-[var(--color-afico-gold)] font-medium">
          Hola, {userName}
        </span>
        <button
          type="button"
          onClick={onNotificationsClick}
          className="p-2 hover:bg-white/10 rounded-lg transition-colors relative"
        >
          <Bell className="w-5 h-5" />
          {unreadNotifications > 0 && (
            <span className="absolute top-1 right-1 w-2 h-2 bg-[var(--color-afico-red)] rounded-full" />
          )}
        </button>
      </div>
    </header>
  )
}
