"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Check, Minus } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { SearchField, Segmented } from "@/components/kit/controls";
import { Badge, QueryState } from "@/components/kit/feedback";
import { Card, DataTable, PageHeader, Stat } from "@/components/kit/layout";
import { PaymentDetailDialog } from "@/components/loans/LoanFinance";
import { METHOD_LABELS, dateTime, isoDay, money, parseDay, percent } from "@/lib/format";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { netAmount, paymentNote } from "@/lib/payment-labels";
import { paymentService } from "@/lib/services/payment.service";
import type { Payment } from "@/lib/types/api.types";

const LIMIT = 500;
const RANGES = [
  { value: "0", label: "Hoy" },
  { value: "6", label: "7 días" },
  { value: "29", label: "30 días" },
] as const;
type Range = (typeof RANGES)[number]["value"];

function Verification({ ok, label }: { ok?: boolean | null; label: string }) {
  const Icon = ok ? Check : Minus;
  return (
    <Badge tone={ok ? "good" : "neutral"}>
      <Icon className="h-3 w-3" aria-hidden="true" />
      {label}
      <span className="sr-only">{ok ? "verificado" : "sin verificar"}</span>
    </Badge>
  );
}

const matches = (payment: Payment, term: string) =>
  [payment.clientName, payment.paymentCode, payment.loanCode].some((value) => value?.toLowerCase().includes(term));

export default function AdminPagosPage() {
  const [search, setSearch] = useState("");
  const [range, setRange] = useState<Range>("0");
  const [selected, setSelected] = useState<Payment | null>(null);
  const { date: today } = useBusinessDate();
  const payments = useQuery({
    queryKey: ["payments", "list", range, today],
    queryFn: () => {
      const from = parseDay(today);
      from.setDate(from.getDate() - Number(range));
      return paymentService.list(isoDay(from), today, LIMIT);
    },
    placeholderData: keepPreviousData,
  });

  return (
    <div className="space-y-6">
      <PageHeader title="Pagos" subtitle="Historial con verificación por QR y ubicación.">
        <Segmented label="Periodo" options={RANGES} value={range} onChange={setRange} />
      </PageHeader>
      <QueryState query={payments} loading="Cargando pagos…">
        {(all) => {
          const term = search.trim().toLowerCase();
          const rows = term ? all.filter((p) => matches(p, term)) : all;
          const counted = rows.filter((p) => p.status === "COMPLETED");
          const refunded = rows.reduce((sum, p) => sum + p.refundedAmount, 0);
          const verified = counted.filter((p) => p.qrValidated && p.gpsValidated).length;
          return (
            <div className="space-y-6">
              <div className="grid gap-4 sm:grid-cols-3">
                <Stat label="Pagos" value={counted.length} detail={all.length === LIMIT ? `Se muestran los ${LIMIT} más recientes` : undefined} />
                <Stat label="Monto" value={money(rows.reduce((sum, p) => sum + netAmount(p), 0))} detail={refunded > 0 && `Sin ${money(refunded)} devueltos`} />
                <Stat label="Verificados con QR y ubicación" value={verified} detail={counted.length > 0 && percent((verified / counted.length) * 100)} />
              </div>
              <Card className="overflow-hidden">
                <div className="border-b border-border p-4">
                  <SearchField id="payment-search" label="Buscar por cliente, folio o préstamo" value={search} onChange={setSearch} />
                </div>
                {rows.length === 0 ? (
                  <p className="p-10 text-center text-sm text-muted-foreground">No hay pagos con estos filtros.</p>
                ) : (
                  <DataTable
                    label="Pagos"
                    rows={rows}
                    rowKey={(p) => p.id}
                    columns={[
                      {
                        header: "Cliente",
                        cell: (p) => (
                          <span>
                            <span className="block font-medium">{p.clientName}</span>
                            <span className="text-xs text-muted-foreground">{p.paymentCode}</span>
                          </span>
                        ),
                      },
                      { header: "Préstamo", cell: (p) => <Link className="underline underline-offset-4" href={`/admin/prestamos/${p.loanId}`}>{p.loanCode}</Link> },
                      { header: "Cobrador", cell: (p) => p.collectorName ?? "En línea" },
                      {
                        header: "Monto",
                        numeric: true,
                        cell: (p) => (
                          <span>
                            <span className="block">{money(p.amount)}</span>
                            {paymentNote(p) && <span className="text-xs text-muted-foreground">{paymentNote(p)}</span>}
                          </span>
                        ),
                      },
                      { header: "Forma", cell: (p) => METHOD_LABELS[p.paymentMethod] ?? p.paymentMethod },
                      {
                        header: "Verificación",
                        cell: (p) => (
                          <span className="flex gap-1.5">
                            <Verification ok={p.qrValidated} label="QR" />
                            <Verification ok={p.gpsValidated} label="GPS" />
                          </span>
                        ),
                      },
                      { header: "Fecha", cell: (p) => dateTime(p.paymentDate) },
                      {
                        header: "Desglose",
                        cell: (p) => (
                          <button type="button" className="min-h-8 underline underline-offset-4" onClick={() => setSelected(p)}>
                            Detalle
                          </button>
                        ),
                      },
                    ]}
                  />
                )}
              </Card>
            </div>
          );
        }}
      </QueryState>
      {selected && <PaymentDetailDialog loanId={selected.loanId} payment={selected} onClose={() => setSelected(null)} />}
    </div>
  );
}
