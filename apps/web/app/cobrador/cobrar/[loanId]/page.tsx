"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, CheckCircle2, QrCode } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { QrScanner } from "@/components/QrScanner";
import { Button, SelectField, TextField, buttonClass } from "@/components/kit/controls";
import { Alert, LoanBadge, QueryState } from "@/components/kit/feedback";
import { Card, PageHeader } from "@/components/kit/layout";
import { PaymentBreakdown } from "@/components/loans/PaymentBreakdown";
import { METHOD_LABELS, money } from "@/lib/format";
import { text } from "@/lib/forms";
import { currentPosition } from "@/lib/geolocation";
import { paymentAttempt } from "@/lib/payment-attempt";
import { MONEY_LABELS } from "@/lib/payment-labels";
import { ApiError } from "@/lib/services/api.service";
import { financeService } from "@/lib/services/finance.service";
import { loanService } from "@/lib/services/loan.service";
import { paymentService } from "@/lib/services/payment.service";
import type { Loan, NewPayment, PaymentReceipt } from "@/lib/types/api.types";

/** Sin respuesta o con error del servidor no se sabe si el pago quedó guardado. */
const isUncertain = (error: unknown) => error instanceof ApiError && (error.status === 0 || error.status >= 500);

function Receipt({ receipt, loanId, client, scanned }: { receipt: PaymentReceipt; loanId: string; client: string; scanned: boolean }) {
  const detail = useQuery({
    queryKey: ["payments", "detail", loanId, receipt.paymentId],
    queryFn: () => financeService.payment(loanId, receipt.paymentId),
  });
  return (
    <Card className="space-y-4 p-6 text-center">
      <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-600 dark:text-emerald-400" aria-hidden="true" />
      <div role="status">
        <h1 className="text-xl font-semibold">{receipt.duplicate ? "Este pago ya estaba registrado" : "Pago registrado"}</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          {client} · folio {receipt.paymentCode}
        </p>
      </div>
      <dl className="grid grid-cols-2 gap-3 rounded-lg bg-muted/60 p-4 text-sm">
        <div>
          <dt className="text-muted-foreground">{MONEY_LABELS.received}</dt>
          <dd className="text-lg font-semibold">{money(receipt.amount)}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">{MONEY_LABELS.pending}</dt>
          <dd className="text-lg font-semibold">{money(receipt.newBalance)}</dd>
        </div>
      </dl>
      {detail.data && <PaymentBreakdown breakdown={detail.data} withTotals={false} />}
      <div className="space-y-2 text-left">
        {receipt.loanStatus === "PAID" && <Alert tone="success">El préstamo quedó liquidado.</Alert>}
        {scanned && !receipt.qrValidated && (
          <Alert tone="warning">El código QR no corresponde a este cliente. El pago se guardó y la oficina lo revisará.</Alert>
        )}
        {receipt.warning && <Alert tone="warning">{receipt.warning}</Alert>}
      </div>
      <Link href="/cobrador/ruta" className={buttonClass("primary", "min-h-12 w-full")}>
        Volver a mi ruta
      </Link>
    </Card>
  );
}

