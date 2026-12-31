"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert, Badge, QueryState, type Tone } from "@/components/kit/feedback";
import { Card, Dialog } from "@/components/kit/layout";
import { PaymentBreakdown, RATE_PERIOD, ROUNDING } from "@/components/loans/PaymentBreakdown";
import { dateTime, day, money } from "@/lib/format";
import { text } from "@/lib/forms";
import { useAuth } from "@/lib/hooks/useAuth";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { CASH_SOURCE_LABELS, MONEY_LABELS } from "@/lib/payment-labels";
import { financeService } from "@/lib/services/finance.service";
import type {
  Adjustment,
  AdjustmentInput,
  AdjustmentType,
  CashSource,
  LoanFinance,
  MoratoryTermsInput,
  Payment,
  RatePeriod,
  Rounding,
  TermsChange,
} from "@/lib/types/api.types";

const STATUS: Record<Adjustment["status"], [Tone, string]> = {
  REQUESTED: ["warning", "Por autorizar"],
  AUTHORIZED: ["warning", "Por registrar comprobante"],
  EXECUTED: ["good", "Conciliada"],
  REJECTED: ["neutral", "Rechazada"],
};

/** Cualquier cambio de dinero refresca préstamo, cuotas y pagos. */
function useRefresh() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ["loans"] }),
      queryClient.invalidateQueries({ queryKey: ["payments"] }),
    ]);
}

const ADJUSTMENT: Record<AdjustmentType, [title: string, row: string]> = {
  PAYMENT_REFUND: ["Solicitar reembolso", "Reembolso de un pago"],
  ADVANCE_RETURN: [`Devolver ${MONEY_LABELS.credit.toLowerCase()}`, `Devolución de ${MONEY_LABELS.credit.toLowerCase()}`],
  MORATORY_WAIVER: ["Condonar interés moratorio", "Condonación de mora"],
};

