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
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Pagos</h1>
          <p className="text-sm text-slate-500">Historial con validación QR y geolocalización.</p>
        </div>

        <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1">
          {RANGES.map((r) => (
            <button
              key={r.key}
              type="button"
              onClick={() => setRange(r.key)}
              className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                range === r.key
                  ? "bg-[#0B2B48] text-white"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              {r.label}
            </button>
          ))}
        </div>
      </div>

      {/* Summary Bar */}
      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white px-5 py-4">
          <p className="text-xs font-medium text-slate-500">PAGOS</p>
          <p className="mt-1 text-2xl font-semibold text-slate-900 tabular-nums">{filtered.length}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white px-5 py-4">
          <p className="text-xs font-medium text-slate-500">MONTO TOTAL</p>
          <p className="mt-1 text-2xl font-semibold text-emerald-700 tabular-nums">
            ${totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white px-5 py-4">
          <p className="text-xs font-medium text-slate-500">VALIDADOS (QR + GPS)</p>
          <p className="mt-1 text-2xl font-semibold text-slate-900 tabular-nums">
            {validatedCount}{" "}
            <span className="text-sm font-normal text-slate-500">
              ({filtered.length > 0 ? Math.round((validatedCount / filtered.length) * 100) : 0}%)
            </span>
          </p>
        </div>
      </div>

      {/* Search + Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
        <div className="border-b border-slate-200 p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Buscar cliente, folio o préstamo..."
              className="w-full rounded-lg border border-slate-200 bg-slate-50 py-2 pr-3 pl-9 text-sm text-slate-900 placeholder:text-slate-400 focus:border-[#0B2B48] focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        {loading ? (
          <div className="p-10 text-center text-sm text-slate-500">Cargando pagos...</div>
        ) : filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            No se encontraron pagos en este rango.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500">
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
              <tbody className="divide-y divide-slate-100">
                {filtered.map((p) => (
                  <tr key={p.id} className="hover:bg-slate-50/60">
                    <td className="px-5 py-3 font-mono text-xs text-slate-600">{p.paymentCode}</td>
                    <td className="px-5 py-3 font-medium text-slate-900">{p.clientName || "-"}</td>
                    <td className="px-5 py-3 font-mono text-xs text-slate-600">{p.loanCode || "-"}</td>
                    <td className="px-5 py-3 text-slate-600">{p.collectorName || "-"}</td>
                    <td className="px-5 py-3 text-right font-medium text-emerald-700 tabular-nums">
                      ${Number(p.amount).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </td>
                    <td className="px-5 py-3">
                      <div className="flex items-center gap-2 text-xs">
                        <span
                          className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 font-medium ${
                            p.qrValidated
                              ? "bg-emerald-50 text-emerald-700"
                              : "bg-slate-100 text-slate-500"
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
                              ? "bg-emerald-50 text-emerald-700"
                              : "bg-slate-100 text-slate-500"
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
                    <td className="px-5 py-3 text-xs text-slate-500 tabular-nums">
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
