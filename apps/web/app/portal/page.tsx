"use client";

import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { clientService } from "@/lib/services/client.service";
import { loanService } from "@/lib/services/loan.service";
import { paymentService, type ClientPaymentView } from "@/lib/services/payment.service";
import type { ClientResponse, LoanResponse } from "@/lib/types/api.types";
import { CheckCircle2, Clock, XCircle } from "lucide-react";

function PortalContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token");

  const [client, setClient] = useState<ClientResponse | null>(null);
  const [loans, setLoans] = useState<LoanResponse[]>([]);
  const [payments, setPayments] = useState<ClientPaymentView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!token) {
      setError("Enlace de acceso incompleto.");
      setLoading(false);
      return;
    }

    Promise.all([
      clientService.getClientByMagicLink(token),
      loanService.getLoansByMagicLink(token),
      paymentService.getPaymentsByMagicLink(token).catch(() => []),
    ])
      .then(([c, l, p]) => {
        setClient(c);
        setLoans(l || []);
        setPayments(p || []);
      })
      .catch(() => setError("Enlace inválido o no encontrado."))
      .finally(() => setLoading(false));
  }, [token]);

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#F8FAFC]">
        <div className="h-6 w-6 animate-spin rounded-full border-2 border-[#0B2B48] border-t-transparent" />
      </div>
    );
  }

  if (error || !client) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#F8FAFC] p-6">
        <div className="max-w-sm rounded-xl border border-slate-200 bg-white p-6 text-center space-y-2">
          <p className="font-semibold text-slate-900">No pudimos abrir tu portal</p>
          <p className="text-sm text-slate-500">{error}</p>
        </div>
      </div>
    );
  }

  const loan = loans.find((l) => l.status === "ACTIVE") ?? loans[0] ?? null;
  const totalAmount = loan?.totalAmount ?? loan?.principalAmount ?? 0;
  const remaining = loan?.remainingBalance ?? 0;
  const paidAmount = loan?.paidAmount ?? Math.max(0, totalAmount - remaining);
  const pct = totalAmount > 0 ? Math.min(100, Math.max(0, (paidAmount / totalAmount) * 100)) : 0;

  return (
    <div className="min-h-screen bg-[#F8FAFC]">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-4 py-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-7 w-7 items-center justify-center rounded-md bg-[#0B2B48] text-xs font-bold text-[#D99B4E]">
              A
            </div>
            <span className="text-sm font-semibold text-[#0B2B48]">AFICO Clientes</span>
          </div>
          <span className="text-sm font-medium text-slate-600">{client.fullName}</span>
        </div>
      </header>

      <main className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        {/* Balance Card */}
        <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-4">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-500">SALDO PENDIENTE</span>
            {loan && (
              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">
                {loan.frequency === "DAILY" ? "Pago diario" : "Pago semanal"}
              </span>
            )}
          </div>
          <p className="text-4xl font-semibold text-[#0B2B48] tabular-nums">
            ${remaining.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </p>

          {loan && (
            <div className="space-y-2 pt-2">
              <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full bg-emerald-600 transition-all"
                  style={{ width: `${pct}%` }}
                />
              </div>
              <div className="flex justify-between text-xs text-slate-500 tabular-nums">
                <span>{pct.toFixed(0)}% pagado</span>
                <span>
                  ${paidAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })} / $
                  {totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                </span>
              </div>
            </div>
          )}
        </div>

        {/* Payments List */}
        <div className="rounded-xl border border-slate-200 bg-white">
          <div className="border-b border-slate-200 px-6 py-4">
            <h2 className="text-sm font-semibold text-slate-900">Historial de pagos</h2>
          </div>

          {payments.length === 0 ? (
            <p className="px-6 py-8 text-center text-sm text-slate-500">
              Aún no tienes pagos registrados.
            </p>
          ) : (
            <div className="divide-y divide-slate-100">
              {payments.map((p) => (
                <div key={p.id} className="flex items-center justify-between px-6 py-3.5 text-sm">
                  <div>
                    <p className="font-medium text-slate-900 tabular-nums">
                      ${Number(p.amount).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </p>
                    <p className="text-xs text-slate-500">
                      {new Date(p.paymentDate).toLocaleDateString("es-MX")} · {p.paymentMethod}
                    </p>
                  </div>
                  {p.status === "COMPLETED" || p.status === "PAID" ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      Pagado
                    </span>
                  ) : p.status === "PENDING" ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-medium text-amber-700">
                      <Clock className="h-3.5 w-3.5" />
                      Pendiente
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2.5 py-0.5 text-xs font-medium text-rose-700">
                      <XCircle className="h-3.5 w-3.5" />
                      {p.status}
                    </span>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      </main>
    </div>
  );
}

export default function PortalPage() {
  return (
    <Suspense fallback={<div className="min-h-screen bg-[#F8FAFC]" />}>
      <PortalContent />
    </Suspense>
  );
}
