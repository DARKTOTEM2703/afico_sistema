"use client"

import React, { createContext, useContext, useEffect, useState, ReactNode } from "react"
import { clientService } from "@/lib/services/client.service"
import { loanService } from "@/lib/services/loan.service"
import type { ClientResponse } from "@/lib/types/api.types"
import type { LoanResponse } from "@/lib/types/api.types"

interface ClientPortalState {
  client: ClientResponse | null
  loans: LoanResponse[]
  isLoading: boolean
  error: string | null
  token: string | null
}

const defaultState: ClientPortalState = {
  client: null,
  loans: [],
  isLoading: true,
  error: null,
  token: null,
}

const ClientPortalContext = createContext<ClientPortalState>(defaultState)

export function ClientPortalProvider({ children, token }: { children: ReactNode; token: string | null }) {
  const [state, setState] = useState<ClientPortalState>({ ...defaultState, token })

  useEffect(() => {
    if (!token) {
      setState((s) => ({ ...s, isLoading: false, error: "Token de acceso no proporcionado" }))
      return
    }
    setState((s) => ({ ...s, isLoading: true, error: null }))
    try { localStorage.setItem("magic_token", token) } catch {}
    clientService
      .getClientByMagicLink(token)
      .then((client) => {
        return loanService.getLoansByMagicLink(token).then((loans) => ({ client, loans }))
      })
      .then(({ client, loans }) => {
        setState((s) => ({ ...s, client, loans, isLoading: false }))
      })
      .catch((e) => {
        setState((s) => ({
          ...s,
          error: e instanceof Error ? e.message : "Error al cargar datos",
          isLoading: false,
        }))
      })
  }, [token])

  return <ClientPortalContext.Provider value={state}>{children}</ClientPortalContext.Provider>
}

export function useClientPortal() {
  return useContext(ClientPortalContext)
}
