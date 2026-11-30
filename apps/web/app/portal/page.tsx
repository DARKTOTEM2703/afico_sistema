"use client";

import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { clientService } from "@/lib/services/client.service";
import { loanService } from "@/lib/services/loan.service";
import { paymentService, type ClientPaymentView } from "@/lib/services/payment.service";
import type { ClientResponse, LoanResponse } from "@/lib/types/api.types";
import { CheckCircle2, Clock, XCircle } from "lucide-react";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";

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
      <div role="status" className="flex min-h-screen items-center justify-center bg-background">
        <div className="h-6 w-6 animate-spin rounded-full border-2 border-primary border-t-transparent" />
      </div>
    );
  }

  if (error || !client) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-background p-6 text-foreground">
        <div role="alert" className="max-w-sm space-y-2 rounded-xl border border-border bg-card p-6 text-center">
          <p className="font-semibold text-foreground">No pudimos abrir tu portal</p>
          <p className="text-sm text-muted-foreground">{error}</p>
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
    <div className="min-h-screen bg-background text-foreground">
      <header className="border-b border-border bg-card">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-4 py-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-7 w-7 items-center justify-center rounded-md bg-primary text-xs font-bold text-primary-foreground">
              A
            </div>
            <span className="text-sm font-semibold text-foreground">AFICO Clientes</span>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden text-sm font-medium text-muted-foreground sm:inline">
              {client.fullName}
            </span>
            <AccessibilityToolbar />
          </div>
        </div>
      </header>

      <main id="main-content" className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        <div className="space-y-4 rounded-xl border border-border bg-card p-6 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-muted-foreground">SALDO PENDIENTE</span>
            {loan && (
              <span className="rounded-full bg-muted px-2.5 py-0.5 text-xs font-medium text-foreground">
                {loan.frequency === "DAILY" ? "Pago diario" : "Pago semanal"}
              </span>
            )}
          </div>
          <p className="text-4xl font-semibold text-foreground tabular-nums">
            ${remaining.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </p>

          {loan && (
            <div className="space-y-2 pt-2">
              <div
                role="progressbar"
                aria-valuenow={Math.round(pct)}
                aria-valuemin={0}
                aria-valuemax={100}
                aria-label="Progreso del préstamo"
                className="h-2.5 w-full overflow-hidden rounded-full bg-muted"
              >
                <div
                  className="h-full bg-emerald-500 transition-all"
                  style={{ width: `${pct}%` }}
                />
              </div>
              <div className="flex justify-between text-xs text-muted-foreground tabular-nums">
                <span>{pct.toFixed(0)}% pagado</span>
                <span>
                  ${paidAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })} / $
                  {totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                </span>
              </div>
            </div>
          )}
        </div>

        <div className="rounded-xl border border-border bg-card shadow-xs">
          <div className="border-b border-border px-6 py-4">
            <h2 className="text-sm font-semibold text-foreground">Historial de pagos</h2>
          </div>

          {payments.length === 0 ? (
            <p className="px-6 py-8 text-center text-sm text-muted-foreground">
              Aún no tienes pagos registrados.
            </p>
          ) : (
            <div className="divide-y divide-border">
              {payments.map((p) => (
                <div key={p.id} className="flex items-center justify-between px-6 py-3.5 text-sm">
                  <div>
                    <p className="font-medium text-foreground tabular-nums">
                      ${Number(p.amount).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {new Date(p.paymentDate).toLocaleDateString("es-MX")} · {p.paymentMethod}
                    </p>
                  </div>
                  {p.status === "COMPLETED" || p.status === "PAID" ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-medium text-emerald-500">
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      Pagado
                    </span>
                  ) : p.status === "PENDING" ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2.5 py-0.5 text-xs font-medium text-amber-500">
                      <Clock className="h-3.5 w-3.5" />
                      Pendiente
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-full bg-rose-500/15 px-2.5 py-0.5 text-xs font-medium text-rose-500">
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
    <Suspense fallback={<div className="min-h-screen bg-background" />}>
      <PortalContent />
    </Suspense>
  );
}
