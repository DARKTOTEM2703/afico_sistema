"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import apiService from "@/lib/services/api.service";
import { ArrowUpRight, Wallet, CheckCircle2, AlertTriangle, Users } from "lucide-react";

interface LoanDto {
  id: string | number;
  loanCode?: string;
  clientId?: string | number;
  amount?: number;
  totalAmount?: number;
  balance?: number;
  status: string;
  dueDate?: string;
}

interface ClientDto {
  id: string | number;
  fullName: string;
  status?: string;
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

export default function AdminDashboardPage() {
  const [loans, setLoans] = useState<LoanDto[]>([]);
  const [clients, setClients] = useState<ClientDto[]>([]);
  const [todayPayments, setTodayPayments] = useState<PaymentDto[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      apiService.get<LoanDto[]>("/loans").catch(() => []),
      apiService.get<ClientDto[]>("/clients").catch(() => []),
      apiService.get<PaymentDto[]>("/payments/today").catch(() => []),
    ])
      .then(([l, c, p]) => {
        setLoans(Array.isArray(l) ? l : []);
        setClients(Array.isArray(c) ? c : []);
        setTodayPayments(Array.isArray(p) ? p : []);
      })
      .finally(() => setLoading(false));
  }, []);

  const activeLoans = loans.filter((l) => l.status === "ACTIVE" || l.status === "OVERDUE");
  const overdueLoans = loans.filter((l) => l.status === "OVERDUE");
  const capitalColocado = activeLoans.reduce((s, l) => s + (Number(l.balance) || 0), 0);
  const carteraVencida = overdueLoans.reduce((s, l) => s + (Number(l.balance) || 0), 0);
  const recuperadoHoy = todayPayments.reduce((s, p) => s + (Number(p.amount) || 0), 0);

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="h-8 w-48 animate-pulse rounded bg-slate-200" />
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-28 animate-pulse rounded-xl border border-slate-200 bg-white" />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Resumen</h1>
          <p className="text-sm text-slate-500">Estado actual de cartera, cobros del día y clientes.</p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            href="/admin/pagos"
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            <span>Ver pagos</span>
            <ArrowUpRight className="h-4 w-4 text-slate-400" />
          </Link>
        </div>
      </div>

      {/* KPI Strip */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between text-xs font-medium text-slate-500">
            <span>SALDO EN CARTERA</span>
            <Wallet className="h-4 w-4 text-[#0B2B48]" />
          </div>
          <p className="mt-3 text-2xl font-semibold text-slate-900 tabular-nums">
            {money(capitalColocado)}
          </p>
          <p className="mt-1 text-xs text-slate-500 tabular-nums">
            {activeLoans.length} préstamos activos
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between text-xs font-medium text-slate-500">
            <span>RECUPERADO HOY</span>
            <CheckCircle2 className="h-4 w-4 text-emerald-600" />
          </div>
          <p className="mt-3 text-2xl font-semibold text-emerald-700 tabular-nums">
            {money(recuperadoHoy)}
          </p>
          <p className="mt-1 text-xs text-slate-500 tabular-nums">
            {todayPayments.length} pagos hoy
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between text-xs font-medium text-slate-500">
            <span>CARTERA VENCIDA</span>
            <AlertTriangle className="h-4 w-4 text-rose-600" />
          </div>
          <p className="mt-3 text-2xl font-semibold text-rose-700 tabular-nums">
            {money(carteraVencida)}
          </p>
          <p className="mt-1 text-xs text-slate-500 tabular-nums">
            {overdueLoans.length} préstamos en mora
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between text-xs font-medium text-slate-500">
            <span>CLIENTES</span>
            <Users className="h-4 w-4 text-[#D99B4E]" />
          </div>
          <p className="mt-3 text-2xl font-semibold text-slate-900 tabular-nums">
            {clients.length}
          </p>
          <p className="mt-1 text-xs text-slate-500">Registrados en sistema</p>
        </div>
      </div>

      {/* Recent Payments */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Pagos de hoy</h2>
            <p className="text-xs text-slate-500">Últimos movimientos registrados</p>
          </div>
          <Link href="/admin/pagos" className="text-xs font-medium text-[#0B2B48] hover:underline">
            Ver historial completo
          </Link>
        </div>

        {todayPayments.length === 0 ? (
          <p className="px-5 py-10 text-center text-sm text-slate-500">
            Sin pagos registrados el día de hoy.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500">
                <tr>
                  <th className="px-5 py-3">Folio</th>
                  <th className="px-5 py-3">Cliente</th>
                  <th className="px-5 py-3">Préstamo</th>
                  <th className="px-5 py-3 text-right">Monto</th>
                  <th className="px-5 py-3">Hora</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {todayPayments.slice(0, 8).map((p) => (
                  <tr key={p.id} className="hover:bg-slate-50/60">
                    <td className="px-5 py-3 font-mono text-xs text-slate-600">{p.paymentCode}</td>
                    <td className="px-5 py-3 font-medium text-slate-900">{p.clientName || "-"}</td>
                    <td className="px-5 py-3 font-mono text-xs text-slate-600">{p.loanCode || "-"}</td>
                    <td className="px-5 py-3 text-right font-medium text-emerald-700 tabular-nums">
                      {money(Number(p.amount) || 0)}
                    </td>
                    <td className="px-5 py-3 text-xs text-slate-500 tabular-nums">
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
