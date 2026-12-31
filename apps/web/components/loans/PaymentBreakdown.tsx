import { Alert } from "@/components/kit/feedback";
import { day, money } from "@/lib/format";
import { MONEY_LABELS } from "@/lib/payment-labels";
import type { Breakdown } from "@/lib/types/api.types";

function Row({ label, value }: { label: string; value: number }) {
  return (
    <div className="flex items-baseline justify-between gap-4">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="font-medium tabular-nums">{money(value)}</dd>
    </div>
  );
}

/** A dónde va cada peso. `withTotals` se apaga donde la pantalla ya muestra lo recibido y el saldo. */
export function PaymentBreakdown({ breakdown: b, withTotals = true }: { breakdown: Breakdown; withTotals?: boolean }) {
  const optional = [
    [MONEY_LABELS.interest, b.toInterest],
    [MONEY_LABELS.moratory, b.toMoratory],
    [MONEY_LABELS.principal, b.toPrincipal],
    [MONEY_LABELS.balance, b.toBalance],
    [MONEY_LABELS.credit, b.toCredit],
    [MONEY_LABELS.refunded, b.refunded],
  ] as const;
  const covered = b.installments
    .map((i) => `${i.number} (${i.fullyPaid ? "completa" : "parcial"})`)
    .join(", ");
  return (
    <div className="space-y-3 text-left text-sm">
      <dl className="space-y-1.5">
        {withTotals && <Row label={MONEY_LABELS.received} value={b.received} />}
        {optional.filter(([, value]) => value !== 0).map(([label, value]) => <Row key={label} label={label} value={value} />)}
        {withTotals && <Row label={MONEY_LABELS.pending} value={b.balance} />}
      </dl>
      {b.refunded > 0 && b.refunded >= b.received ? <p>Pago devuelto: no cubre ninguna cuota.</p>
        : covered && <p>Cuotas cubiertas: {covered}</p>}
      {b.pendingInstallments.length > 0 && <p className="text-muted-foreground">Cuotas pendientes: {b.pendingInstallments.length}</p>}
      {b.toCredit > 0 && (
        <p className="text-xs text-muted-foreground">
          El {MONEY_LABELS.credit.toLowerCase()} se guarda a tu favor y cubre cada cuota el día que vence. No reduce el capital.
        </p>
      )}
      {b.moratoryCalculations.length > 0 && (
        <details>
          <summary className="cursor-pointer text-muted-foreground">Cómo se calculó el interés moratorio</summary>
          <dl className="mt-2 space-y-2 text-xs">
            {b.moratoryCalculations.map((c) => (
              <div key={`${c.installment}-${c.from}`}>
                <dt className="font-medium">
                  Cuota {c.installment}: {day(c.from)} a {day(c.to)} ({c.days} {c.days === 1 ? "día" : "días"})
                </dt>
                <dd className="text-muted-foreground">
                  {money(c.principal)} de capital vencido · tasa {c.rate}% {RATE_PERIOD[c.ratePeriod]}
                  {c.dayBasis ? ` sobre ${c.dayBasis} días` : ""} · {money(c.amount)} · redondeo {ROUNDING[c.rounding]}
                </dd>
              </div>
            ))}
          </dl>
        </details>
      )}
      {b.notes.map((note) => <Alert key={note} tone="warning">{note}</Alert>)}
    </div>
  );
}

export const RATE_PERIOD = { ANNUAL: "anual", MONTHLY: "mensual", DAILY: "diaria" } as const;
export const ROUNDING = { HALF_UP: "al centavo más cercano", HALF_EVEN: "bancario", DOWN: "hacia abajo" } as const;
