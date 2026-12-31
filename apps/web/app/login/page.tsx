"use client";

import Link from "next/link";
import { useState, Suspense } from "react";
import { useSearchParams } from "next/navigation";
import { Eye, EyeOff, ArrowRight, Loader2 } from "lucide-react";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";
import { destinationAfterLogin } from "@/lib/roles";
import { authService } from "@/lib/services/auth.service";

function LoginForm() {
  const searchParams = useSearchParams();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const user = await authService.login(email, password);
      // Navegación completa: el enrutador puede recordar la redirección a /login de cuando no había cookies
      window.location.replace(
        user.requiresPasswordChange
          ? "/cambiar-contrasena"
          : destinationAfterLogin(searchParams.get("redirect"), user.role)
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "No se pudo iniciar sesión.");
      setLoading(false);
    }
  };

  return (
    <div className="relative grid min-h-screen bg-background text-foreground lg:grid-cols-12">
      <div className="absolute top-4 right-4 z-20">
        <AccessibilityToolbar />
      </div>

      {/* Left Brand Panel */}
      <div className="relative hidden flex-col justify-between overflow-hidden border-r border-border bg-[#0B111E] p-12 text-white lg:col-span-5 lg:flex">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 -left-24 h-80 w-80 rounded-full bg-[#E6A65D]/15 blur-3xl"
        />
        <div className="relative flex items-center gap-3">
          <AficoLogo size={38} showText={false} />
          <span className="text-lg font-semibold tracking-tight">AFICO</span>
        </div>

        <div className="relative max-w-sm space-y-4">
          <h1 className="text-3xl font-semibold tracking-tight text-white">
            Control de cartera y cobranza en tiempo real.
          </h1>
          <p className="text-sm leading-relaxed text-slate-300">
            Administra créditos, valida pagos en campo con geolocalización y da seguimiento a cada cliente desde un solo lugar.
          </p>
        </div>

        <p className="relative text-xs text-slate-400">AFICO Core Banking</p>
      </div>

      {/* Right Form Panel */}
      <main id="main-content" className="flex items-center justify-center px-6 py-12 lg:col-span-7">
        <div className="w-full max-w-sm space-y-8 rounded-2xl border border-border bg-card p-8 shadow-sm">
          <div className="space-y-2">
            <div className="flex items-center gap-2.5 lg:hidden">
              <div className="flex h-8 w-8 items-center justify-center rounded-md bg-primary text-xs font-bold text-primary-foreground">
                A
              </div>
              <span className="text-base font-semibold text-foreground">AFICO</span>
            </div>
            <h2 className="text-2xl font-semibold tracking-tight text-foreground">
              Iniciar sesión
            </h2>
            <p className="text-sm text-muted-foreground">
              Entra con tu cuenta de oficina o de cobrador.
            </p>
          </div>

          {error && (
            <div
              role="alert"
              className="rounded-lg border border-destructive/40 bg-destructive/10 px-4 py-3 text-sm text-destructive"
            >
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="space-y-1.5">
              <label htmlFor="email" className="block text-sm font-medium text-foreground">
                Correo electrónico
              </label>
              <input
                id="email"
                type="email"
                required
                autoComplete="username"
                spellCheck={false}
                aria-invalid={!!error}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="block w-full rounded-lg border border-input bg-background px-3.5 py-2.5 text-base text-foreground placeholder:text-muted-foreground"
              />
            </div>

            <div className="space-y-1.5">
              <label htmlFor="password" className="block text-sm font-medium text-foreground">
                Contraseña
              </label>
              <div className="relative">
                <input
                  id="password"
                  type={showPassword ? "text" : "password"}
                  required
                  autoComplete="current-password"
                  aria-invalid={!!error}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="block w-full rounded-lg border border-input bg-background px-3.5 py-2.5 pr-10 text-base text-foreground placeholder:text-muted-foreground"
                />
                <button
                  type="button"
                  aria-label={showPassword ? "Ocultar contraseña" : "Mostrar contraseña"}
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute inset-y-0 right-0 flex items-center px-3 text-muted-foreground hover:text-foreground"
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-primary px-4 py-2.5 text-sm font-semibold text-primary-foreground transition-opacity hover:opacity-90 disabled:opacity-60"
            >
              {loading ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Verificando...</span>
                </>
              ) : (
                <>
                  <span>Entrar</span>
                  <ArrowRight className="h-4 w-4" />
                </>
              )}
            </button>
          </form>

          <p className="text-center text-sm">
            <Link href="/recuperar" className="inline-block py-2 font-medium text-foreground underline underline-offset-4">
              ¿Olvidaste tu contraseña?
            </Link>
          </p>
        </div>
      </main>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<div className="min-h-screen bg-background" />}>
      <LoginForm />
    </Suspense>
  );
}
