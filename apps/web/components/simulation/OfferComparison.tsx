"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Card } from "@/components/kit/layout";
import { ROUNDING } from "@/components/loans/PaymentBreakdown";
import { METHOD_OPTIONS } from "@/components/loans/LoanDialog";
import { FREQUENCY_LABELS, day, latestFirstPayment, money } from "@/lib/format";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { fieldErrors, text } from "@/lib/forms";
import { clientService } from "@/lib/services/client.service";
import { simulationService } from "@/lib/services/simulation.service";
import type { Frequency, InterestMethod, Rounding, SimulationInput } from "@/lib/types/api.types";

const OFFERS = ["A", "B"] as const;
const SCENARIOS = ["Optimista", "Normal", "Pesimista"] as const;

/** Los supuestos los escribe quien consulta: la pantalla no propone tasas ni morosidad. */
function read(data: FormData, today: string): SimulationInput {
  const number = (name: string) => Number(data.get(name));
  const offers = OFFERS.filter((o) => text(data, `principal${o}`) !== undefined).map((o) => {
    const interestMethod = data.get(`method${o}`) as InterestMethod;
    return {
      principal: number(`principal${o}`),
      interestRate: number(`rate${o}`),
      interestMethod,
      [interestMethod === "AMORTIZED" ? "termMonths" : "installments"]: number(`length${o}`),
      frequency: data.get(`frequency${o}`) as Frequency,
      // Vacío: sobre saldos el servidor usa un periodo después; con cargo fijo, hoy
      startDate: text(data, "startDate") ?? (interestMethod === "AMORTIZED" ? undefined : today),
    };
  });
  const scenarios = SCENARIOS.map((name) => ({
    name,
    uncollectedPercent: number(`uncollected${name}`),
    operatingCost: number(`cost${name}`),
    delayDays: number(`delay${name}`),
  }));
  const rate = text(data, "moratoryRate");
  const dayBasis = text(data, "dayBasis");
  const clientId = text(data, "clientId");
  return {
    offers,
    scenarios,
    moratory: rate === undefined ? undefined : {
      rate: Number(rate),
      ratePeriod: "ANNUAL",
      dayBasis: dayBasis === undefined ? null : Number(dayBasis),
      rounding: (text(data, "rounding") ?? null) as Rounding,
    },
    clientId: clientId === undefined ? undefined : Number(clientId),
  };
}

