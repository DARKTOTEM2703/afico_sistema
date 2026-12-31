"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { FormEvent } from "react";
import { Button, TextField } from "@/components/kit/controls";
import { Alert, QueryState } from "@/components/kit/feedback";
import { Card } from "@/components/kit/layout";
import { day } from "@/lib/format";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { simulationService } from "@/lib/services/simulation.service";

/** Aviso en todas las pantallas del personal mientras la fecha de negocio no sea la real. */
export function SimulatedDateNotice() {
  const { date, simulated } = useBusinessDate();
  if (!simulated) return null;
  return (
    <p role="status" className="border-b border-sky-500/40 bg-sky-500/15 px-4 py-1.5 text-center text-xs font-medium">
      Fecha simulada: {day(date)}. Vencimientos, mora y pagos se calculan con esta fecha.
    </p>
  );
}

/** Solo administración: adelantar la fecha para ver cómo evoluciona la cartera, y regresar a la real. */
export function SimulatedDateCard() {
  const queryClient = useQueryClient();
  const state = useQuery({ queryKey: ["simulation", "date"], queryFn: simulationService.date });
  const move = useMutation({
    mutationFn: (date: string | null) => (date ? simulationService.setDate(date) : simulationService.resetDate()),
    onSuccess: () => queryClient.invalidateQueries(), // cambia cuánto debe cada quien: nada en caché sirve
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    move.mutate(String(new FormData(event.currentTarget).get("businessDate")));
  };

  return (
    <Card className="space-y-3 p-5">
      <h2 className="text-base font-semibold">Fecha simulada</h2>
      <p className="text-sm text-muted-foreground">
        Adelanta la fecha para probar vencimientos, mora y semáforo. No cambia sesiones, contraseñas ni el registro de
        quién hizo cada cosa.
      </p>
      <QueryState query={state} loading="Cargando…">
        {(s) => (
          <div className="space-y-3 text-sm">
            <p>
              Fecha real: <strong>{day(s.realDate)}</strong>
              <br />
              Fecha en uso: <strong>{day(s.businessDate)}</strong>
            </p>
            <form key={s.businessDate} onSubmit={handleSubmit} className="flex flex-wrap items-end gap-2">
              <TextField id="businessDate" label="Nueva fecha" type="date" required min={s.realDate} defaultValue={s.businessDate} />
              <Button type="submit" busy={move.isPending}>Cambiar fecha</Button>
              {s.simulated && (
                <Button variant="outline" busy={move.isPending} onClick={() => move.mutate(null)}>
                  Volver a la fecha real
                </Button>
              )}
            </form>
            {s.futurePayments > 0 && (
              <Alert tone="warning">
                Hay {s.futurePayments} {s.futurePayments === 1 ? "pago registrado" : "pagos registrados"} con fecha
                posterior a la real. Se conservan y siguen abonados al préstamo; para quitarlos, solicita su reembolso.
              </Alert>
            )}
            {move.isError && <Alert>{move.error.message}</Alert>}
          </div>
        )}
      </QueryState>
    </Card>
  );
}
