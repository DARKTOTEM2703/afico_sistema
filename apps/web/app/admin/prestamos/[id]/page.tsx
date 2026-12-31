"use client";

import { paymentNote } from "@/lib/payment-labels";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Button, Segmented } from "@/components/kit/controls";
import { Alert, Badge, LoanBadge, QueryState, type Tone } from "@/components/kit/feedback";
import { Card, DataTable, Dialog, PageHeader } from "@/components/kit/layout";
import { CollectorSelect } from "@/components/loans/CollectorSelect";
import { LoanFinanceCard, MoratoryCard, PaymentDetailDialog } from "@/components/loans/LoanFinance";
import { PayoffDialog, PayoffLines, usePayoffQuote } from "@/components/loans/Payoff";
import { DelinquencySection, InterestSection, SummarySection } from "@/components/loans/LoanStatement";
import { METHOD_LABELS, dateTime, day, money, percent } from "@/lib/format";
import { text } from "@/lib/forms";
import { useAuth } from "@/lib/hooks/useAuth";
import { loanService } from "@/lib/services/loan.service";
import { paymentService } from "@/lib/services/payment.service";
import type { Installment, Loan, Payment } from "@/lib/types/api.types";

type Section = "resumen" | "calendario" | "intereses" | "morosidad";
const SECTIONS = [
  { value: "resumen", label: "Resumen" },
  { value: "calendario", label: "Calendario" },
  { value: "intereses", label: "Intereses" },
  { value: "morosidad", label: "Morosidad" },
] as const;

const INSTALLMENT: Record<Installment["status"], [Tone, string]> = {
  PENDING: ["neutral", "Pendiente"],
  PARTIAL: ["warning", "Parcial"],
  PAID: ["good", "Pagada"],
  OVERDUE: ["bad", "Vencida"],
};

function AssignCollector({ loan }: { loan: Loan }) {
  const queryClient = useQueryClient();
  const assign = useMutation({
    mutationFn: (collectorId: string | null) => loanService.assignCollector(loan.id, collectorId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["loans"] }),
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    assign.mutate(text(new FormData(event.currentTarget), "collectorId") ?? null);
  };
  return (
    <form onSubmit={handleSubmit} className="space-y-3">
      <CollectorSelect id="collectorId" value={loan.collectorId} name={loan.collectorName} />
      <Button type="submit" variant="outline" busy={assign.isPending} className="w-full">
        Guardar cobrador
      </Button>
      {assign.isSuccess && <Alert tone="success">Cobrador actualizado.</Alert>}
      {assign.isError && <Alert>{assign.error.message}</Alert>}
    </form>
  );
}

