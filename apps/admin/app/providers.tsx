"use client"

import { AuthProvider } from "@/lib/contexts/AuthContext"
import { AdminRoleProvider } from "@/lib/contexts/AdminRoleContext"

export function Providers({ children }: { children: React.ReactNode }) {
  return (
    <AuthProvider>
      <AdminRoleProvider>{children}</AdminRoleProvider>
    </AuthProvider>
  )
}