function CollectForm({ loan }: { loan: Loan }) {
  const queryClient = useQueryClient();
  const [pending, setPending] = useState(() => paymentAttempt.pending(loan.id));
  const suggested = Math.min(Number((loan.paymentAmount + loan.moratoryDue).toFixed(2)), loan.totalDue);
  const [amount, setAmount] = useState(String(suggested));
  const [qrCode, setQrCode] = useState<string>();
  const [scanning, setScanning] = useState(false);

  const register = useMutation({
    // Sin señal también debe ejecutarse: aquí se guarda el intento en el teléfono antes de enviarlo
    networkMode: "always",
    mutationFn: async (payment: NewPayment) => {
      paymentAttempt.save(payment);
      try {
        const receipt = await paymentService.register(payment);
        paymentAttempt.clear(loan.id);
        return receipt;
      } catch (error) {
        if (isUncertain(error)) setPending(payment);
        else {
          paymentAttempt.clear(loan.id);
          setPending(null);
        }
        throw error;
      }
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["loans"] });
      void queryClient.invalidateQueries({ queryKey: ["payments"] });
    },
  });

  // El desglose se muestra antes de confirmar; nada se guarda hasta "Confirmar pago"
  const [confirming, setConfirming] = useState<NewPayment | null>(null);
  const preview = useMutation({ networkMode: "always", mutationFn: (value: number) => financeService.preview(loan.id, value) });
  const [locating, setLocating] = useState(false);
  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setLocating(true);
    const position = await currentPosition(8_000);
    setLocating(false);
    preview.mutate(Number(amount));
    setConfirming({
      loanId: loan.id,
      amount: Number(amount),
      paymentMethod: text(data, "paymentMethod") ?? "EFECTIVO",
      temporaryId: crypto.randomUUID(),
      collectorLatitude: position?.latitude,
      collectorLongitude: position?.longitude,
      qrCode,
      notes: text(data, "notes"),
    });
  };

  if (register.data) {
    return <Receipt receipt={register.data} loanId={loan.id} client={loan.clientName} scanned={!!register.variables?.qrCode} />;
  }

  if (pending) {
    return (
      <Card className="space-y-4 p-6">
        <h1 className="text-xl font-semibold">Pago sin confirmar</h1>
        <p className="text-sm">
          Enviamos un pago de <strong>{money(pending.amount)}</strong> de {loan.clientName}, pero no llegó la respuesta.
          Reintenta cuando tengas señal: si ya se había guardado, no se cobrará dos veces.
        </p>
        {register.isError && <Alert>{register.error.message}</Alert>}
        <Button className="min-h-12 w-full" busy={register.isPending} onClick={() => register.mutate(pending)}>
          Reintentar
        </Button>
      </Card>
    );
  }

  if (!(loan.totalDue > 0)) return <Alert tone="success">{loan.clientName} ya no tiene saldo en {loan.loanCode}.</Alert>;

  if (confirming) {
    // Sin señal no hay desglose, pero el cobro no se detiene; un rechazo del servidor sí lo detiene
    const rejected = preview.isError && !isUncertain(preview.error);
    return (
      <Card className="space-y-4 p-6">
        <h1 className="text-xl font-semibold">Revisa el pago de {money(confirming.amount)}</h1>
        {register.isError && <Alert>{register.error.message}</Alert>}
        {preview.isPending && <p role="status" className="text-sm text-muted-foreground">Calculando el desglose…</p>}
        {preview.data && <PaymentBreakdown breakdown={preview.data} />}
        {preview.data?.ahead && (
          <Alert tone="warning">
            Este pago cubre {money(preview.data.ahead.interest)} de interés que todavía no se genera. Con «Liquidar hoy», en
            la oficina, el préstamo se cierra con {money(preview.data.ahead.payoffAmount)}: se ahorran{" "}
            {money(preview.data.ahead.payoffSavings)}.
          </Alert>
        )}
        {preview.isError && !rejected && loan.interestMethod === "AMORTIZED" && confirming.amount >= loan.totalDue && (
          <Alert tone="warning">
            Este pago cubre todo el préstamo, también interés que todavía no se genera. Con «Liquidar hoy», en la oficina,
            se paga menos.
          </Alert>
        )}
        {preview.isError && (
          <Alert tone={rejected ? "error" : "warning"}>
            {rejected ? preview.error.message : "No se pudo calcular el desglose. Puedes registrar el pago y revisarlo después."}
          </Alert>
        )}
        <Button
          className="min-h-12 w-full text-base"
          busy={register.isPending}
          disabled={preview.isPending || rejected}
          onClick={() => register.mutate(confirming)}
        >
          Confirmar pago
        </Button>
        <Button variant="outline" className="w-full" disabled={register.isPending} onClick={() => { setConfirming(null); register.reset(); }}>
          Corregir
        </Button>
      </Card>
    );
  }

  const busy = locating;
  return (
    <div className="space-y-6">
      <PageHeader title={loan.clientName} subtitle={`${loan.loanCode} · saldo ${money(loan.balance)}`}>
        <LoanBadge loan={loan} />
      </PageHeader>
      <Card className="p-5">
        <form onSubmit={handleSubmit} className="space-y-5">
          {register.isError && <Alert>{register.error.message}</Alert>}
          <TextField
            id="amount"
            label="Monto recibido"
            hint={`Cuota de ${money(loan.paymentAmount)}. Máximo: ${money(loan.totalDue)}${
              loan.moratoryDue > 0 ? ` (incluye ${money(loan.moratoryDue)} de interés moratorio)` : ""
            }.`}
            type="number"
            inputMode="decimal"
            required
            min={0.01}
            max={loan.totalDue}
            step="0.01"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
          />
          <SelectField id="paymentMethod" label="Forma de pago" required defaultValue="EFECTIVO">
            {Object.entries(METHOD_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </SelectField>
          <div className="space-y-3">
            <p className="text-sm font-medium">Código QR del cliente</p>
            {qrCode ? (
              <Alert tone="success">
                Código leído.{" "}
                <button type="button" className="underline underline-offset-4" onClick={() => setQrCode(undefined)}>Leer otra vez</button>
              </Alert>
            ) : scanning ? (
              <>
                <QrScanner onScan={(code) => { setQrCode(code); setScanning(false); }} />
                <Button variant="outline" className="w-full" onClick={() => setScanning(false)}>Continuar sin QR</Button>
              </>
            ) : (
              <>
                <Button variant="outline" className="min-h-12 w-full" onClick={() => setScanning(true)}>
                  <QrCode className="h-4 w-4" aria-hidden="true" />
                  Escanear código
                </Button>
                <p className="text-xs text-muted-foreground">El cliente lo tiene en su portal. Sin él, el pago queda sin verificar.</p>
              </>
            )}
          </div>
          <TextField id="notes" label="Notas" maxLength={500} autoComplete="off" />
          <Button type="submit" busy={busy} className="min-h-12 w-full text-base">
            {busy ? "Preparando…" : `Registrar ${Number(amount) > 0 ? money(Number(amount)) : "pago"}`}
          </Button>
        </form>
      </Card>
    </div>
  );
}

export default function CollectPage() {
  const { loanId } = useParams<{ loanId: string }>();
  const loan = useQuery({ queryKey: ["loans", loanId], queryFn: () => loanService.get(loanId), refetchOnWindowFocus: false });
  return (
    <div className="mx-auto max-w-lg space-y-4">
      <Link href="/cobrador/ruta" className="inline-flex min-h-10 items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Ruta del día
      </Link>
      <QueryState query={loan} loading="Cargando el préstamo…">
        {(l) => <CollectForm key={l.id} loan={l} />}
      </QueryState>
    </div>
  );
}
