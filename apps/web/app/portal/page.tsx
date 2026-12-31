"use client";

import { paymentNote } from "@/lib/payment-labels";
import { useQuery } from "@tanstack/react-query";
import { QRCodeSVG } from "qrcode.react";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { AccessPage } from "@/components/AccessPage";
import { AccessibilityToolbar } from "@/components/AccessibilityToolbar";
import { AficoLogo } from "@/components/AficoLogo";
import { Button } from "@/components/kit/controls";
import { Alert, DelinquencyBadge, QueryState } from "@/components/kit/feedback";
import { Card, Dialog } from "@/components/kit/layout";
import { PaymentBreakdown } from "@/components/loans/PaymentBreakdown";
import { FREQUENCY_LABELS, METHOD_LABELS, dateTime, day, money } from "@/lib/format";
import { MONEY_LABELS } from "@/lib/payment-labels";
import { ApiError } from "@/lib/services/api.service";
import { portalService } from "@/lib/services/portal.service";
import type { Loan, Payment } from "@/lib/types/api.types";

function LoanSummary({ loan }: { loan: Loan }) {
  const progress = loan.totalAmount > 0 ? Math.min(100, Math.floor((loan.paidAmount / loan.totalAmount) * 100)) : 0;
  return (
    <Card className="space-y-5 p-6">
      <div className="flex items-center justify-between gap-3">
        <h2 className="text-sm text-muted-foreground">Te falta pagar</h2>
        <DelinquencyBadge status={loan.paymentStatus} days={loan.daysOverdue} />
      </div>
      <p className="text-4xl font-semibold">{money(loan.totalDue)}</p>
      {loan.moratoryDue > 0 && <p className="text-sm">Incluye {money(loan.moratoryDue)} de interés moratorio.</p>}
      {loan.creditBalance > 0 && (
        <p className="text-sm">{MONEY_LABELS.credit} a tu favor: {money(loan.creditBalance)} (ya descontado).</p>
      )}
      <div className="space-y-2">
        <progress value={progress} max={100} aria-label="Avance del préstamo" className="loan-progress h-2.5 w-full" />
        <p className="flex justify-between text-sm text-muted-foreground">
          <span>{progress}% pagado</span>
          <span>{money(loan.paidAmount)} de {money(loan.totalAmount)}</span>
        </p>
      </div>
      <dl className="grid grid-cols-2 gap-4 border-t border-border pt-4 text-sm">
        <div>
          <dt className="text-muted-foreground">{loan.daysOverdue > 0 ? "Sin pagar desde" : "Próximo pago"}</dt>
          <dd className="font-medium">{day(loan.nextPaymentDate)}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Cuota {FREQUENCY_LABELS[loan.paymentFrequency]?.toLowerCase()}</dt>
          <dd className="font-medium">{money(loan.paymentAmount)}</dd>
        </div>
      </dl>
    </Card>
  );
}

function PaymentDetailDialog({ token, payment, onClose }: { token: string; payment: Payment; onClose: () => void }) {
  const detail = useQuery({
    queryKey: ["portal", token, payment.id],
    queryFn: () => portalService.paymentDetail(token, payment.id),
  });
  return (
    <Dialog title={`Pago ${payment.paymentCode}`} onClose={onClose}>
      <QueryState query={detail} loading="Cargando el detalle…">
        {(breakdown) => <PaymentBreakdown breakdown={breakdown} />}
      </QueryState>
    </Dialog>
  );
}

function Portal() {
  const token = useSearchParams().get("token");
  const [selected, setSelected] = useState<Payment | null>(null);
  const portal = useQuery({
    queryKey: ["portal", token],
    queryFn: () => portalService.load(token!),
    enabled: !!token,
  });

  if (!token) {
    return <AccessPage title="Enlace incompleto" subtitle="Abre el enlace tal como te lo enviaron o pide uno nuevo a tu cobrador." />;
  }
  if (portal.isPending) {
    return <div role="status" className="flex min-h-dvh items-center justify-center text-sm text-muted-foreground">Abriendo tu portal…</div>;
  }
  if (portal.isError) {
    const offline = portal.error instanceof ApiError && (portal.error.status === 0 || portal.error.status >= 500);
    return offline ? (
      <AccessPage title="No pudimos cargar tu información">
        <Alert>{portal.error.message}</Alert>
        <Button className="w-full" onClick={() => portal.refetch()} busy={portal.isFetching}>Reintentar</Button>
      </AccessPage>
    ) : (
      <AccessPage title="Este enlace ya no funciona" subtitle="Pudo vencer o ser reemplazado. Pide uno nuevo a tu cobrador o a la oficina." />
    );
  }

  const { client, loans, payments } = portal.data;
  const open = loans.filter((loan) => loan.totalDue > 0 && loan.status !== "ROLLED_OVER" && loan.status !== "CANCELLED");
  return (
    <div className="min-h-dvh bg-background text-foreground">
      <header className="border-b border-border bg-card">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-4 py-4">
          <AficoLogo size={28} subtitle="Clientes" />
          <AccessibilityToolbar />
        </div>
      </header>
      <main id="main-content" className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        <h1 className="text-2xl font-semibold tracking-tight">Hola, {client.fullName}</h1>
        {open.length === 0 ? (
          <Card className="p-6 text-sm">No tienes préstamos por pagar.</Card>
        ) : (
          open.map((loan) => <LoanSummary key={loan.id} loan={loan} />)
        )}
        <Card className="flex flex-col items-center gap-4 p-6 text-center sm:flex-row sm:text-left">
          <div className="rounded-lg bg-white p-3">
            <QRCodeSVG value={client.qrToken} size={148} title="Tu código QR de cliente" />
          </div>
          <div className="space-y-1">
            <h2 className="font-semibold">Tu código de cliente</h2>
            <p className="text-sm text-muted-foreground">
              Muéstralo a tu cobrador cada vez que pagues: comprueba que te visitó y que tu pago quedó registrado.
            </p>
          </div>
        </Card>
        <Card>
          <h2 className="border-b border-border px-6 py-4 font-semibold">Tus pagos</h2>
          {payments.length === 0 ? (
            <p className="px-6 py-8 text-center text-sm text-muted-foreground">Aún no tienes pagos registrados.</p>
          ) : (
            <ul className="divide-y divide-border">
              {payments.map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-4 px-6 py-3.5 text-sm">
                  <span>
                    <span className="block font-medium tabular-nums">{money(p.amount)}</span>
                    {paymentNote(p) && <span className="block text-xs font-medium">{paymentNote(p)}</span>}
                    <span className="text-xs text-muted-foreground">{dateTime(p.paymentDate)} · {METHOD_LABELS[p.paymentMethod] ?? p.paymentMethod}</span>
                  </span>
                  <span className="text-right text-xs text-muted-foreground">
                    <span className="block">Folio {p.paymentCode}</span>
                    <button type="button" className="min-h-8 underline underline-offset-4" onClick={() => setSelected(p)}>
                      Ver detalle
                    </button>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </Card>
        {selected && <PaymentDetailDialog token={token} payment={selected} onClose={() => setSelected(null)} />}
      </main>
    </div>
  );
}

export default function PortalPage() {
  return (
    <Suspense>
      <Portal />
    </Suspense>
  );
}
