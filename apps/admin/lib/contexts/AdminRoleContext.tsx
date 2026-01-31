"use client"

import React, { createContext, useContext, useState, useEffect, ReactNode } from "react"
import { AuthContext } from "./AuthContext"
import type { UserRole } from "@/lib/types/auth.types"

const DEMO_ROLE_KEY = "afico_demo_role"

interface AdminRoleContextType {
  role: UserRole
  setDemoRole: (role: UserRole) => void
  isDemo: boolean
}

const AdminRoleContext = createContext<AdminRoleContextType | undefined>(undefined)

export function AdminRoleProvider({ children }: { children: ReactNode }) {
  const { state } = useContext(AuthContext)
  const [demoRole, setDemoRoleState] = useState<UserRole>("ADMIN")

  useEffect(() => {
    if (typeof window !== "undefined") {
      const stored = sessionStorage.getItem(DEMO_ROLE_KEY) as UserRole | null
      if (stored && ["ADMIN", "SECRETARIA"].includes(stored)) {
        setDemoRoleState(stored)
      }
    }
  }, [])

  const setDemoRole = (role: UserRole) => {
    if (typeof window !== "undefined") {
      sessionStorage.setItem(DEMO_ROLE_KEY, role)
      setDemoRoleState(role)
    }
  }

  const isAuthenticated = state.isAuthenticated && state.user
  const role: UserRole = isAuthenticated ? (state.user!.role as UserRole) : demoRole
  const isDemo = !isAuthenticated

  return (
    <AdminRoleContext.Provider value={{ role, setDemoRole, isDemo }}>
      {children}
    </AdminRoleContext.Provider>
  )
}

export function useAdminRole() {
  const ctx = useContext(AdminRoleContext)
  if (!ctx) {
    return {
      role: "ADMIN" as UserRole,
      setDemoRole: () => { },
      isDemo: false,
    }
  }
  return ctx
}
