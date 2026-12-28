"use client";

import { useState, type FormEvent } from "react";
import { Button, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";

interface PasswordFormProps {
  /** Correo de la cuenta, para que el gestor de contraseñas actualice la entrada correcta. */
  email?: string;
  askCurrent?: boolean;
  submitLabel: string;
  onSubmit: (newPassword: string, currentPassword: string) => Promise<void>;
}

export function PasswordForm({ email, askCurrent = false, submitLabel, onSubmit }: PasswordFormProps) {
  const [error, setError] = useState<string | null>(null);
  const [mismatch, setMismatch] = useState(false);
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const next = String(data.get("new-password"));
    setError(null);
    if (next !== data.get("confirm-password")) {
      setMismatch(true);
      form.querySelector<HTMLInputElement>("#confirm-password")?.focus();
      return;
    }
    setSaving(true);
    try {
      await onSubmit(next, String(data.get("current-password") ?? ""));
      form.reset();
    } catch (err) {
      setError(err instanceof Error ? err.message : "No se pudo guardar la contraseña.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      {error && <Alert>{error}</Alert>}
      {email && <input type="email" name="username" autoComplete="username" value={email} readOnly hidden />}
      {askCurrent && (
        <TextField id="current-password" label="Contraseña actual" type="password" autoComplete="current-password" required />
      )}
      <TextField
        id="new-password"
        label="Nueva contraseña"
        hint="De 8 a 72 caracteres."
        type="password"
        autoComplete="new-password"
        minLength={8}
        maxLength={72}
        required
      />
      <TextField
        id="confirm-password"
        label="Repite la nueva contraseña"
        type="password"
        autoComplete="new-password"
        required
        error={mismatch ? "las contraseñas no coinciden." : undefined}
        onInput={() => setMismatch(false)}
      />
      <Button type="submit" busy={saving} className="w-full">
        {submitLabel}
      </Button>
    </form>
  );
}
