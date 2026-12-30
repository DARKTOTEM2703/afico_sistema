"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert, QueryState } from "@/components/kit/feedback";
import { Card } from "@/components/kit/layout";
import { money } from "@/lib/format";
import { text } from "@/lib/forms";
import { simulationService } from "@/lib/services/simulation.service";

const CATEGORY = { NEGOCIO: "Operación del negocio", TECNICO: "Software (técnico)" } as const;

export function Expenses() {
  const queryClient = useQueryClient();
  const expenses = useQuery({ queryKey: ["simulation", "expenses"], queryFn: simulationService.expenses });
  const change = useMutation({
    mutationFn: (action: () => Promise<unknown>) => action(),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["simulation"] }),
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    change.mutate(() =>
      simulationService.addExpense({
        name: text(data, "expenseName") ?? "",
        category: data.get("category") === "TECNICO" ? "TECNICO" : "NEGOCIO",
        monthlyAmount: Number(data.get("monthlyAmount")),
      })
    );
    form.reset();
  };
  return (
    <Card className="space-y-4 p-5">
      <h2 className="text-base font-semibold">Gastos estimados (ESTIMACIÓN)</h2>
      <QueryState query={expenses} loading="Cargando gastos…" isEmpty={(rows) => rows.length === 0} empty="Sin gastos capturados.">
        {(rows) => (
          <ul className="divide-y divide-border text-sm">
            {rows.map((e) => (
              <li key={e.id} className="flex items-center justify-between gap-3 py-2">
                <span>
                  <span className="block font-medium">{e.name}</span>
                  <span className="text-xs text-muted-foreground">{CATEGORY[e.category]}</span>
                </span>
                <span className="flex items-center gap-3 tabular-nums">
                  {money(e.monthlyAmount)} al mes
                  <button type="button" className="text-xs underline underline-offset-4" onClick={() => change.mutate(() => simulationService.removeExpense(e.id))}>
                    Quitar
                  </button>
                </span>
              </li>
            ))}
          </ul>
        )}
      </QueryState>
      <form onSubmit={handleSubmit} className="grid gap-3 sm:grid-cols-2">
        <TextField id="expenseName" label="Concepto" required maxLength={120} />
        <SelectField id="category" label="Tipo" required>
          {Object.entries(CATEGORY).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </SelectField>
        <TextField id="monthlyAmount" label="Importe mensual" type="number" inputMode="decimal" required min={0} step="0.01" />
        <Button type="submit" variant="outline" busy={change.isPending} className="sm:col-span-2">Agregar gasto estimado</Button>
      </form>
      {change.isError && <Alert>{change.error.message}</Alert>}
    </Card>
  );
}
