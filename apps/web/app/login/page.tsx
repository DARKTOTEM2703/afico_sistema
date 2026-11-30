"use client";

import { useState, Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { Eye, EyeOff, ArrowRight, Loader2 } from "lucide-react";
import { envConfig } from "@/lib/config/env.config";

function LoginForm() {
  const router = useRouter();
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
      const res = await fetch(`${envConfig.apiUrl}/auth/login`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-Requested-With": "XMLHttpRequest",
        },
        body: JSON.stringify({ email: email.trim(), password }),
      });

      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.error || data.message || "Credenciales inválidas");
      }
      if (!data.token || !data.user) {
        throw new Error("Respuesta del servidor inválida");
      }

      localStorage.setItem("token", data.token);
      if (data.refreshToken) localStorage.setItem("refreshToken", data.refreshToken);
      localStorage.setItem(
        "user",
        JSON.stringify({
          id: data.user.id,
          email: data.user.email,
          fullName: data.user.fullName,
          role: data.user.role,
        })
      );
      const secure = window.location.protocol === "https:" ? "; Secure" : "";
      document.cookie = `accessToken=${data.token}; path=/; max-age=3600; SameSite=Lax${secure}`;

      const redirect = searchParams.get("redirect");
      if (redirect && redirect.startsWith("/")) {
        window.location.href = redirect;
        return;
      }
      const role = String(data.user.role || "").toUpperCase();
      window.location.href = role === "COBRADOR" ? "/cobrador/ruta" : "/admin/dashboard";
    } catch (err) {
      setError(err instanceof Error ? err.message : "Credenciales inválidas");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="grid min-h-screen lg:grid-cols-12">
      {/* Left Brand Panel */}
      <div className="hidden flex-col justify-between bg-[#0B2B48] p-12 text-white lg:col-span-5 lg:flex">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#D99B4E] text-sm font-bold text-[#0B2B48]">
            A
          </div>
          <span className="text-lg font-semibold tracking-tight">AFICO</span>
        </div>

        <div className="max-w-sm space-y-4">
          <h1 className="text-3xl font-semibold tracking-tight text-white">
            Control de cartera y cobranza en tiempo real.
          </h1>
          <p className="text-sm leading-relaxed text-slate-300">
            Administra créditos, valida pagos en campo con geolocalización y da seguimiento a cada cliente desde un solo lugar.
          </p>
        </div>

        <p className="text-xs text-slate-400">AFICO Core Banking</p>
      </div>

      {/* Right Form Panel */}
      <div className="flex items-center justify-center bg-[#F8FAFC] px-6 py-12 lg:col-span-7">
        <div className="w-full max-w-sm space-y-8">
          <div className="space-y-2">
            <div className="flex items-center gap-2.5 lg:hidden">
              <div className="flex h-8 w-8 items-center justify-center rounded-md bg-[#0B2B48] text-xs font-bold text-[#D99B4E]">
                A
              </div>
              <span className="text-base font-semibold text-[#0B2B48]">AFICO</span>
            </div>
            <h2 className="text-2xl font-semibold tracking-tight text-slate-900">
              Iniciar sesión
            </h2>
            <p className="text-sm text-slate-500">
              Ingresa con tu cuenta de administrador o cobrador.
            </p>
          </div>

          {error && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="space-y-1.5">
              <label htmlFor="email" className="block text-sm font-medium text-slate-700">
                Correo electrónico
              </label>
              <input
                id="email"
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="nombre@afico.local"
                className="block w-full rounded-lg border border-slate-200 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-[#0B2B48] focus:outline-none focus:ring-2 focus:ring-[#0B2B48]/10"
              />
            </div>

            <div className="space-y-1.5">
              <label htmlFor="password" className="block text-sm font-medium text-slate-700">
                Contraseña
              </label>
              <div className="relative">
                <input
                  id="password"
                  type={showPassword ? "text" : "password"}
                  required
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="block w-full rounded-lg border border-slate-200 bg-white px-3.5 py-2.5 pr-10 text-sm text-slate-900 placeholder:text-slate-400 focus:border-[#0B2B48] focus:outline-none focus:ring-2 focus:ring-[#0B2B48]/10"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute inset-y-0 right-0 flex items-center px-3 text-slate-400 hover:text-slate-600"
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#0B2B48] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#0B2B48]/90 disabled:opacity-60"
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
        </div>
      </div>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<div className="min-h-screen bg-[#F8FAFC]" />}>
      <LoginForm />
    </Suspense>
  );
}
