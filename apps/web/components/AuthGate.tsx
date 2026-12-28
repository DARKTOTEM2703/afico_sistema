"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { useAuth } from "@/lib/hooks/useAuth";

/** Muestra la zona privada solo con sesión iniciada y, si la cuenta es nueva, con la contraseña ya cambiada. */
export function AuthGate({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  const target = isLoading
    ? null
    : !user
      ? `/login?redirect=${encodeURIComponent(pathname)}`
      : user.requiresPasswordChange
        ? "/cambiar-contrasena"
        : null;

  useEffect(() => {
    if (target) router.replace(target);
  }, [target, router]);

  if (isLoading || target) {
    return (
      <div role="status" className="flex min-h-dvh items-center justify-center bg-background text-sm text-muted-foreground">
        Comprobando tu sesión…
      </div>
    );
  }
  return children;
}
