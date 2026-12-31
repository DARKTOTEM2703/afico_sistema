"use client";

import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useEffect, useMemo, useSyncExternalStore, type ReactNode } from "react";
import { authService } from "@/lib/services/auth.service";
import { finishPendingLogout, session } from "@/lib/session";
import type { SessionUser } from "@/lib/types/auth.types";

interface AuthContextType {
  user: SessionUser | null;
  /** true mientras el servidor o la hidratación aún no conocen la sesión del navegador. */
  isLoading: boolean;
  logout: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextType | undefined>(undefined);

function parseUser(raw: string | null | undefined): SessionUser | null {
  try {
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();

  // La sesión puede cambiar sin pasar por logout() (otra pestaña, sesión vencida): los datos en caché son de quien
  // los pidió. Este efecto va antes de useSyncExternalStore para limpiar antes de que la pantalla se vuelva a pintar.
  useEffect(() => {
    let current = parseUser(session.userSnapshot())?.id;
    return session.subscribe(() => {
      const next = parseUser(session.userSnapshot())?.id;
      if (next === current) return;
      // De una cuenta directo a otra, lo que está en pantalla se vuelve a pedir
      if (current && next) void queryClient.resetQueries();
      else queryClient.clear();
      current = next;
    });
  }, [queryClient]);

  const raw = useSyncExternalStore<string | null | undefined>(
    session.subscribe,
    session.userSnapshot,
    () => undefined
  );

  useEffect(() => {
    void finishPendingLogout();
    window.addEventListener("online", finishPendingLogout);
    return () => window.removeEventListener("online", finishPendingLogout);
  }, []);

  const logout = useCallback(async () => {
    await authService.logout(); // la caché se limpia al cambiar la sesión
  }, []);

  const value = useMemo(() => ({ user: parseUser(raw), isLoading: raw === undefined, logout }), [raw, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
