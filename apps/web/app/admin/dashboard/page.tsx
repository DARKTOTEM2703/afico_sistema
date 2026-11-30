"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import apiService from "@/lib/services/api.service";
import {
  ArrowUpRight,
  Wallet,
  CheckCircle2,
  AlertTriangle,
  Users,
  TrendingUp,
} from "lucide-react";
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
} from "recharts";

interface LoanDto {
  id: string | number;
  loanCode?: string;
  balance?: number;
  status: string;
}

interface ClientDto {
  id: string | number;
  fullName: string;
}

interface PaymentDto {
  id: number;
  paymentCode: string;
  amount: number;
  paymentMethod: string;
  paymentDate: string;
  clientName?: string | null;
  loanCode?: string | null;
  status: string;
}

function money(v: number) {
  return `$${v.toLocaleString("es-MX", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function isoDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

export default function AdminDashboardPage() {
  const [loans, setLoans] = useState<LoanDto[]>([]);
  const [clients, setClients] = useState<ClientDto[]>([]);
  const [todayPayments, setTodayPayments] = useState<PaymentDto[]>([]);
  const [weekPayments, setWeekPayments] = useState<PaymentDto[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const to = new Date();
    const from = new Date();
    from.setDate(from.getDate() - 6);

    Promise.all([
      apiService.get<LoanDto[]>("/loans").catch(() => []),
      apiService.get<ClientDto[]>("/clients").catch(() => []),
      apiService.get<PaymentDto[]>("/payments/today").catch(() => []),
      apiService
        .get<PaymentDto[]>(`/payments?from=${isoDate(from)}&to=${isoDate(to)}&limit=500`)
        .catch(() => []),
    ])
      .then(([l, c, pt, pw]) => {
        setLoans(Array.isArray(l) ? l : []);
        setClients(Array.isArray(c) ? c : []);
        setTodayPayments(Array.isArray(pt) ? pt : []);
        setWeekPayments(Array.isArray(pw) ? pw : []);
      })
      .finally(() => setLoading(false));
  }, []);

  const activeLoans = loans.filter((l) => l.status === "ACTIVE" || l.status === "OVERDUE");
  const overdueLoans = loans.filter((l) => l.status === "OVERDUE");
  const capitalColocado = activeLoans.reduce((s, l) => s + (Number(l.balance) || 0), 0);
  const carteraVencida = overdueLoans.reduce((s, l) => s + (Number(l.balance) || 0), 0);
  const recuperadoHoy = todayPayments.reduce((s, p) => s + (Number(p.amount) || 0), 0);
  const saludPct =
    capitalColocado > 0
      ? Math.max(0, Math.min(100, ((capitalColocado - carteraVencida) / capitalColocado) * 100))
      : 100;

  // Build 7-day chart series from real payments
  const chartData = Array.from({ length: 7 }).map((_, i) => {
    const d = new Date();
    d.setDate(d.getDate() - (6 - i));
    const key = isoDate(d);
    const total = weekPayments
      .filter((p) => (p.paymentDate || "").startsWith(key))
      .reduce((s, p) => s + (Number(p.amount) || 0), 0);
    return {
      day: d.toLocaleDateString("es-MX", { weekday: "short", day: "numeric" }),
      total,
    };
  });

  if (loading) {
    return (
      <div role="status" aria-live="polite" className="space-y-6">
        <span className="sr-only">Cargando resumen financiero...</span>
        <div className="h-9 w-56 animate-pulse rounded-lg bg-muted" />
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-32 animate-pulse rounded-xl border border-border bg-card" />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-foreground md:text-3xl">
            Resumen financiero
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Estado de cartera, cobranza diaria y actividad reciente.
          </p>
        </div>
        <Link
          href="/admin/pagos"
          className="inline-flex items-center gap-2 self-start rounded-lg bg-primary px-4 py-2.5 text-sm font-medium text-primary-foreground shadow-xs transition-opacity hover:opacity-90"
        >
          <span>Explorar pagos</span>
          <ArrowUpRight className="h-4 w-4" />
        </Link>
      </div>

      {/* KPI Strip */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <div className="rounded-xl border border-border bg-card p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Saldo en cartera
            </span>
            <div className="rounded-lg bg-primary/10 p-2 text-primary">
              <Wallet className="h-4 w-4" />
            </div>
          </div>
          <p className="mt-3 text-2xl font-semibold text-foreground tabular-nums">
            {money(capitalColocado)}
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            {activeLoans.length} préstamos activos
          </p>
        </div>

        <div className="rounded-xl border border-border bg-card p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Recuperado hoy
            </span>
            <div className="rounded-lg bg-emerald-500/10 p-2 text-emerald-500">
              <CheckCircle2 className="h-4 w-4" />
            </div>
          </div>
          <p className="mt-3 text-2xl font-semibold text-emerald-500 tabular-nums">
            {money(recuperadoHoy)}
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            {todayPayments.length} pagos registrados hoy
          </p>
        </div>

        <div className="rounded-xl border border-border bg-card p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Cartera vencida
            </span>
            <div className="rounded-lg bg-rose-500/10 p-2 text-rose-500">
              <AlertTriangle className="h-4 w-4" />
            </div>
          </div>
          <p className="mt-3 text-2xl font-semibold text-rose-500 tabular-nums">
            {money(carteraVencida)}
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            {overdueLoans.length} préstamos en mora
          </p>
        </div>

        <div className="rounded-xl border border-border bg-card p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Clientes
            </span>
            <div className="rounded-lg bg-accent/15 p-2 text-accent">
              <Users className="h-4 w-4" />
            </div>
          </div>
          <p className="mt-3 text-2xl font-semibold text-foreground tabular-nums">
            {clients.length}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">Registrados en sistema</p>
        </div>
      </div>

      {/* Analytics Row */}
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="rounded-xl border border-border bg-card p-6 shadow-xs lg:col-span-2">
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-foreground">Cobranza últimos 7 días</h2>
              <p className="text-xs text-muted-foreground">Ingresos diarios registrados</p>
            </div>
            <TrendingUp className="h-4 w-4 text-accent" />
          </div>
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={chartData} margin={{ top: 8, right: 8, left: -12, bottom: 0 }}>
                <defs>
                  <linearGradient id="aficoIncome" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#E6A65D" stopOpacity={0.35} />
                    <stop offset="95%" stopColor="#E6A65D" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" vertical={false} />
                <XAxis
                  dataKey="day"
                  tick={{ fill: "var(--muted-foreground)", fontSize: 12 }}
                  axisLine={false}
                  tickLine={false}
                />
                <YAxis
                  tick={{ fill: "var(--muted-foreground)", fontSize: 12 }}
                  axisLine={false}
                  tickLine={false}
                  tickFormatter={(v) => `$${v}`}
                />
                <Tooltip
                  contentStyle={{
                    backgroundColor: "var(--card)",
                    borderColor: "var(--border)",
                    borderRadius: "0.75rem",
                    color: "var(--foreground)",
                  }}
                  formatter={(v: number) => [money(v), "Cobrado"]}
                />
                <Area
                  type="monotone"
                  dataKey="total"
                  stroke="#E6A65D"
                  strokeWidth={2}
                  fill="url(#aficoIncome)"
                />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="flex flex-col justify-between rounded-xl border border-border bg-card p-6 shadow-xs">
          <div className="space-y-2">
            <h2 className="text-base font-semibold text-foreground">Salud de cartera</h2>
            <p className="text-xs text-muted-foreground">
              Proporción de saldo vigente frente a cartera vencida.
            </p>
          </div>

          <div className="my-6 space-y-3">
            <div className="flex items-baseline justify-between">
              <span className="text-3xl font-bold text-foreground tabular-nums">
                {saludPct.toFixed(0)}%
              </span>
              <span className="text-xs font-medium text-emerald-500">Vigente</span>
            </div>
            <div
              role="progressbar"
              aria-valuenow={Math.round(saludPct)}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-label="Porcentaje de cartera vigente"
              className="h-3 w-full overflow-hidden rounded-full bg-muted"
            >
              <div
                className="h-full rounded-full bg-emerald-500 transition-all"
                style={{ width: `${saludPct}%` }}
              />
            </div>
          </div>

          <div className="space-y-2 border-t border-border pt-4 text-xs">
            <div className="flex justify-between">
              <span className="text-muted-foreground">Vigente</span>
              <span className="font-medium text-foreground tabular-nums">
                {money(Math.max(0, capitalColocado - carteraVencida))}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-muted-foreground">En mora</span>
              <span className="font-medium text-rose-500 tabular-nums">{money(carteraVencida)}</span>
            </div>
          </div>
        </div>
      </div>

      {/* Recent Payments */}
      <div className="overflow-hidden rounded-xl border border-border bg-card shadow-xs">
        <div className="flex items-center justify-between border-b border-border px-6 py-4">
          <div>
            <h2 className="text-base font-semibold text-foreground">Pagos de hoy</h2>
            <p className="text-xs text-muted-foreground">Últimos movimientos registrados</p>
          </div>
          <Link href="/admin/pagos" className="text-xs font-medium text-accent hover:underline">
            Ver historial completo
          </Link>
        </div>

        {todayPayments.length === 0 ? (
          <p className="px-6 py-10 text-center text-sm text-muted-foreground">
            Sin pagos registrados el día de hoy.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs font-medium text-muted-foreground">
                <tr>
                  <th className="px-6 py-3">Folio</th>
                  <th className="px-6 py-3">Cliente</th>
                  <th className="px-6 py-3">Préstamo</th>
                  <th className="px-6 py-3 text-right">Monto</th>
                  <th className="px-6 py-3">Hora</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {todayPayments.slice(0, 8).map((p) => (
                  <tr key={p.id} className="transition-colors hover:bg-muted/40">
                    <td className="px-6 py-3.5 font-mono text-xs text-muted-foreground">
                      {p.paymentCode}
                    </td>
                    <td className="px-6 py-3.5 font-medium text-foreground">
                      {p.clientName || "-"}
                    </td>
                    <td className="px-6 py-3.5 font-mono text-xs text-muted-foreground">
                      {p.loanCode || "-"}
                    </td>
                    <td className="px-6 py-3.5 text-right font-medium text-emerald-500 tabular-nums">
                      {money(Number(p.amount) || 0)}
                    </td>
                    <td className="px-6 py-3.5 text-xs text-muted-foreground tabular-nums">
                      {new Date(p.paymentDate).toLocaleTimeString("es-MX", {
                        hour: "2-digit",
                        minute: "2-digit",
                      })}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
