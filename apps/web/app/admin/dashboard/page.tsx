"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowUpRight } from "lucide-react";
import Link from "next/link";
import { CollectionChart } from "@/components/CollectionChart";
import { PortfolioSummary } from "@/components/PortfolioSummary";
import { buttonClass } from "@/components/kit/controls";
import { QueryState } from "@/components/kit/feedback";
import { Card, DataTable, PageHeader, Stat } from "@/components/kit/layout";
import { Semaphore } from "@/components/loans/Semaphore";
import { dateTime, money, percent } from "@/lib/format";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { loanService } from "@/lib/services/loan.service";
import { paymentService } from "@/lib/services/payment.service";

export default function AdminDashboardPage() {
  const dashboard = useQuery({ queryKey: ["loans", "dashboard"], queryFn: loanService.dashboard });
  const route = useQuery({ queryKey: ["loans", "route"], queryFn: loanService.route, select: (stops) => stops.filter((s) => s.priority > 0) });
  const { date } = useBusinessDate();
  const today = useQuery({ queryKey: ["payments", "list", "0", date], queryFn: () => paymentService.list(date, date) });

  return (
    <div className="space-y-8">
      <PageHeader title="Resumen financiero" subtitle="Estado de la cartera y de la cobranza.">
        <Link href="/admin/pagos" className={buttonClass()}>
          Ver pagos
          <ArrowUpRight className="h-4 w-4" aria-hidden="true" />
        </Link>
      </PageHeader>

      <QueryState query={dashboard} loading="Cargando el resumen…">
        {(d) => (
          <div className="space-y-6">
            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
              <Stat label="Saldo por cobrar" value={money(d.saldoPendiente)} detail={`${d.prestamosActivos} préstamos por cobrar`} />
              <Stat label="Cobrado hoy" value={money(d.montoRecuperadoHoy)} detail={`${d.pagosHoy} pagos`} />
              <Stat label="Saldo con atraso" value={money(d.saldoVencido)} detail={`${d.morosos} préstamos con atraso`} />
              <Stat
                label="Cartera en riesgo"
                value={percent(d.carteraEnRiesgo)}
                detail={`${d.muyAtrasados} con más de ${d.rangos.recentMaxDays} días: ${money(d.saldoMuyAtrasado)}`}
              />
            </div>
            <div className="grid gap-6 lg:grid-cols-3">
              <Card className="p-6 lg:col-span-2">
                <h2 className="mb-4 text-base font-semibold">Cobranza de los últimos 14 días</h2>
                <CollectionChart data={d.cobranzaDiaria} />
              </Card>
              <Card className="p-6">
                <h2 className="text-base font-semibold">Préstamos por cobrar</h2>
                <dl className="mt-4 space-y-3 text-sm">
                  {[
                    ["Capital colocado", money(d.capitalColocado)],
                    ["Recuperado", money(d.montoRecuperado)],
                    ["Tasa de recuperación", percent(d.tasaRecuperacion)],
                    ["Cobradores activos", d.cobradoresActivos],
                  ].map(([label, value]) => (
                    <div key={label} className="flex justify-between gap-4">
                      <dt className="text-muted-foreground">{label}</dt>
                      <dd className="font-medium tabular-nums">{value}</dd>
                    </div>
                  ))}
                </dl>
              </Card>
            </div>
            <Semaphore dashboard={d} />
          </div>
        )}
      </QueryState>

      <PortfolioSummary />

      <Card className="overflow-hidden">
        <div className="border-b border-border px-5 py-4">
          <h2 className="text-base font-semibold">A quién cobrar primero</h2>
          <p className="mt-1 text-sm text-muted-foreground">Según días de atraso, cuotas acumuladas y tiempo sin pagar.</p>
        </div>
        <QueryState query={route} loading="Cargando prioridades…" isEmpty={(rows) => rows.length === 0} empty="Ningún préstamo tiene atraso.">
          {(rows) => (
            <DataTable
              label="A quién cobrar primero"
              rows={rows.slice(0, 8)}
              rowKey={(s) => s.loanId}
              columns={[
                { header: "Cliente", cell: (s) => <Link className="underline underline-offset-4" href={`/admin/prestamos/${s.loanId}`}>{s.clientName}</Link> },
                { header: "Motivo", cell: (s) => s.reasons.join(" · ") },
                { header: "Cobrador", cell: (s) => s.collectorName ?? "Sin asignar" },
                { header: "Por cobrar", numeric: true, cell: (s) => money(s.amountDue) },
              ]}
            />
          )}
        </QueryState>
      </Card>

      <Card className="overflow-hidden">
        <div className="border-b border-border px-5 py-4">
          <h2 className="text-base font-semibold">Pagos de hoy</h2>
        </div>
        <QueryState query={today} loading="Cargando pagos…" isEmpty={(rows) => rows.length === 0} empty="Aún no hay pagos hoy.">
          {(rows) => (
            <DataTable
              label="Pagos de hoy"
              rows={rows.slice(0, 8)}
              rowKey={(p) => p.id}
              columns={[
                { header: "Cliente", cell: (p) => p.clientName },
                { header: "Préstamo", cell: (p) => <Link className="underline underline-offset-4" href={`/admin/prestamos/${p.loanId}`}>{p.loanCode}</Link> },
                { header: "Cobrador", cell: (p) => p.collectorName ?? "—" },
                { header: "Monto", numeric: true, cell: (p) => money(p.amount) },
                { header: "Hora", cell: (p) => dateTime(p.paymentDate) },
              ]}
            />
          )}
        </QueryState>
      </Card>
    </div>
  );
}
