"use client";

import { useEffect, useState } from "react";
import apiService from "@/lib/services/api.service";
import { Search } from "lucide-react";

interface LoanItem {
  id: string | number;
  loanCode?: string;
  clientId?: string | number;
  amount?: number;
  totalAmount?: number;
  paidAmount?: number;
  balance?: number;
  paymentFrequency?: string;
  status: string;
  dueDate?: string;
}

const STATUS_FILTERS = ["ALL", "ACTIVE", "OVERDUE", "PAID"] as const;

function money(v?: number) {
  return `$${(Number(v) || 0).toLocaleString("es-MX", { minimumFractionDigits: 2 })}`;
}

export default function AdminPrestamosPage() {
  const [loans, setLoans] = useState<LoanItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState<(typeof STATUS_FILTERS)[number]>("ALL");
  const [search, setSearch] = useState("");

  useEffect(() => {
    apiService
      .get<LoanItem[]>("/loans")
      .then((rows) => setLoans(Array.isArray(rows) ? rows : []))
      .catch(() => setLoans([]))
      .finally(() => setLoading(false));
  }, []);

  const filtered = loans.filter((l) => {
    if (statusFilter !== "ALL" && l.status !== statusFilter) return false;
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return (l.loanCode || String(l.id)).toLowerCase().includes(q);
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-foreground md:text-3xl">
            Préstamos
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Cartera de créditos activos, vencidos y liquidados.
          </p>
        </div>

        <div role="group" aria-label="Filtrar por estado" className="inline-flex rounded-lg border border-border bg-card p-1">
          {STATUS_FILTERS.map((s) => (
            <button
              key={s}
              type="button"
              aria-pressed={statusFilter === s}
              onClick={() => setStatusFilter(s)}
              className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                statusFilter === s
                  ? "bg-primary text-primary-foreground"
                  : "text-muted-foreground hover:text-foreground"
              }`}
            >
              {s === "ALL" ? "Todos" : s === "ACTIVE" ? "Activos" : s === "OVERDUE" ? "Vencidos" : "Pagados"}
            </button>
          ))}
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-border bg-card shadow-xs">
        <div className="border-b border-border p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-muted-foreground" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Buscar por código de préstamo..."
              className="w-full rounded-lg border border-input bg-background py-2 pr-3 pl-9 text-sm text-foreground placeholder:text-muted-foreground"
            />
          </div>
        </div>

        {loading ? (
          <div role="status" className="p-10 text-center text-sm text-muted-foreground">
            Cargando préstamos...
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-muted-foreground">
            No hay préstamos en esta vista.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs font-medium text-muted-foreground">
                <tr>
                  <th className="px-5 py-3">Código</th>
                  <th className="px-5 py-3">Frecuencia</th>
                  <th className="px-5 py-3 text-right">Capital</th>
                  <th className="px-5 py-3 text-right">Total</th>
                  <th className="px-5 py-3 text-right">Pagado</th>
                  <th className="px-5 py-3 text-right">Saldo</th>
                  <th className="px-5 py-3">Estado</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {filtered.map((l) => (
                  <tr key={l.id} className="hover:bg-muted/40">
                    <td className="px-5 py-3.5 font-mono text-xs font-medium text-foreground">
                      {l.loanCode || `#${l.id}`}
                    </td>
                    <td className="px-5 py-3.5 text-muted-foreground">
                      {l.paymentFrequency === "DAILY" ? "Diario" : "Semanal"}
                    </td>
                    <td className="px-5 py-3.5 text-right text-muted-foreground tabular-nums">
                      {money(l.amount)}
                    </td>
                    <td className="px-5 py-3.5 text-right text-foreground tabular-nums">
                      {money(l.totalAmount)}
                    </td>
                    <td className="px-5 py-3.5 text-right text-emerald-500 tabular-nums">
                      {money(l.paidAmount)}
                    </td>
                    <td className="px-5 py-3.5 text-right font-semibold text-foreground tabular-nums">
                      {money(l.balance)}
                    </td>
                    <td className="px-5 py-3.5">
                      <span
                        className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                          l.status === "PAID"
                            ? "bg-emerald-500/15 text-emerald-500"
                            : l.status === "OVERDUE"
                            ? "bg-rose-500/15 text-rose-500"
                            : "bg-amber-500/15 text-amber-500"
                        }`}
                      >
                        {l.status}
                      </span>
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
