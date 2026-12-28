"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { AccessPage } from "@/components/AccessPage";
import { PasswordForm } from "@/components/PasswordForm";
import { Button } from "@/components/kit/controls";
import { useAuth } from "@/lib/hooks/useAuth";
import { homeFor } from "@/lib/roles";
import { authService } from "@/lib/services/auth.service";

export default function ChangePasswordPage() {
  const { user, isLoading, logout } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (!isLoading && !user) router.replace("/login");
  }, [isLoading, user, router]);

  if (!user) return null;
  return (
    <AccessPage title="Elige tu contraseña" subtitle="La que usaste para entrar es temporal. Cámbiala para continuar.">
      <PasswordForm
        askCurrent
        email={user.email}
        submitLabel="Guardar y continuar"
        onSubmit={async (next, current) => {
          const updated = await authService.changePassword(user.email, current, next);
          router.replace(homeFor(updated.role));
        }}
      />
      <Button variant="outline" className="w-full" onClick={logout}>
        Cerrar sesión
      </Button>
    </AccessPage>
  );
}
