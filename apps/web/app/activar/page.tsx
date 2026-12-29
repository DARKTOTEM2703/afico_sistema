"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { AccessPage } from "@/components/AccessPage";
import { PasswordForm } from "@/components/PasswordForm";
import { buttonClass } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { authService } from "@/lib/services/auth.service";

function Activation() {
  const token = useSearchParams().get("token");
  const [done, setDone] = useState(false);

  if (done) {
    return (
      <AccessPage title="Tu contraseña quedó lista" subtitle="Ya puedes entrar con tu correo y tu nueva contraseña.">
        <Link href="/login" className={buttonClass("primary", "w-full")}>
          Iniciar sesión
        </Link>
      </AccessPage>
    );
  }
  return (
    <AccessPage title="Crea tu contraseña" subtitle="Con ella entrarás a AFICO de ahora en adelante.">
      {token ? (
        <PasswordForm
          submitLabel="Guardar contraseña"
          onSubmit={async (password) => {
            await authService.activate(token, password);
            setDone(true);
          }}
        />
      ) : (
        <Alert>El enlace está incompleto. Ábrelo directamente desde el correo que recibiste.</Alert>
      )}
      <p className="text-center text-sm">
        <Link href="/recuperar" className="inline-block py-2 font-medium underline underline-offset-4">
          ¿El enlace ya no sirve? Pide otro
        </Link>
      </p>
    </AccessPage>
  );
}

export default function ActivationPage() {
  return (
    <Suspense>
      <Activation />
    </Suspense>
  );
}
