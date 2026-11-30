"use client";

import { useEffect, useState } from "react";
import apiService from "@/lib/services/api.service";
import { Search, CheckCircle2, XCircle } from "lucide-react";

interface PaymentApi {
  id: number;
  paymentCode: string;
  amount: number;
  paymentMethod: string;
  paymentDate: string;
  clientName: string | null;
  loanCode: string | null;
  collectorName: string | null;
  gpsValidated: boolean | null;
  qrValidated: boolean | null;
  distanceMeters: number | null;
  status: string;
}

type Range = "today" | "7d" | "30d";

const RANGES: { key: Range; label: string; days: number }[] = [
  { key: "today", label: "Hoy", days: 0 },
  { key: "7d", label: "7 días", days: 7 },
  { key: "30d", label: "30 días", days: 30 },
];

function isoDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

export default function AdminPagosPage() {
  const [payments, setPayments] = useState<PaymentApi[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState("");
  const [range, setRange] = useState<Range>("today");

  useEffect(() => {
    setLoading(true);
    const days = RANGES.find((r) => r.key === range)?.days ?? 0;
    const to = new Date();
    const from = new Date();
    from.setDate(from.getDate() - days);

    apiService
      .get<PaymentApi[]>(`/payments?from=${isoDate(from)}&to=${isoDate(to)}&limit=500`)
      .then((rows) => setPayments(Array.isArray(rows) ? rows : []))
      .catch(() => setPayments([]))
      .finally(() => setLoading(false));
  }, [range]);

  const filtered = payments.filter((p) => {
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return (
      (p.clientName || "").toLowerCase().includes(q) ||
      p.paymentCode.toLowerCase().includes(q) ||
      (p.loanCode || "").toLowerCase().includes(q)
    );
  });

  const totalAmount = filtered.reduce((s, p) => s + (Number(p.amount) || 0), 0);
  const validatedCount = filtered.filter((p) => p.qrValidated && p.gpsValidated).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-foreground md:text-3xl">Pagos</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Historial con validación QR y geolocalización.
          </p>
        </div>

        <div role="group" aria-label="Filtro por periodo" className="inline-flex rounded-lg border border-border bg-card p-1">
          {RANGES.map((r) => (
            <button
              key={r.key}
              type="button"
              aria-pressed={range === r.key}
              onClick={() => setRange(r.key)}
              className={`rounded-md px-3.5 py-1.5 text-xs font-medium transition-colors ${
                range === r.key
                  ? "bg-primary text-primary-foreground"
                  : "text-muted-foreground hover:text-foreground"
              }`}
            >
              {r.label}
            </button>
          ))}
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-border bg-card px-5 py-4 shadow-xs">
          <p className="text-xs font-medium text-muted-foreground">PAGOS</p>
          <p className="mt-1 text-2xl font-semibold text-foreground tabular-nums">{filtered.length}</p>
        </div>
        <div className="rounded-xl border border-border bg-card px-5 py-4 shadow-xs">
          <p className="text-xs font-medium text-muted-foreground">MONTO TOTAL</p>
          <p className="mt-1 text-2xl font-semibold text-emerald-500 tabular-nums">
            ${totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </p>
        </div>
        <div className="rounded-xl border border-border bg-card px-5 py-4 shadow-xs">
          <p className="text-xs font-medium text-muted-foreground">VALIDADOS (QR + GPS)</p>
          <p className="mt-1 text-2xl font-semibold text-foreground tabular-nums">
            {validatedCount}{" "}
            <span className="text-sm font-normal text-muted-foreground">
              ({filtered.length > 0 ? Math.round((validatedCount / filtered.length) * 100) : 0}%)
            </span>
          </p>
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-border bg-card shadow-xs">
        <div className="border-b border-border p-4">
          <label htmlFor="payment-search" className="sr-only">
            Buscar pago por cliente, folio o préstamo
          </label>
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-muted-foreground" />
            <input
              id="payment-search"
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Buscar cliente, folio o préstamo..."
              className="w-full rounded-lg border border-input bg-background py-2 pr-3 pl-9 text-sm text-foreground placeholder:text-muted-foreground"
            />
          </div>
        </div>

        {loading ? (
          <div role="status" className="p-10 text-center text-sm text-muted-foreground">
            Cargando pagos...
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-muted-foreground">
            No se encontraron pagos en este rango.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs font-medium text-muted-foreground">
                <tr>
                  <th className="px-5 py-3">Folio</th>
                  <th className="px-5 py-3">Cliente</th>
                  <th className="px-5 py-3">Préstamo</th>
                  <th className="px-5 py-3">Cobrador</th>
                  <th className="px-5 py-3 text-right">Monto</th>
                  <th className="px-5 py-3">Validación</th>
                  <th className="px-5 py-3">Fecha</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {filtered.map((p) => (
                  <tr key={p.id} className="transition-colors hover:bg-muted/40">
                    <td className="px-5 py-3.5 font-mono text-xs text-muted-foreground">
                      {p.paymentCode}
                    </td>
                    <td className="px-5 py-3.5 font-medium text-foreground">
                      {p.clientName || "-"}
                    </td>
                    <td className="px-5 py-3.5 font-mono text-xs text-muted-foreground">
                      {p.loanCode || "-"}
                    </td>
                    <td className="px-5 py-3.5 text-muted-foreground">{p.collectorName || "-"}</td>
                    <td className="px-5 py-3.5 text-right font-medium text-emerald-500 tabular-nums">
                      ${Number(p.amount).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </td>
                    <td className="px-5 py-3.5">
                      <div className="flex items-center gap-2 text-xs">
                        <span
                          className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 font-medium ${
                            p.qrValidated
                              ? "bg-emerald-500/15 text-emerald-500"
                              : "bg-muted text-muted-foreground"
                          }`}
                        >
                          {p.qrValidated ? (
                            <CheckCircle2 className="h-3 w-3" />
                          ) : (
                            <XCircle className="h-3 w-3" />
                          )}
                          QR
                        </span>
                        <span
                          className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 font-medium ${
                            p.gpsValidated
                              ? "bg-emerald-500/15 text-emerald-500"
                              : "bg-muted text-muted-foreground"
                          }`}
                        >
                          {p.gpsValidated ? (
                            <CheckCircle2 className="h-3 w-3" />
                          ) : (
                            <XCircle className="h-3 w-3" />
                          )}
                          GPS
                        </span>
                      </div>
                    </td>
                    <td className="px-5 py-3.5 text-xs text-muted-foreground tabular-nums">
                      {new Date(p.paymentDate).toLocaleString("es-MX", {
                        dateStyle: "short",
                        timeStyle: "short",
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
