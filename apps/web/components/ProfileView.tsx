"use client";

import { useEffect, useState } from "react";
import apiService from "@/lib/services/api.service";
import { useAuth } from "@/lib/hooks/useAuth";
import { User, Shield, KeyRound, CheckCircle2 } from "lucide-react";

interface MeResponse {
  id?: string;
  email?: string;
  fullName?: string;
  role?: string;
  status?: string;
}

export function ProfileView() {
  const { user } = useAuth();
  const [me, setMe] = useState<MeResponse | null>(null);
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<{ type: "ok" | "err"; text: string } | null>(null);

  useEffect(() => {
    apiService
      .get<MeResponse>("/auth/me")
      .then(setMe)
      .catch(() => setMe(null));
  }, []);

  const displayName = me?.fullName || user?.fullName || "Usuario";
  const displayEmail = me?.email || user?.email || "-";
  const displayRole = me?.role || user?.role || "-";

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setMessage(null);
    if (newPassword.length < 8) {
      setMessage({ type: "err", text: "La nueva contraseña debe tener al menos 8 caracteres." });
      return;
    }
    if (newPassword !== confirmPassword) {
      setMessage({ type: "err", text: "Las contraseñas no coinciden." });
      return;
    }
    setSaving(true);
    try {
      await apiService.post("/auth/change-password-authenticated", {
        currentPassword,
        newPassword,
      });
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setMessage({ type: "ok", text: "Contraseña actualizada correctamente." });
    } catch (err) {
      setMessage({
        type: "err",
        text: err instanceof Error ? err.message : "No se pudo actualizar la contraseña.",
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-foreground md:text-3xl">
          Mi perfil
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Información de tu cuenta y seguridad de acceso.
        </p>
      </div>

      {/* Account Info */}
      <div className="rounded-xl border border-border bg-card p-6 shadow-xs space-y-4">
        <div className="flex items-center gap-4">
          <div className="flex h-12 w-12 items-center justify-center rounded-full bg-primary/15 text-primary">
            <User className="h-6 w-6" />
          </div>
          <div>
            <h2 className="text-lg font-semibold text-foreground">{displayName}</h2>
            <p className="text-sm text-muted-foreground">{displayEmail}</p>
          </div>
        </div>

        <div className="grid gap-3 border-t border-border pt-4 sm:grid-cols-2">
          <div className="rounded-lg bg-muted/50 p-3">
            <p className="text-[11px] font-medium text-muted-foreground">ROL</p>
            <p className="mt-1 flex items-center gap-1.5 text-sm font-semibold text-foreground">
              <Shield className="h-4 w-4 text-accent" />
              <span>{displayRole}</span>
            </p>
          </div>
          <div className="rounded-lg bg-muted/50 p-3">
            <p className="text-[11px] font-medium text-muted-foreground">ESTADO</p>
            <p className="mt-1 text-sm font-semibold text-emerald-500">
              {me?.status || "ACTIVE"}
            </p>
          </div>
        </div>
      </div>

      {/* Password Form */}
      <div className="rounded-xl border border-border bg-card p-6 shadow-xs space-y-4">
        <div className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-accent" />
          <h2 className="text-base font-semibold text-foreground">Cambiar contraseña</h2>
        </div>

        {message && (
          <div
            role="alert"
            className={`flex items-center gap-2 rounded-lg border px-4 py-3 text-sm ${
              message.type === "ok"
                ? "border-emerald-500/40 bg-emerald-500/10 text-emerald-500"
                : "border-destructive/40 bg-destructive/10 text-destructive"
            }`}
          >
            {message.type === "ok" && <CheckCircle2 className="h-4 w-4 shrink-0" />}
            <span>{message.text}</span>
          </div>
        )}

        <form onSubmit={handleChangePassword} className="space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="curr-pass" className="block text-sm font-medium text-foreground">
              Contraseña actual
            </label>
            <input
              id="curr-pass"
              autoComplete="current-password"
              type="password"
              required
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              className="w-full rounded-lg border border-input bg-background px-3.5 py-2 text-sm text-foreground"
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="space-y-1.5">
              <label htmlFor="new-pass" className="block text-sm font-medium text-foreground">
                Nueva contraseña
              </label>
              <input
                id="new-pass"
                autoComplete="new-password"
                type="password"
                required
                minLength={8}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="w-full rounded-lg border border-input bg-background px-3.5 py-2 text-sm text-foreground"
              />
            </div>
            <div className="space-y-1.5">
              <label htmlFor="conf-pass" className="block text-sm font-medium text-foreground">
                Confirmar contraseña
              </label>
              <input
                id="conf-pass"
                autoComplete="new-password"
                type="password"
                required
                minLength={8}
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className="w-full rounded-lg border border-input bg-background px-3.5 py-2 text-sm text-foreground"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="rounded-lg bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground hover:opacity-90 disabled:opacity-60"
          >
            {saving ? "Actualizando..." : "Guardar contraseña"}
          </button>
        </form>
      </div>
    </div>
  );
}