export function OfferComparison() {
  const [second, setSecond] = useState(false);
  const [methods, setMethods] = useState<Record<string, InterestMethod>>({ A: "AMORTIZED", B: "AMORTIZED" });
  const { date: today, maxDaysToFirstPayment: maxDays } = useBusinessDate();
  const latest = latestFirstPayment(today, maxDays);
  const clients = useQuery({ queryKey: ["clients", "options"], queryFn: () => clientService.list("", 0, 100) });
  const compare = useMutation({ mutationFn: simulationService.compare });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    compare.mutate(read(new FormData(event.currentTarget), today));
  };
  const result = compare.data;
  // El servidor nombra "offers[0].principal", "scenarios[2].operatingCost" o "moratory.rate"
  const errors = fieldErrors(compare.error);

  return (
    <Card className="space-y-4 p-5">
      <h2 className="text-base font-semibold">Evaluar y comparar ofertas</h2>
      <p className="text-sm text-muted-foreground">No crea préstamos. Todo resultado es una ESTIMACIÓN con los supuestos que escribas.</p>
      <form onSubmit={handleSubmit} className="space-y-5">
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField id="clientId" label="Cliente a evaluar">
            <option value="">Ninguno</option>
            {clients.data?.items.map((c) => <option key={c.id} value={c.id}>{c.fullName}</option>)}
          </SelectField>
          <TextField id="startDate" label="Fecha del primer pago" hint={`Vacío: un periodo después (sobre saldos) u hoy (cargo fijo).${latest ? ` Máximo ${maxDays} días: hasta el ${day(latest)}.` : ""}`} type="date" min={today} max={latest} />
        </div>
        {OFFERS.slice(0, second ? 2 : 1).map((o, index) => (
          <fieldset key={o} className="grid gap-3 sm:grid-cols-2">
            <legend className="mb-2 text-sm font-semibold">Oferta {o}</legend>
            <SelectField id={`method${o}`} label={`Cálculo ${o}`} required className="sm:col-span-2" value={methods[o]} onChange={(e) => setMethods((m) => ({ ...m, [o]: e.target.value as InterestMethod }))}>
              {Object.entries(METHOD_OPTIONS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </SelectField>
            <TextField id={`principal${o}`} label={`Capital ${o}`} type="number" required min={1} max={10000000} step="0.01" error={errors[`offers[${index}].principal`]} />
            <TextField id={`rate${o}`} label={methods[o] === "AMORTIZED" ? `Tasa anual % ${o}` : `Interés % ${o}`} type="number" required min={0} max={100} step="0.01" error={errors[`offers[${index}].interestRate`]} />
            <TextField id={`length${o}`} label={methods[o] === "AMORTIZED" ? `Plazo en meses ${o}` : `Cuotas ${o}`} type="number" required min={1} max={methods[o] === "AMORTIZED" ? 360 : 365} step={1} error={errors[`offers[${index}].termMonths`] ?? errors[`offers[${index}].installments`]} />
            <SelectField id={`frequency${o}`} label={`Frecuencia ${o}`} required>
              {Object.entries(FREQUENCY_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </SelectField>
          </fieldset>
        ))}
        <Button variant="outline" onClick={() => setSecond(!second)}>{second ? "Quitar oferta B" : "Comparar con otra oferta"}</Button>
        {SCENARIOS.map((name, index) => (
          <fieldset key={name} className="grid gap-3 sm:grid-cols-3">
            <legend className="mb-2 text-sm font-semibold">Escenario {name.toLowerCase()}</legend>
            <TextField id={`uncollected${name}`} label="% que no se cobra" type="number" required min={0} max={100} step="0.01" error={errors[`scenarios[${index}].uncollectedPercent`]} />
            <TextField id={`cost${name}`} label="Costo de operarlo" type="number" required min={0} max={10000000} step="0.01" error={errors[`scenarios[${index}].operatingCost`]} />
            <TextField id={`delay${name}`} label="Días de atraso por cuota" type="number" required min={0} max={365} step={1} error={errors[`scenarios[${index}].delayDays`]} />
          </fieldset>
        ))}
        <div className="grid gap-3 sm:grid-cols-2">
          <TextField id="moratoryRate" label="Tasa moratoria anual %" hint="Vacío: no se estima ingreso por mora." type="number" min={0} max={999.999999} step="any" error={errors["moratory.rate"]} />
          <SelectField id="dayBasis" label="Base de días">
            <option value="">Elegir</option>
            <option value="360">360</option>
            <option value="365">365</option>
          </SelectField>
          <SelectField id="rounding" label="Redondeo de la mora">
            <option value="">Elegir</option>
            {Object.entries(ROUNDING).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </SelectField>
        </div>
        <Button type="submit" busy={compare.isPending} className="w-full">Estimar</Button>
      </form>
      {compare.isError && <Alert>{compare.error.message}</Alert>}
      {result && (
        <div className="space-y-4 text-sm">
          {result.client && (
            <p>
              Historial del cliente: {result.client.loans} préstamos ({result.client.paidOff} liquidados, {result.client.open} abiertos
              con {money(result.client.openBalance)} de saldo), {result.client.overdueInstallments} cuotas vencidas, mayor atraso
              {" "}{result.client.maxDaysOverdue} días.
            </p>
          )}
          {result.offers.map((r, index) => (
            <div key={OFFERS[index]} className="space-y-2">
              <h3 className="font-semibold">Oferta {OFFERS[index]} · ESTIMACIÓN</h3>
              <p>
                Cuota {money(r.installmentAmount)} · interés {money(r.totalInterest)} · total {money(r.totalPayable)} · termina el {day(r.lastDueDate)}
              </p>
              <div className="overflow-x-auto">
                <table className="w-full text-right tabular-nums">
                  <thead className="text-xs text-muted-foreground">
                    <tr><th className="text-left">Escenario</th><th>Cobrado</th><th>Pérdida</th><th>Mora</th><th>Resultado</th></tr>
                  </thead>
                  <tbody>
                    {r.scenarios.map((s) => (
                      <tr key={s.scenario}>
                        <th scope="row" className="text-left font-normal">{s.scenario}</th>
                        <td>{money(s.expectedCollected)}</td>
                        <td>{money(s.expectedLoss)}</td>
                        <td>{money(s.moratoryIncome)}</td>
                        <td className="font-semibold">{money(s.estimatedResult)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ))}
          <ul className="list-disc pl-5 text-xs text-muted-foreground">
            {result.assumptions.map((a) => <li key={a}>Supuesto: {a}.</li>)}
          </ul>
        </div>
      )}
    </Card>
  );
}
