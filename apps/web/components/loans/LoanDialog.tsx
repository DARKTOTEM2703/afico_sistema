"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { fieldErrors, text } from "@/lib/forms";
import { isoDay, money } from "@/lib/format";
import { useDebounced } from "@/lib/hooks/useDebounced";
import { loanQuote } from "@/lib/loan-quote";
import { clientService } from "@/lib/services/client.service";
import { loanService } from "@/lib/services/loan.service";
import type { Frequency } from "@/lib/types/api.types";
import { CollectorSelect } from "./CollectorSelect";

export function LoanDialog({ onClose }: { onClose: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [search, setSearch] = useState("");
  const [terms, setTerms] = useState({ principal: "", rate: "20", installments: "26" });
  const term = useDebounced(search.trim());

  const clients = useQuery({
    queryKey: ["clients", term, 0, "picker"],
    queryFn: () => clientService.list(term),
    placeholderData: keepPreviousData,
  });
  const create = useMutation({
    mutationFn: loanService.create,
    onSuccess: async (loan) => {
      await queryClient.invalidateQueries({ queryKey: ["loans"] });
      router.push(`/admin/prestamos/${loan.id}`);
    },
  });
  const errors = fieldErrors(create.error);
  const quote = loanQuote(Number(terms.principal), Number(terms.rate), Number(terms.installments));

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    create.mutate({
      clientId: text(data, "clientId") ?? "",
      principalAmount: Number(terms.principal),
      interestRate: Number(terms.rate),
      frequency: text(data, "frequency") as Frequency,
      numberOfInstallments: Number(terms.installments),
      startDate: text(data, "startDate") ?? "",
      collectorId: text(data, "collectorId"),
    });
  };

  const amount = (key: keyof typeof terms) => ({
    type: "number",
    required: true,
    value: terms[key],
    onChange: (event: React.ChangeEvent<HTMLInputElement>) => setTerms((t) => ({ ...t, [key]: event.target.value })),
  });

  return (
    <Dialog title="Nuevo préstamo" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {create.isError && <Alert>{create.error.message}</Alert>}
        {clients.isError && <Alert>{clients.error.message}</Alert>}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="client-filter" label="Buscar cliente" filter type="search" autoComplete="off" autoFocus value={search} onChange={(e) => setSearch(e.target.value)} />
          <SelectField id="clientId" label="Cliente" required error={errors.clientId} defaultValue="">
            <option value="" disabled>
              {clients.data?.items.length === 0 ? "Sin resultados" : "Elige un cliente"}
            </option>
            {clients.data?.items.map((client) => (
              <option key={client.id} value={client.id}>
                {client.fullName} · {client.phone}
              </option>
            ))}
          </SelectField>
        </div>
        <div className="grid gap-4 sm:grid-cols-3">
          <TextField id="principalAmount" label="Capital" hint="De $100 a $100,000." min={100} max={100000} step="0.01" inputMode="decimal" {...amount("principal")} error={errors.principalAmount} />
          <TextField id="interestRate" label="Interés %" hint="Sobre el capital." min={0} max={100} step="0.01" inputMode="decimal" {...amount("rate")} error={errors.interestRate} />
          <TextField id="numberOfInstallments" label="Cuotas" hint="De 1 a 365." min={1} max={365} step={1} inputMode="numeric" {...amount("installments")} error={errors.numberOfInstallments} />
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField id="frequency" label="Frecuencia" hint="La diaria no cobra domingos." required defaultValue="DAILY">
            <option value="DAILY">Diaria</option>
            <option value="WEEKLY">Semanal</option>
            <option value="BIWEEKLY">Quincenal</option>
            <option value="MONTHLY">Mensual</option>
          </SelectField>
          <TextField id="startDate" label="Fecha del primer pago" hint="Hoy o después." type="date" required min={isoDay()} defaultValue={isoDay()} error={errors.startDate} />
        </div>
        <CollectorSelect id="collectorId" />

        <dl aria-live="polite" className="grid grid-cols-3 gap-3 rounded-lg bg-muted/60 p-4 text-sm">
          {[
            ["Interés", quote?.interest],
            ["Total a pagar", quote?.total],
            ["Cuota aprox.", quote?.installment],
          ].map(([label, value]) => (
            <div key={label}>
              <dt className="text-xs text-muted-foreground">{label}</dt>
              <dd className="mt-1 font-semibold tabular-nums">{value === undefined ? "—" : money(Number(value))}</dd>
            </div>
          ))}
        </dl>

        <div className="flex justify-end gap-2 pt-2">
          <Button variant="outline" onClick={onClose}>Cancelar</Button>
          <Button type="submit" busy={create.isPending}>Otorgar préstamo</Button>
        </div>
      </form>
    </Dialog>
  );
}
