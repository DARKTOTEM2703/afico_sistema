"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { AccessPage } from "@/components/AccessPage";
import { Button, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { text } from "@/lib/forms";
import { authService } from "@/lib/services/auth.service";

export default function ForgotPasswordPage() {
  const [sentTo, setSentTo] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const email = text(new FormData(event.currentTarget), "email") ?? "";
    setError(null);
    setSentTo(null);
    setSending(true);
    try {
      await authService.forgotPassword(email);
      setSentTo(email);
    } catch (err) {
      setError(err instanceof Error ? err.message : "No se pudo enviar la solicitud.");
    } finally {
      setSending(false);
    }
  };

  return (
    <AccessPage title="Recupera tu acceso" subtitle="Te enviaremos un enlace para crear una nueva contraseña.">
      {error && <Alert>{error}</Alert>}
      {sentTo && (
        <Alert tone="success">
          Si {sentTo} pertenece a una cuenta activa, el enlace llegará en unos minutos. Revisa también el correo no deseado.
          Puedes pedir otro después de 5 minutos.
        </Alert>
      )}
      <form onSubmit={handleSubmit} className="space-y-4">
        <TextField
          id="email"
          label="Correo electrónico"
          type="email"
          autoComplete="username"
          spellCheck={false}
          enterKeyHint="send"
          maxLength={255}
          required
        />
        <Button type="submit" busy={sending} className="w-full">
          Enviar enlace
        </Button>
      </form>
      <p className="text-center text-sm">
        <Link href="/login" className="inline-block py-2 font-medium underline underline-offset-4">
          Volver a iniciar sesión
        </Link>
      </p>
    </AccessPage>
  );
}
