"use client";

import { useState } from "react";
import { PasswordForm } from "@/components/PasswordForm";
import { Alert } from "@/components/kit/feedback";
import { Card, PageHeader } from "@/components/kit/layout";
import { useAuth } from "@/lib/hooks/useAuth";
import { ROLE_LABELS } from "@/lib/roles";
import { authService } from "@/lib/services/auth.service";

export function ProfileView() {
  const { user } = useAuth();
  const [saved, setSaved] = useState(false);
  if (!user) return null;

  return (
    <div className="max-w-xl space-y-6">
      <PageHeader title="Mi perfil" />
      <Card className="p-6">
        <dl className="space-y-3 text-sm">
          {[
            ["Nombre", user.fullName],
            ["Correo", user.email],
            ["Rol", ROLE_LABELS[user.role]],
          ].map(([label, value]) => (
            <div key={label} className="flex justify-between gap-4">
              <dt className="text-muted-foreground">{label}</dt>
              <dd className="text-right font-medium break-all">{value}</dd>
            </div>
          ))}
        </dl>
      </Card>
      <Card className="space-y-4 p-6">
        <h2 className="text-base font-semibold">Cambiar contraseña</h2>
        <p className="text-sm text-muted-foreground">Se cerrará tu sesión en los demás dispositivos.</p>
        {saved && <Alert tone="success">Contraseña actualizada.</Alert>}
        <PasswordForm
          askCurrent
          email={user.email}
          submitLabel="Guardar contraseña"
          onSubmit={async (next, current) => {
            setSaved(false);
            await authService.changePassword(user.email, current, next);
            setSaved(true);
          }}
        />
      </Card>
    </div>
  );
}