function RefundDialog({ loanId, type, paymentId, max, onClose }: { loanId: string; type: AdjustmentType; paymentId?: number; max: number; onClose: () => void }) {
  const refresh = useRefresh();
  const [input, setInput] = useState<AdjustmentInput | null>(null);
  const effect = useMutation({ mutationFn: (value: AdjustmentInput) => financeService.effect(loanId, value) });
  const request = useMutation({
    mutationFn: (value: AdjustmentInput) => financeService.request(loanId, value),
    onSuccess: async () => {
      await refresh();
      onClose();
    },
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const value: AdjustmentInput = {
      type,
      paymentId,
      amount: Number(data.get("amount")),
      reason: text(data, "reason") ?? "",
    };
    setInput(value);
    effect.mutate(value);
  };
  return (
    <Dialog title={ADJUSTMENT[type][0]} onClose={onClose}>
      <div className="space-y-4 text-sm">
        <form onSubmit={handleSubmit} onChange={() => { setInput(null); effect.reset(); }} className="space-y-4">
          <TextField id="amount" label="Importe" type="number" inputMode="decimal" required min={0.01} max={max} step="0.01" />
          <TextField id="reason" label="Motivo" required maxLength={500} />
          <Button type="submit" variant="outline" busy={effect.isPending} className="w-full">Ver qué cambia</Button>
        </form>
        {effect.isError && <Alert>{effect.error.message}</Alert>}
        {request.isError && <Alert>{request.error.message}</Alert>}
        {input && effect.data && (
          <div className="space-y-3">
            <p>
              {MONEY_LABELS.pending}: {money(effect.data.balanceBefore)} → <strong>{money(effect.data.balanceAfter)}</strong>
              <br />
              {MONEY_LABELS.credit}: {money(effect.data.creditBefore)} → <strong>{money(effect.data.creditAfter)}</strong>
              <br />
              Interés moratorio: {money(effect.data.moratoryBefore)} → <strong>{money(effect.data.moratoryAfter)}</strong>
              {effect.data.reopenedInstallments.length > 0 && (
                <>
                  <br />
                  Cuotas que vuelven a quedar pendientes: {effect.data.reopenedInstallments.join(", ")}
                </>
              )}
            </p>
            <Alert tone="warning">No se mueve dinero: queda pendiente de que otra persona la autorice.</Alert>
            <Button className="w-full" busy={request.isPending} onClick={() => request.mutate(input)}>Enviar a autorización</Button>
          </div>
        )}
      </div>
    </Dialog>
  );
}

export function PaymentDetailDialog({ loanId, payment, onClose }: { loanId: string; payment: Payment; onClose: () => void }) {
  const { user } = useAuth();
  const [refunding, setRefunding] = useState(false);
  const detail = useQuery({
    queryKey: ["payments", "detail", loanId, payment.id],
    queryFn: () => financeService.payment(loanId, payment.id),
  });
  if (refunding && detail.data) {
    const max = detail.data.received - detail.data.refunded;
    return <RefundDialog loanId={loanId} type="PAYMENT_REFUND" paymentId={payment.id} max={max} onClose={onClose} />;
  }
  return (
    <Dialog title={`Pago ${payment.paymentCode}`} onClose={onClose}>
      <QueryState query={detail} loading="Cargando el detalle…">
        {(b) => (
          <div className="space-y-4">
            <PaymentBreakdown breakdown={b} />
            {user && user.role !== "COBRADOR" && b.status === "COMPLETED" && (
              <Button variant="outline" className="w-full" onClick={() => setRefunding(true)}>Solicitar reembolso</Button>
            )}
          </div>
        )}
      </QueryState>
    </Dialog>
  );
}

function TermsDialog({ loanId, finance, onClose }: { loanId: string; finance: LoanFinance; onClose: () => void }) {
  const refresh = useRefresh();
  const { date: today } = useBusinessDate();
  const [retroactive, setRetroactive] = useState(false);
  const save = useMutation({
    mutationFn: (terms: MoratoryTermsInput) => financeService.saveTerms(loanId, terms),
    onSuccess: async () => {
      await refresh();
      onClose();
    },
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const number = (name: string) => (text(data, name) === undefined ? null : Number(text(data, name)));
    save.mutate({
      rate: number("rate"),
      ratePeriod: (text(data, "ratePeriod") as RatePeriod) ?? null,
      dayBasis: number("dayBasis"),
      rounding: (text(data, "rounding") as Rounding) ?? null,
      accrualStart: text(data, "accrualStart") ?? null,
      contractReference: text(data, "contractReference") ?? null,
      effectiveFrom: text(data, "effectiveFrom") ?? null,
      retroactive,
      reason: text(data, "reason") ?? null,
    });
  };
  const terms = finance.terms;
  return (
    <Dialog title="Interés moratorio según el contrato" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4 text-sm">
        <p className="text-muted-foreground">Copia los datos del contrato. Si falta alguno, guarda lo que tengas: no se cobrará mora.</p>
        <TextField id="contractReference" label="Referencia del contrato" defaultValue={terms.contractReference ?? ""} maxLength={200} />
        <TextField id="rate" label="Tasa moratoria (%)" type="number" min={0} max={999.999999} step="any" defaultValue={terms.rate ?? ""} />
        <SelectField id="ratePeriod" label="Tipo de tasa" defaultValue={terms.ratePeriod ?? ""}>
          <option value="">Sin dato</option>
          {Object.entries(RATE_PERIOD).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </SelectField>
        <SelectField id="dayBasis" label="Base de días" hint="Anual: 360 o 365. Mensual: 30. Diaria: sin base." defaultValue={terms.dayBasis ?? ""}>
          <option value="">Sin dato</option>
          <option value="360">360</option>
          <option value="365">365</option>
          <option value="30">30</option>
        </SelectField>
        <SelectField id="rounding" label="Redondeo" defaultValue={terms.rounding ?? ""}>
          <option value="">Sin dato</option>
          {Object.entries(ROUNDING).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </SelectField>
        <TextField id="accrualStart" label="Cobrar mora desde" hint="Dato del contrato." type="date" defaultValue={terms.accrualStart ?? today} />
        <TextField id="effectiveFrom" label="Estas condiciones rigen desde" hint="Los días anteriores se calculan con las que regían entonces." type="date" min={retroactive ? undefined : today} defaultValue={today} />
        <label className="flex min-h-10 items-center gap-2">
          <input type="checkbox" checked={retroactive} onChange={(e) => setRetroactive(e.target.checked)} />
          Corregir hacia atrás (la autoriza otra persona)
        </label>
        <TextField id="reason" label="Motivo" hint="Obligatorio si reduce lo que se debe o corrige hacia atrás." maxLength={500} />
        {save.isError && <Alert>{save.error.message}</Alert>}
        <Button type="submit" busy={save.isPending} className="w-full">Guardar condiciones</Button>
      </form>
    </Dialog>
  );
}

function AdjustmentRow({ loanId, item }: { loanId: string; item: Adjustment }) {
  const { user } = useAuth();
  const refresh = useRefresh();
  const approver = user?.role === "ADMIN" || user?.role === "GERENTE";
  const act = useMutation({
    mutationFn: (action: () => Promise<Adjustment>) => action(),
    onSuccess: refresh,
  });
  const [tone, label] = STATUS[item.status];
  const needsSource = item.type === "PAYMENT_REFUND";
  const authorize = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const source = text(new FormData(event.currentTarget), `source-${item.id}`) as CashSource | undefined;
    act.mutate(() => financeService.authorize(loanId, item.id, source));
  };
  const execute = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const reference = text(new FormData(event.currentTarget), `reference-${item.id}`) ?? "";
    act.mutate(() => financeService.execute(loanId, item.id, reference));
  };
  return (
    <div className="space-y-2 border-t border-border pt-3 text-sm">
      <div className="flex items-center justify-between gap-3">
        <span className="font-medium tabular-nums">
          {money(item.amount)} · {ADJUSTMENT[item.type][1]}
        </span>
        <Badge tone={tone}>{label}</Badge>
      </div>
      <p className="text-xs text-muted-foreground">
        {item.reason} · pidió {item.requestedBy} el {dateTime(item.requestedAt)}
        {item.authorizedBy && ` · autorizó ${item.authorizedBy}`}
        {item.cashDeliveredBy && ` · entrega el dinero: ${CASH_SOURCE_LABELS[item.cashDeliveredBy]}`}
        {item.executedBy && ` · registró ${item.executedBy}, comprobante ${item.reference}`}
      </p>
      {act.isError && <Alert>{act.error.message}</Alert>}
      {approver && item.status === "REQUESTED" && !item.mine && (
        <form onSubmit={authorize} className="space-y-2">
          {needsSource && (
            <SelectField id={`source-${item.id}`} label="¿Quién entrega el dinero?" required defaultValue="">
              <option value="" disabled>Elige una opción</option>
              {Object.entries(CASH_SOURCE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </SelectField>
          )}
          <Button type="submit" variant="outline" busy={act.isPending}>Autorizar</Button>
        </form>
      )}
      {approver && (item.status === "REQUESTED" || item.status === "AUTHORIZED") && (
        <Button variant="outline" className={item.status === "REQUESTED" && !item.mine ? "" : "ml-2"} busy={act.isPending} onClick={() => act.mutate(() => financeService.reject(loanId, item.id))}>
          Rechazar
        </Button>
      )}
      {item.status === "AUTHORIZED" && (
        <form onSubmit={execute} className="space-y-2">
          <TextField id={`reference-${item.id}`} label={item.type === "MORATORY_WAIVER" ? "Referencia de la condonación" : "Comprobante de la devolución ya hecha"} required maxLength={200} />
          <Button type="submit" busy={act.isPending}>{item.type === "MORATORY_WAIVER" ? "Aplicar condonación" : "Registrar devolución"}</Button>
        </form>
      )}
    </div>
  );
}

/** Un cambio que reduce la mora o corrige hacia atrás no rige hasta que otra persona lo autoriza. */
function PendingTerms({ loanId, change }: { loanId: string; change: TermsChange }) {
  const { user } = useAuth();
  const refresh = useRefresh();
  const approver = user?.role === "ADMIN" || user?.role === "GERENTE";
  const decide = useMutation({
    mutationFn: (decision: "authorize" | "reject") => financeService.decideTerms(loanId, change.id, decision),
    onSuccess: refresh,
  });
  return (
    <div role="group" aria-label="Cambio de mora por autorizar" className="space-y-2 rounded-lg border border-border p-3">
      <div className="flex items-center justify-between gap-3">
        <span className="font-medium">Cambio de condiciones: tasa {change.rate ?? "sin dato"}%</span>
        <Badge tone="warning">Por autorizar</Badge>
      </div>
      <p className="text-xs text-muted-foreground">
        Rige desde {day(change.effectiveFrom)}{change.retroactive ? " (corrección hacia atrás)" : ""}. Mora por cobrar:{" "}
        {money(change.moratoryBefore)} → {money(change.moratoryAfter)}. Pidió {change.requestedBy} · {dateTime(change.requestedAt)} ·
        Motivo: {change.reason}
      </p>
      {decide.isError && <Alert>{decide.error.message}</Alert>}
      {approver && (
        <div className="flex gap-2">
          {!change.mine && (
            <Button variant="outline" busy={decide.isPending} onClick={() => decide.mutate("authorize")}>Autorizar cambio</Button>
          )}
          <Button variant="outline" busy={decide.isPending} onClick={() => decide.mutate("reject")}>Rechazar cambio</Button>
        </div>
      )}
    </div>
  );
}

const CHANGE_STATUS = { REQUESTED: "Por autorizar", APPLIED: "Aplicado", REJECTED: "Rechazado" };

function TermsHistory({ loanId }: { loanId: string }) {
  const changes = useQuery({ queryKey: ["loans", loanId, "terms-changes"], queryFn: () => financeService.termsChanges(loanId) });
  if (!changes.data?.length) return null;
  return (
    <details className="text-xs text-muted-foreground">
      <summary className="min-h-8 cursor-pointer font-medium">Historial de cambios ({changes.data.length})</summary>
      <ul className="space-y-1">
        {changes.data.map((c) => (
          <li key={c.id}>
            {CHANGE_STATUS[c.status]}: tasa {c.rate ?? "sin dato"}% desde {day(c.effectiveFrom)} · pidió {c.requestedBy} ·{" "}
            {dateTime(c.requestedAt)}
            {c.decidedBy ? ` · resolvió ${c.decidedBy}` : ""}
            {c.reason ? ` · Motivo: ${c.reason}` : ""}
          </li>
        ))}
      </ul>
    </details>
  );
}

const useFinance = (loanId: string) =>
  useQuery({ queryKey: ["loans", loanId, "finance"], queryFn: () => financeService.get(loanId) });

/** Interés moratorio: cuánto, de qué cuotas sale y con qué condiciones del contrato. */
export function MoratoryCard({ loanId }: { loanId: string }) {
  const { user } = useAuth();
  const [dialog, setDialog] = useState<"terms" | "waive" | null>(null);
  const finance = useFinance(loanId);
  const approver = user?.role === "ADMIN" || user?.role === "GERENTE";

  return (
    <Card className="space-y-4 p-5">
      <h2 className="text-base font-semibold">Interés moratorio</h2>
      <QueryState query={finance} loading="Cargando…">
        {(f) => (
          <div className="space-y-4 text-sm">
            <p className="text-muted-foreground">
              Se cobra solo sobre el capital de cuotas vencidas, desde el día siguiente al vencimiento y únicamente con la
              tasa del contrato. No genera mora sobre mora.
            </p>
            <dl className="space-y-1.5">
              <div className="flex justify-between gap-3 font-semibold"><dt>Interés moratorio por cobrar</dt><dd className="tabular-nums">{money(f.moratoryDue)}</dd></div>
            </dl>
            {f.reviewReasons.length > 0 && <Alert tone="warning">Mora pendiente de revisión. {f.reviewReasons.join(". ")}.</Alert>}
            {f.moratoryLines.length > 0 && (
              <ul className="space-y-1 text-xs text-muted-foreground">
                {f.moratoryLines.map((m) => (
                  <li key={`${m.installment}-${m.from}`}>
                    Cuota {m.installment}: {day(m.from)} a {day(m.to)}, {m.days} días sobre {money(m.principal)} = {money(m.amount)}
                  </li>
                ))}
              </ul>
            )}
            {f.legalFigure === "PENDIENTE" && <p className="text-xs text-muted-foreground">Clasificación jurídica pendiente.</p>}
            {f.pendingTerms && <PendingTerms loanId={loanId} change={f.pendingTerms} />}
            <TermsHistory loanId={loanId} />
            <div className="flex flex-wrap gap-2">
              {approver && !f.pendingTerms && <Button variant="outline" onClick={() => setDialog("terms")}>Condiciones de mora</Button>}
              {f.moratoryDue > 0 && <Button variant="outline" onClick={() => setDialog("waive")}>Condonar mora</Button>}
            </div>
            {dialog === "terms" && <TermsDialog loanId={loanId} finance={f} onClose={() => setDialog(null)} />}
            {dialog === "waive" && <RefundDialog loanId={loanId} type="MORATORY_WAIVER" max={f.moratoryDue} onClose={() => setDialog(null)} />}
          </div>
        )}
      </QueryState>
    </Card>
  );
}

/** Pago adelantado, devoluciones, condonaciones por autorizar y conciliación (pantalla de oficina). */
export function LoanFinanceCard({ loanId }: { loanId: string }) {
  const { user } = useAuth();
  const refresh = useRefresh();
  const [returning, setReturning] = useState(false);
  const finance = useFinance(loanId);
  const adjustments = useQuery({ queryKey: ["loans", loanId, "adjustments"], queryFn: () => financeService.adjustments(loanId) });
  const reconciliation = useMutation({ mutationFn: () => financeService.reconcile(loanId) });
  const consent = useMutation({ mutationFn: (reference: string) => financeService.saveConsent(loanId, reference), onSuccess: refresh });

  return (
    <Card className="space-y-4 p-5">
      <h2 className="text-base font-semibold">Adelantos, devoluciones y conciliación</h2>
      <QueryState query={finance} loading="Cargando…">
        {(f) => (
          <div className="space-y-4 text-sm">
            <dl className="space-y-1.5">
              <div className="flex justify-between gap-3"><dt>{MONEY_LABELS.credit}</dt><dd className="tabular-nums">{money(f.credit)}</dd></div>
            </dl>
            <div className="flex flex-wrap gap-2">
              {user && f.credit > 0 && <Button variant="outline" onClick={() => setReturning(true)}>Devolver adelanto</Button>}
              <Button variant="outline" busy={reconciliation.isPending} onClick={() => reconciliation.mutate()}>Conciliar</Button>
            </div>
            {f.consent ? (
              <p className="text-xs text-muted-foreground">Autorización del cliente registrada: {f.consent.reference} ({dateTime(f.consent.recordedAt)}).</p>
            ) : (
              <form
                className="space-y-2"
                onSubmit={(event) => {
                  event.preventDefault();
                  consent.mutate(text(new FormData(event.currentTarget), "consentReference") ?? "");
                }}
              >
                <TextField id="consentReference" label="Autorización firmada del cliente (referencia)" hint="Solo se guarda como evidencia." maxLength={200} />
                {consent.isError && <Alert>{consent.error.message}</Alert>}
                <Button type="submit" variant="outline" busy={consent.isPending}>Guardar evidencia</Button>
              </form>
            )}
            {reconciliation.isError && <Alert>{reconciliation.error.message}</Alert>}
            {reconciliation.data && (
              <Alert tone={reconciliation.data.matches ? "success" : "warning"}>
                {reconciliation.data.matches ? "El préstamo cuadra con sus pagos e historial." : "Hay diferencias por revisar:"}
                {reconciliation.data.differences.map((d) => (
                  <span key={d.concept} className="block">{d.concept}: {money(d.recorded)} contra {money(d.expected)}</span>
                ))}
                {reconciliation.data.pending.map((p) => <span key={p} className="block">{p}</span>)}
              </Alert>
            )}
            {returning && <RefundDialog loanId={loanId} type="ADVANCE_RETURN" max={f.credit} onClose={() => setReturning(false)} />}
          </div>
        )}
      </QueryState>
      {adjustments.data?.map((item) => <AdjustmentRow key={item.id} loanId={loanId} item={item} />)}
    </Card>
  );
}
