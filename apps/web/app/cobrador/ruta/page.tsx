"use client";

import { useQuery } from "@tanstack/react-query";
import { MapPin, Navigation, Phone, Wallet } from "lucide-react";
import Link from "next/link";
import { buttonClass } from "@/components/kit/controls";
import { DelinquencyBadge, QueryState } from "@/components/kit/feedback";
import { Card, PageHeader, Stat } from "@/components/kit/layout";
import { money } from "@/lib/format";
import { useAuth } from "@/lib/hooks/useAuth";
import { netAmount } from "@/lib/payment-labels";
import { loanService } from "@/lib/services/loan.service";
import { paymentService } from "@/lib/services/payment.service";
import { mapsUrl, planRoute, type PlannedStop } from "@/lib/services/route.service";

function StopCard({ stop, showCollector }: { stop: PlannedStop; showCollector: boolean }) {
  const map = mapsUrl(stop);
  const why = stop.daysOverdue > 0 ? stop.reasons.slice(1) : stop.reasons; // la etiqueta ya dice los días de atraso
  return (
    <li className="flex flex-col justify-between gap-4 rounded-xl border border-border bg-card p-5 shadow-xs">
      <div className="space-y-2">
        <div className="flex items-start justify-between gap-2">
          <h2 className="font-semibold">{stop.clientName}</h2>
          <DelinquencyBadge status={stop.paymentStatus} days={stop.daysOverdue} />
        </div>
        {why.length > 0 && <p className="text-sm">{why.join(" · ")}</p>}
        <p className="flex items-start gap-1.5 text-sm text-muted-foreground">
          <MapPin className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
          {stop.address ?? "Sin dirección registrada"}
        </p>
        {showCollector && <p className="text-xs text-muted-foreground">Cobrador: {stop.collectorName ?? "sin asignar"}</p>}
      </div>
      <div className="space-y-3 border-t border-border pt-3">
        <div className="flex items-baseline justify-between gap-3">
          <span className="text-sm text-muted-foreground">Por cobrar</span>
          <span className="text-lg font-semibold tabular-nums">{money(stop.suggested)}</span>
        </div>
        <div className="flex gap-2">
          {stop.phone && (
            <a href={`tel:${stop.phone}`} aria-label={`Llamar a ${stop.clientName}`} className={buttonClass("outline", "min-h-12")}>
              <Phone className="h-4 w-4" aria-hidden="true" />
            </a>
          )}
          {map && (
            <a href={map} target="_blank" rel="noopener noreferrer" aria-label={`Cómo llegar con ${stop.clientName}`} className={buttonClass("outline", "min-h-12")}>
              <Navigation className="h-4 w-4" aria-hidden="true" />
            </a>
          )}
          <Link href={`/cobrador/cobrar/${stop.loanId}`} aria-label={`Cobrar a ${stop.clientName}`} className={buttonClass("primary", "min-h-12 flex-1")}>
            <Wallet className="h-4 w-4" aria-hidden="true" />
            Cobrar
          </Link>
        </div>
      </div>
    </li>
  );
}

export default function CobradorRutaPage() {
  const { user } = useAuth();
  const route = useQuery({ queryKey: ["loans", "route"], queryFn: loanService.route, select: planRoute });

  const collected = useQuery({ queryKey: ["payments", "mine"], queryFn: paymentService.mineToday });
  const cash = collected.data?.filter((p) => p.paymentMethod === "EFECTIVO").reduce((sum, p) => sum + p.amount - (p.cashDeducted ?? 0), 0);
  const deducted = collected.data?.some((p) => p.paymentMethod === "EFECTIVO" && p.cashDeducted);

  return (
    <div className="space-y-6">
      <PageHeader title="Ruta del día" subtitle={user?.fullName} />
      <QueryState query={route} loading="Cargando tu ruta…">
        {({ stops, toCollect, late }) => (
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
              <Stat label="Por cobrar" value={money(toCollect)} />
              <Stat label="Visitas" value={stops.length} detail={`${late} con atraso`} />
              <Stat
                label="Cobraste hoy"
                value={collected.data ? money(collected.data.reduce((sum, p) => sum + netAmount(p), 0)) : "—"}
                detail={collected.isError ? "No se pudo consultar" : `${collected.data?.filter((p) => p.status === "COMPLETED").length ?? 0} pagos`}
              />
              <Stat label="Efectivo por entregar" value={cash === undefined ? "—" : money(cash)} detail={deducted ? "Sin lo que devolviste o se capturó por error" : "Cobros de hoy en efectivo"} />
            </div>
            {stops.length === 0 ? (
              <Card className="p-10 text-center text-sm text-muted-foreground">No tienes cobros pendientes hoy.</Card>
            ) : (
              <ul className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
                {stops.map((stop) => (
                  <StopCard key={stop.loanId} stop={stop} showCollector={user?.role !== "COBRADOR"} />
                ))}
              </ul>
            )}
          </div>
        )}
      </QueryState>
    </div>
  );
}