function RefinanceDialog({ loan, onClose }: { loan: Loan; onClose: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  // Sobre saldos se traslada lo que costaría liquidar hoy; con cargo fijo, el saldo registrado
  const onBalances = loan.interestMethod === "AMORTIZED";
  const quote = usePayoffQuote(loan.id, onBalances);
  const amount = onBalances ? quote.data?.amount : loan.balance;
  const refinance = useMutation({
    mutationFn: () => loanService.refinance(loan.id),
    onSuccess: async (created) => {
      await queryClient.invalidateQueries({ queryKey: ["loans"] });
      onClose();
      router.push(`/admin/prestamos/${created.id}`);
    },
  });
  return (
    <Dialog title={`Refinanciar ${loan.loanCode}`} onClose={onClose}>
      <div className="space-y-4 text-sm">
        {refinance.isError && <Alert>{refinance.error.message}</Alert>}
        <p>
          Se cerrará este préstamo y se abrirá uno nuevo por{" "}
          <strong>{amount === undefined ? "…" : money(amount)}</strong>, con{" "}
          {onBalances
            ? `${percent(loan.interestRate)} anual sobre saldos`
            : `${percent(loan.interestRate)} de cargo fijo sobre ese saldo`}
          , {loan.numberOfInstallments} cuotas y el mismo cobrador.
        </p>
        {quote.isError && <Alert>{quote.error.message}</Alert>}
        {quote.data && <PayoffLines quote={quote.data} />}
        {loan.moratoryDue > 0 && (
          <Alert>
            Hay {money(loan.moratoryDue)} de interés moratorio por cobrar. Cóbralo, o condónalo con autorización, antes de
            refinanciar.
          </Alert>
        )}
        <Alert tone="warning">
          {onBalances
            ? "No se puede deshacer. El interés ya generado y no pagado pasa al préstamo nuevo, que cobra interés sobre él."
            : "No se puede deshacer. El saldo incluye intereses del préstamo actual, también los que aún no vencen, y el préstamo nuevo cobra interés sobre ese saldo."}
        </Alert>
        <div className="flex justify-end gap-2">
          <Button variant="outline" onClick={onClose} autoFocus>Cancelar</Button>
          <Button variant="danger" onClick={() => refinance.mutate()} busy={refinance.isPending} disabled={loan.moratoryDue > 0}>
            Refinanciar
          </Button>
        </div>
      </div>
    </Dialog>
  );
}

export default function LoanDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const [refinancing, setRefinancing] = useState(false);
  const [payingOff, setPayingOff] = useState(false);
  const [selected, setSelected] = useState<Payment | null>(null);
  const [section, setSection] = useState<Section>("resumen");
  const statement = useQuery({ queryKey: ["loans", id, "statement"], queryFn: () => loanService.statement(id) });
  const loan = useQuery({ queryKey: ["loans", id], queryFn: () => loanService.get(id) });
  const schedule = useQuery({ queryKey: ["loans", id, "schedule"], queryFn: () => loanService.schedule(id) });
  const payments = useQuery({ queryKey: ["payments", "loan", id], queryFn: () => paymentService.byLoan(id) });
  const canRefinance = user?.role === "ADMIN" || user?.role === "GERENTE";
  const office = canRefinance || user?.role === "OPERADOR";

  return (
    <div className="space-y-6">
      <Link href="/admin/prestamos" className="inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Préstamos
      </Link>
      <QueryState query={loan} loading="Cargando el préstamo…">
        {(l) => (
          <div className="space-y-6">
            <PageHeader title={l.clientName} subtitle={`${l.loanCode} · otorgado el ${dateTime(l.createdAt)}`}>
              <LoanBadge loan={l} />
              {office && l.interestMethod === "AMORTIZED" && ["ACTIVE", "OVERDUE", "DEFAULTED"].includes(l.status) && (
                <Button variant="outline" onClick={() => setPayingOff(true)}>Liquidar hoy</Button>
              )}
              {canRefinance && l.status === "ACTIVE" && (
                <Button variant="outline" onClick={() => setRefinancing(true)}>Refinanciar</Button>
              )}
            </PageHeader>
            <Segmented label="Apartados del préstamo" options={SECTIONS} value={section} onChange={setSection} />

            {section === "calendario" ? (
              <Card className="overflow-hidden">
                <h2 className="border-b border-border px-5 py-4 text-base font-semibold">Cuotas</h2>
                <div className="max-h-[32rem] overflow-y-auto">
                  <QueryState query={schedule} loading="Cargando cuotas…" isEmpty={(rows) => rows.length === 0} empty="Este préstamo no tiene calendario de cuotas: pendiente de revisión.">
                    {(rows) => (
                      <DataTable
                        label="Cuotas"
                        rows={rows}
                        rowKey={(i) => i.number}
                        columns={[
                          { header: "N.º", cell: (i) => i.number },
                          { header: "Vence", cell: (i) => day(i.dueDate) },
                          { header: "Capital", numeric: true, cell: (i) => money(i.principal) },
                          { header: "Interés", numeric: true, cell: (i) => money(i.interest) },
                          ...(rows.some((r) => r.interestNotCharged > 0)
                            ? [{ header: "No cobrado", numeric: true, cell: (i: Installment) => (i.interestNotCharged > 0 ? money(i.interestNotCharged) : "—") }]
                            : []),
                          { header: "Cuota", numeric: true, cell: (i) => money(i.expectedAmount) },
                          { header: "Pagado", numeric: true, cell: (i) => money(i.paidAmount) },
                          { header: "Mora", numeric: true, cell: (i) => (i.moratoryDue > 0 ? money(i.moratoryDue) : "—") },
                          { header: "Estado", cell: (i) => <Badge tone={INSTALLMENT[i.status][0]}>{INSTALLMENT[i.status][1]}</Badge> },
                        ]}
                      />
                    )}
                  </QueryState>
                </div>
              </Card>
            ) : (
              <QueryState query={statement} loading="Calculando…">
                {(st) =>
                  section === "resumen" ? (
                    <SummarySection loan={l} statement={st} />
                  ) : section === "intereses" ? (
                    <div className="grid items-start gap-6 lg:grid-cols-2">
                      <InterestSection statement={st} />
                      {user?.role !== "COBRADOR" && <MoratoryCard loanId={l.id} />}
                    </div>
                  ) : (
                    <DelinquencySection statement={st} />
                  )
                }
              </QueryState>
            )}

            {section === "resumen" && (
              <div className="grid items-start gap-6 lg:grid-cols-3">
                <Card className="overflow-hidden">
                  <h2 className="border-b border-border px-5 py-4 text-base font-semibold">Pagos</h2>
                  <QueryState query={payments} loading="Cargando pagos…" isEmpty={(rows) => rows.length === 0} empty="Sin pagos todavía.">
                    {(rows) => (
                      <ul className="max-h-80 divide-y divide-border overflow-y-auto">
                        {rows.map((p) => (
                          <li key={p.id} className="flex items-center justify-between gap-3 px-5 py-3 text-sm">
                            <span>
                              <span className="block font-medium tabular-nums">{money(p.amount)}</span>
                              {paymentNote(p) && <span className="block text-xs font-medium">{paymentNote(p)}</span>}
                              <span className="text-xs text-muted-foreground">
                                {dateTime(p.paymentDate)} · {METHOD_LABELS[p.paymentMethod] ?? p.paymentMethod}
                              </span>
                            </span>
                            <span className="text-right text-xs text-muted-foreground">
                              <span className="block">{p.collectorName ?? "En línea"}</span>
                              <button type="button" className="min-h-8 underline underline-offset-4" onClick={() => setSelected(p)}>
                                Detalle
                              </button>
                            </span>
                          </li>
                        ))}
                      </ul>
                    )}
                  </QueryState>
                </Card>
                {user?.role !== "COBRADOR" && <LoanFinanceCard loanId={l.id} />}
                <Card className="space-y-4 p-5">
                  <h2 className="text-base font-semibold">Contacto</h2>
                  <div className="space-y-1 text-sm">
                    {l.clientPhone && <a className="block underline underline-offset-4" href={`tel:${l.clientPhone}`}>{l.clientPhone}</a>}
                    <p className="text-muted-foreground">{l.clientAddress}</p>
                  </div>
                  <AssignCollector key={l.collectorId ?? "ninguno"} loan={l} />
                </Card>
              </div>
            )}
            {refinancing && <RefinanceDialog loan={l} onClose={() => setRefinancing(false)} />}
            {payingOff && <PayoffDialog loan={l} onClose={() => setPayingOff(false)} />}
            {selected && <PaymentDetailDialog loanId={l.id} payment={selected} onClose={() => setSelected(null)} />}
          </div>
        )}
      </QueryState>
    </div>
  );
}
