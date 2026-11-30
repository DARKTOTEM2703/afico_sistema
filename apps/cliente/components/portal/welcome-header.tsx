"use client"

import { Bell } from "lucide-react"
import type { ClientResponse } from "@/lib/types/api.types"

export default function WelcomeHeader({ client }: { client?: ClientResponse | null }) {
  const name = client?.fullName?.split(" ")[0] ?? "Cliente"
  const hasDuePayment = true

  return (
    <div className="border-b border-border bg-card">
      <div className="mx-auto flex max-w-4xl items-center justify-between px-4 py-6 md:px-6">
        <div className="flex items-center gap-3">
          <h1 className="text-2xl font-semibold text-foreground">Hola, {name}</h1>
        </div>
        {/* Notification Badge */}
        {hasDuePayment && (
          <div className="relative">
            <Bell className="h-6 w-6 text-foreground" />
            <span className="absolute -right-2 -top-2 flex h-4 w-4 items-center justify-center rounded-full bg-red-500 text-xs font-bold text-white">
              1
            </span>
          </div>
        )}
      </div>
    </div>
  )
}
