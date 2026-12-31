"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { TextField } from "@/components/kit/controls";
import { Alert, Badge, QueryState, type Tone } from "@/components/kit/feedback";
import { Card, PageHeader } from "@/components/kit/layout";
import { Expenses } from "@/components/simulation/Expenses";
import { OfferComparison } from "@/components/simulation/OfferComparison";
import { SimulatedDateCard } from "@/components/simulation/SimulatedDate";
import { day, money } from "@/lib/format";
import { useAuth } from "@/lib/hooks/useAuth";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { simulationService } from "@/lib/services/simulation.service";
import { staffService } from "@/lib/services/staff.service";
import type { SimulationIndicator } from "@/lib/types/api.types";

const NATURE: Record<SimulationIndicator["nature"], [Tone, string]> = {
  SIMULADO: ["neutral", "Simulado"],
  PROYECTADO: ["warning", "Proyectado"],
  ESTIMACION: ["warning", "ESTIMACIÓN"],
};

function Indicator({ item }: { item: SimulationIndicator }) {
  return (
    <Card className="space-y-2 p-5">
      <div className="flex items-start justify-between gap-2">
        <h2 className="text-sm text-muted-foreground">{item.label}</h2>
        <Badge tone={NATURE[item.nature][0]}>{NATURE[item.nature][1]}</Badge>
      </div>
      <p className="text-2xl font-semibold">{money(item.total)}</p>
      <details className="text-xs text-muted-foreground">
        <summary className="cursor-pointer">Desglose ({item.lines.length})</summary>
        <p className="mt-2">{item.formula}.</p>
        <ul className="mt-2 max-h-56 space-y-1 overflow-y-auto">
          {item.lines.map((line, index) => (
            <li key={index} className="flex justify-between gap-3">
              <span>
                {line.reference} · {line.detail}
                {line.date && ` · ${day(line.date)}`}
              </span>
              <span className="tabular-nums">{money(line.amount)}</span>
            </li>
          ))}
        </ul>
      </details>
    </Card>
  );
}

export default function FinancePage() {
  const { user } = useAuth();
  const { date: today } = useBusinessDate();
  const [range, setRange] = useState({ from: "", to: "" }); // vacío: del primer día del mes a la fecha en uso
  const from = range.from || today.slice(0, 8) + "01";
  const to = range.to || today;
  const [collectorId, setCollectorId] = useState("");
  const collectors = useQuery({ queryKey: ["collectors"], queryFn: staffService.activeCollectors });
  const board = useQuery({
    queryKey: ["simulation", "dashboard", from, to, collectorId],
    queryFn: () => simulationService.dashboard(from, to, collectorId),
    placeholderData: keepPreviousData,
  });

  return (
    <div className="space-y-6">
      <PageHeader title="Simulación financiera" subtitle="Cartera ficticia. Nada de esto es dinero real." />
      {user?.role === "ADMIN" && <SimulatedDateCard />}
      <div className="grid gap-3 sm:grid-cols-3">
        <TextField id="from" label="Desde" type="date" filter value={from} max={to} onChange={(e) => setRange((r) => ({ ...r, from: e.target.value }))} />
        <TextField id="to" label="Hasta" type="date" filter value={to} min={from} onChange={(e) => setRange((r) => ({ ...r, to: e.target.value }))} />
        <div className="space-y-1.5">
          <label htmlFor="collector-filter" className="block text-sm font-medium">Cobrador</label>
          <select
            id="collector-filter"
            className="block min-h-11 w-full rounded-lg border border-input bg-background px-3.5 text-sm"
            value={collectorId}
            onChange={(e) => setCollectorId(e.target.value)}
          >
            <option value="">Toda la cartera</option>
            {collectors.data?.map((c) => <option key={c.id} value={c.id}>{c.fullName}</option>)}
          </select>
        </div>
      </div>
      <QueryState query={board} loading="Calculando…">
        {(b) => (
          <div className="space-y-4">
            <Alert tone="warning">Importes reales: ninguno. {b.real.note}.</Alert>
            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
              {b.indicators.map((item) => <Indicator key={item.key} item={item} />)}
            </div>
            {b.notes.map((note) => <p key={note} className="text-sm text-muted-foreground">{note}.</p>)}
          </div>
        )}
      </QueryState>
      <div className="grid gap-6 xl:grid-cols-2">
        <OfferComparison />
        <Expenses />
      </div>
    </div>
  );
}
