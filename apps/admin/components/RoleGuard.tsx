"use client"

import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import type { UserRole } from "@/lib/types/auth.types"

interface RoleGuardProps {
  roles: UserRole[]
  children: React.ReactNode
}

export function RoleGuard({ roles, children }: RoleGuardProps) {
  const { role } = useAdminRole()

  if (!roles.includes(role)) {
    return (
      <div className="p-8 flex flex-col items-center justify-center min-h-[200px] text-center">
        <p className="text-destructive font-medium">No tienes permisos para acceder a esta sección.</p>
        <p className="text-sm text-muted-foreground mt-2">Solo administradores pueden ver este contenido.</p>
      </div>
    )
  }

  return <>{children}</>
}
