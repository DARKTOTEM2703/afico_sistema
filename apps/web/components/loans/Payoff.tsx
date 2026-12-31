"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Button, SelectField } from "@/components/kit/controls";
import { Alert, QueryState } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { money } from "@/lib/format";
import { text } from "@/lib/forms";
import { loanService } from "@/lib/services/loan.service";
import type { Loan, PayoffQuote } from "@/lib/types/api.types";

/** La misma cuenta al liquidar y al refinanciar. */
export function PayoffLines({ quote }: { quote: PayoffQuote }) {
  const rows: [label: string, value: string, strong?: boolean][] = [
    ["Capital pendiente", money(quote.principal)],
    ["Interés vencido sin pagar", money(quote.interestOverdue)],
    ["Interés del periodo en curso, por días", money(quote.interestCurrent)],
    ["Interés moratorio pendiente", money(quote.moratory)],
    ["Saldo a favor", `− ${money(quote.credit)}`],
    ["Saldo para liquidar hoy", money(quote.amount), true],
  ];
  return (
    <div className="space-y-2">
      <dl className="space-y-1.5">
        {rows.map(([label, value, strong]) => (
          <div key={label} className={`flex justify-between gap-4 ${strong ? "border-t border-border pt-1.5 font-semibold" : ""}`}>
            <dt>{label}</dt>
            <dd className="tabular-nums">{value}</dd>
          </div>
        ))}
      </dl>
      <p className="text-muted-foreground">
        No se cobran {money(quote.interestNotCharged)} de interés que todavía no se genera.
      </p>
    </div>
  );
}

export const usePayoffQuote = (loanId: string, enabled: boolean) =>
  useQuery({ queryKey: ["loans", loanId, "payoff"], queryFn: () => loanService.payoff(loanId), enabled, gcTime: 0 });

export function PayoffDialog({ loan, onClose }: { loan: Loan; onClose: () => void }) {
  const queryClient = useQueryClient();
  const quote = usePayoffQuote(loan.id, true);
  // El mismo identificador en los reintentos: un doble envío no cobra dos veces
  const [temporaryId] = useState(() => crypto.randomUUID());
  const pay = useMutation({
    mutationFn: (input: { amount: number; paymentMethod: string }) => loanService.payOff(loan.id, { ...input, temporaryId }),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["loans"] }),
        queryClient.invalidateQueries({ queryKey: ["payments"] }),
      ]);
      onClose();
    },
    onError: () => quote.refetch(),
  });

  return (
    <Dialog title={`Liquidar ${loan.loanCode} hoy`} onClose={onClose}>
      <div className="space-y-4 text-sm">
        {pay.isError && <Alert>{pay.error.message}</Alert>}
        <QueryState query={quote} loading="Calculando…">
          {(q) => (
            <form
              className="space-y-4"
              onSubmit={(event: FormEvent<HTMLFormElement>) => {
                event.preventDefault();
                const data = new FormData(event.currentTarget);
                pay.mutate({ amount: q.amount, paymentMethod: text(data, "paymentMethod") ?? "EFECTIVO" });
              }}
            >
              <PayoffLines quote={q} />
              <SelectField id="paymentMethod" label="Forma de pago" required defaultValue="EFECTIVO">
                <option value="EFECTIVO">Efectivo</option>
                <option value="TRANSFERENCIA">Transferencia</option>
                <option value="CHEQUE">Cheque</option>
              </SelectField>
              <Alert tone="warning">
                Confirma solo si ya recibiste {money(q.amount)}. Se registra el pago y el préstamo queda liquidado.
              </Alert>
              <div className="flex justify-end gap-2">
                <Button variant="outline" onClick={onClose}>Cancelar</Button>
                <Button type="submit" busy={pay.isPending}>Liquidar hoy</Button>
              </div>
            </form>
          )}
        </QueryState>
      </div>
    </Dialog>
  );
}
