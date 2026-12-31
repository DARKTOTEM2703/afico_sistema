"use client";

import { DelinquencyBadge, Alert } from "@/components/kit/feedback";
import { Card, DataTable, Stat } from "@/components/kit/layout";
import { FREQUENCY_LABELS, day, money } from "@/lib/format";
import type { Loan, LoanStatement as Statement } from "@/lib/types/api.types";

const PENDING = "Pendiente de revisión";
const amount = (value?: number) => (value === undefined ? PENDING : money(value));

/** Sin calendario, o sin separar capital e interés, no se inventa el desglose. */
const NoBreakdown = () => (
  <Alert tone="warning">
    Este préstamo no tiene su calendario separado en capital e interés, así que ese desglose queda pendiente de revisión.
    El saldo y lo pagado son los registrados.
  </Alert>
);

function Lines({ rows }: { rows: [label: string, value: string, strong?: boolean][] }) {
  return (
    <dl className="space-y-1.5 text-sm">
      {rows.map(([label, value, strong]) => (
        <div key={label} className={`flex justify-between gap-4 ${strong ? "border-t border-border pt-1.5 font-semibold" : ""}`}>
          <dt>{label}</dt>
          <dd className="tabular-nums">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

export function SummarySection({ loan, statement: s }: { loan: Loan; statement: Statement }) {
  const collecting = ["ACTIVE", "OVERDUE", "DEFAULTED"].includes(loan.status);
  // Lo que faltaba ya es capital del préstamo nuevo: mostrarlo aquí contaría la deuda dos veces
  const rolledOver = loan.status === "ROLLED_OVER";
  const adds = Math.abs(s.totalPayable - s.paid - s.balance) < 0.005;
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Stat label="Prestado" value={money(s.principal)} detail="Capital que se entregó" />
        <Stat
          label="Pagado"
          value={money(s.paid)}
          detail={s.principalPaid === undefined ? "Suma de los pagos registrados" : `Capital ${money(s.principalPaid)} + interés ${money(s.interestPaid!)}${s.paidOutside ? ` + ${money(s.paidOutside)} fuera de cuotas` : ""}`}
        />
        <Stat
          label="Falta por pagar"
          value={money(rolledOver ? 0 : s.totalDue)}
          detail={rolledOver ? "Trasladado al préstamo nuevo" : `${adds ? `${money(s.totalPayable)} − ${money(s.paid)} pagado` : "Saldo registrado"}${s.moratoryDue > 0 ? ` + ${money(s.moratoryDue)} de mora` : ""}`}
        />
        <Stat
          label={collecting && s.daysOverdue > 0 ? "Sin pagar desde" : "Próximo pago"}
          value={collecting ? day(loan.nextPaymentDate) : "—"}
          detail={`Termina el ${day(loan.dueDate)}`}
        />
      </div>
      <Card className="space-y-3 p-5">
        <h2 className="text-base font-semibold">De dónde sale el total</h2>
        <Lines
          rows={[
            ["Capital prestado", money(s.principal)],
            ["Interés ordinario de todo el plazo", money(s.totalInterest)],
            ...(s.interestNotCharged > 0
              ? [["Interés no cobrado por liquidar antes", `− ${money(s.interestNotCharged)}`] as [string, string]]
              : []),
            ["Total a pagar", money(s.totalPayable), true],
          ]}
        />
        {s.settlements.map((x) => (
          <p key={`${x.kind}-${x.settledOn}-${x.amount}`} className="text-sm">
            {x.kind === "REFINANCE" ? "Refinanciado" : "Liquidado"} el {day(x.settledOn)} por {money(x.amount)}: capital{" "}
            {money(x.principal)}, interés vencido {money(x.interestOverdue)}, del periodo en curso {money(x.interestCurrent)}
            {x.moratory > 0 ? `, mora ${money(x.moratory)}` : ""}
            {x.creditUsed > 0 ? `, menos ${money(x.creditUsed)} de saldo a favor` : ""}. No se cobraron{" "}
            {money(x.interestNotCharged)} de interés.
            {x.kind === "REFINANCE" ? " El importe pasó al préstamo nuevo." : ""}
          </p>
        ))}
        <p className="text-sm text-muted-foreground">
          {s.installments} pagos ({(FREQUENCY_LABELS[s.frequency] ?? s.frequency).toLowerCase()}) de {money(s.installmentAmount)}
          {s.termMonths ? `, a ${s.termMonths} ${s.termMonths === 1 ? "mes" : "meses"}` : ""}. El último puede variar por centavos.
          {s.credit > 0 && ` Hay ${money(s.credit)} pagados por adelantado, ya descontados del saldo.`}
        </p>
      </Card>
    </div>
  );
}

export function InterestSection({ statement: s }: { statement: Statement }) {
  return (
    <Card className="space-y-3 p-5">
      <h2 className="text-base font-semibold">Interés ordinario</h2>
      <p className="text-sm text-muted-foreground">{s.methodExplanation}</p>
      {s.interestPaid === undefined && <NoBreakdown />}
      <Lines
        rows={[
          ["Ya pagado", amount(s.interestPaid)],
          ["Vencido sin pagar", amount(s.interestOverdue)],
          ["Por vencer", amount(s.interestUpcoming)],
          ...(s.interestNotCharged > 0
            ? [["No cobrado por liquidar antes", money(s.interestNotCharged)] as [string, string]]
            : []),
          ["Interés ordinario de todo el plazo", money(s.totalInterest), true],
        ]}
      />
      {(s.moratoryPaid > 0 || s.moratoryWaived > 0) && (
        <p className="text-sm text-muted-foreground">
          Aparte, de interés moratorio se han cobrado {money(s.moratoryPaid)} y condonado {money(s.moratoryWaived)}.
        </p>
      )}
    </Card>
  );
}

export function DelinquencySection({ statement: s }: { statement: Statement }) {
  return (
    <div className="space-y-4">
      <Card className="space-y-3 p-5">
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="text-base font-semibold">Situación al {day(s.asOf)}</h2>
          <DelinquencyBadge status={s.level} days={s.daysOverdue} />
        </div>
        {s.overdueTotal === undefined ? (
          <NoBreakdown />
        ) : (
          <Lines
            rows={[
              ["Capital vencido", money(s.overduePrincipal!)],
              ["+ Interés ordinario pendiente", money(s.interestOverdue!)],
              ["+ Interés moratorio", money(s.moratoryDue)],
              ["= Total exigible vencido", money(s.overdueTotal), true],
            ]}
          />
        )}
        {!!s.dueToday && <p className="text-sm">Además, hoy vence {money(s.dueToday)}.</p>}
        {s.reviewReasons.length > 0 && <Alert tone="warning">Mora pendiente de revisión. {s.reviewReasons.join(". ")}.</Alert>}
        <p className="text-xs text-muted-foreground">El color es informativo: no aplica cargos ni sanciones por sí solo.</p>
      </Card>
      {s.overdueInstallments.length > 0 && (
        <Card className="overflow-hidden">
          <h2 className="border-b border-border px-5 py-4 text-base font-semibold">Cuotas vencidas ({s.overdueInstallments.length})</h2>
          <DataTable
            label="Cuotas vencidas"
            rows={s.overdueInstallments}
            rowKey={(i) => i.number}
            columns={[
              { header: "N.º", cell: (i) => i.number },
              { header: "Venció", cell: (i) => day(i.dueDate) },
              { header: "Días", numeric: true, cell: (i) => i.days },
              { header: "Capital", numeric: true, cell: (i) => money(i.principal) },
              { header: "Interés", numeric: true, cell: (i) => money(i.interest) },
              { header: "Moratorio", numeric: true, cell: (i) => money(i.moratory) },
              { header: "Total", numeric: true, cell: (i) => money(i.total) },
            ]}
          />
        </Card>
      )}
    </div>
  );
}
