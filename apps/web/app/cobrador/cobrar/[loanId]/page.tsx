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
import { METHOD_LABELS, money } from "@/lib/format";
import { text } from "@/lib/forms";
import { currentPosition } from "@/lib/geolocation";
import { paymentAttempt } from "@/lib/payment-attempt";
import { ApiError } from "@/lib/services/api.service";
import { loanService } from "@/lib/services/loan.service";
import { paymentService } from "@/lib/services/payment.service";
import type { Loan, NewPayment, PaymentReceipt } from "@/lib/types/api.types";

/** Sin respuesta o con error del servidor no se sabe si el pago quedó guardado. */
const isUncertain = (error: unknown) => error instanceof ApiError && (error.status === 0 || error.status >= 500);

function Receipt({ receipt, client, scanned }: { receipt: PaymentReceipt; client: string; scanned: boolean }) {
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
          <dt className="text-muted-foreground">Recibido</dt>
          <dd className="text-lg font-semibold">{money(receipt.amount)}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Saldo restante</dt>
          <dd className="text-lg font-semibold">{money(receipt.newBalance)}</dd>
        </div>
      </dl>
      <div className="space-y-2 text-left">
        {receipt.newBalance === 0 && <Alert tone="success">El préstamo quedó liquidado.</Alert>}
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
  const suggested = Math.min(loan.paymentAmount, loan.balance);
  const [amount, setAmount] = useState(String(suggested));
  const [qrCode, setQrCode] = useState<string>();
  const [scanning, setScanning] = useState(false);

  const register = useMutation({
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

  const [locating, setLocating] = useState(false);
  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setLocating(true);
    const position = await currentPosition(8_000);
    setLocating(false);
    register.mutate({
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
    return <Receipt receipt={register.data} client={loan.clientName} scanned={!!register.variables?.qrCode} />;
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

  if (!(loan.balance > 0)) return <Alert tone="success">{loan.clientName} ya no tiene saldo en {loan.loanCode}.</Alert>;

  const busy = locating || register.isPending;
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
            hint={`Cuota de ${money(loan.paymentAmount)}. Máximo: ${money(loan.balance)}.`}
            type="number"
            inputMode="decimal"
            required
            min={0.01}
            max={loan.balance}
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
            {busy ? "Registrando…" : `Registrar ${Number(amount) > 0 ? money(Number(amount)) : "pago"}`}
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
