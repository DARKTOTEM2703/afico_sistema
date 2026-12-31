"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { fieldErrors, text } from "@/lib/forms";
import { day, defaultFirstPayment, isoDay, latestFirstPayment, money, parseDay } from "@/lib/format";
import { useBusinessDate } from "@/lib/hooks/useBusinessDate";
import { useDebounced } from "@/lib/hooks/useDebounced";
import { clientService } from "@/lib/services/client.service";
import { loanService } from "@/lib/services/loan.service";
import type { Client, Frequency, InterestMethod, LoanTerms } from "@/lib/types/api.types";
import { CollectorSelect } from "./CollectorSelect";

export const METHOD_OPTIONS: Record<InterestMethod, string> = {
  AMORTIZED: "Cuota fija sobre saldos (tasa anual)",
  FLAT: "Cargo fijo sobre el capital (por todo el plazo)",
};

export function LoanDialog({ onClose }: { onClose: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { date: today, maxDaysToFirstPayment: maxDays } = useBusinessDate();
  const latest = latestFirstPayment(today, maxDays);
  const [search, setSearch] = useState("");
  // El cliente elegido se guarda aparte: buscar otro nombre no lo cambia
  const [client, setClient] = useState<Client | null>(null);
  // Sin tasa ni plazo propuestos: se capturan del acuerdo con el cliente
  const [form, setForm] = useState({ method: "AMORTIZED" as InterestMethod, principal: "", rate: "", length: "", frequency: "DAILY" as Frequency, start: null as string | null });
  const term = useDebounced(search.trim());
  const amortized = form.method === "AMORTIZED";
  // Sin fecha capturada, sobre saldos la pone el servidor (un periodo después); aquí solo se muestra
  const startDate = form.start || (amortized ? undefined : today);
  const earliest = parseDay(today);
  if (amortized) earliest.setDate(earliest.getDate() + 1);

  const terms: LoanTerms = {
    principalAmount: Number(form.principal),
    interestRate: Number(form.rate),
    frequency: form.frequency,
    interestMethod: form.method,
    [amortized ? "termMonths" : "numberOfInstallments"]: Number(form.length),
  };
  const complete = form.principal !== "" && form.rate !== "" && form.length !== "";
  const request = complete ? JSON.stringify({ ...terms, startDate }) : "";
  const settled = useDebounced(request);

  const clients = useQuery({
    queryKey: ["clients", term, 0, "picker"],
    queryFn: () => clientService.list(term),
    placeholderData: keepPreviousData,
  });
  // El servidor hace la cuenta con la misma fórmula del alta
  const preview = useQuery({
    queryKey: ["loans", "preview", settled, today],
    queryFn: () => loanService.preview(JSON.parse(settled)),
    enabled: settled !== "",
    retry: false,
  });
  const quote = settled === request ? preview.data : undefined;
  const found = clients.data?.items ?? [];
  const options = client && !found.some((c) => c.id === client.id) ? [client, ...found] : found;
  const sending = useRef(false);
  // Mismos datos, mismo identificador: reenviar tras una falla de red no crea un segundo préstamo
  const attempt = useRef<{ body: string; id: string } | null>(null);
  const create = useMutation({
    mutationFn: loanService.create,
    onError: () => {
      sending.current = false;
    },
    onSuccess: async (loan) => {
      await queryClient.invalidateQueries({ queryKey: ["loans"] });
      router.push(`/admin/prestamos/${loan.id}`);
    },
  });
  const errors = fieldErrors(create.error);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (sending.current) return; // el doble clic llega antes de que el botón se deshabilite
    sending.current = true;
    const data = new FormData(event.currentTarget);
    const loan = { ...terms, clientId: client?.id ?? "", startDate, collectorId: text(data, "collectorId") };
    const body = JSON.stringify(loan);
    if (attempt.current?.body !== body) attempt.current = { body, id: crypto.randomUUID() };
    create.mutate({ ...loan, requestId: attempt.current.id });
  };

  const bind = (key: keyof typeof form) => ({
    value: form[key] ?? "",
    onChange: (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
      const value = event.target.value;
      // La tasa y el plazo significan otra cosa con el otro método: se vuelven a capturar
      setForm((f) => ({ ...f, [key]: value, ...(key === "method" ? { rate: "", length: "" } : {}) }));
    },
  });

  return (
    <Dialog title="Nuevo préstamo" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {create.isError && <Alert>{create.error.message}</Alert>}
        {clients.isError && <Alert>{clients.error.message}</Alert>}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="client-filter" label="Buscar cliente" filter type="search" autoComplete="off" autoFocus value={search} onChange={(e) => setSearch(e.target.value)} onKeyDown={(e) => e.key === "Enter" && e.preventDefault()} />
          <SelectField id="clientId" label="Cliente" required error={errors.clientId} value={client?.id ?? ""} onChange={(e) => setClient(options.find((c) => c.id === e.target.value) ?? null)}>
            <option value="" disabled>
              {clients.data?.items.length === 0 ? "Sin resultados" : "Elige un cliente"}
            </option>
            {options.map((client) => (
              <option key={client.id} value={client.id}>
                {client.fullName} · {client.phone}
              </option>
            ))}
          </SelectField>
        </div>
        <SelectField id="interestMethod" label="Cómo se calcula el interés" required {...bind("method")}>
          {Object.entries(METHOD_OPTIONS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </SelectField>
        <div className="grid gap-4 sm:grid-cols-3">
          <TextField id="principalAmount" label="Capital" hint="De $100 a $100,000." type="number" required min={100} max={100000} step="0.01" inputMode="decimal" {...bind("principal")} error={errors.principalAmount} />
          <TextField id="interestRate" label={amortized ? "Tasa de interés anual (%)" : "Interés %"} hint={amortized ? "Solo sobre lo que se debe." : "Sobre el capital; no es anual."} type="number" required min={0} max={100} step="0.01" inputMode="decimal" {...bind("rate")} error={errors.interestRate} />
          <TextField id="length" label={amortized ? "Plazo en meses" : "Cuotas"} hint={amortized ? "Hasta 365 pagos." : "De 1 a 365."} type="number" required min={1} max={amortized ? 360 : 365} step={1} inputMode="numeric" {...bind("length")} error={errors.termMonths ?? errors.numberOfInstallments} />
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField id="frequency" label="Frecuencia" hint="La diaria no cobra domingos." required {...bind("frequency")}>
            <option value="DAILY">Diaria</option>
            <option value="WEEKLY">Semanal</option>
            <option value="BIWEEKLY">Quincenal</option>
            <option value="MONTHLY">Mensual</option>
          </SelectField>
          <TextField id="startDate" label="Fecha del primer pago" hint={`${amortized ? "Después de hoy: cada pago cobra un periodo de interés." : "Hoy o después."}${latest ? ` Máximo ${maxDays} días: hasta el ${day(latest)}.` : ""}`} type="date" required min={isoDay(earliest)} max={latest} {...bind("start")} value={form.start ?? defaultFirstPayment(today, form.frequency, form.method)} error={errors.startDate} />
        </div>
        <CollectorSelect id="collectorId" />

        <section aria-label="Vista previa" aria-live="polite" className="space-y-2 rounded-lg bg-muted/60 p-4 text-sm">
          <dl className="grid grid-cols-3 gap-3">
            {[
              ["Cuota", quote?.installmentAmount],
              ["Interés total", quote?.totalInterest],
              ["Total a pagar", quote?.totalPayable],
            ].map(([label, value]) => (
              <div key={label}>
                <dt className="text-xs text-muted-foreground">{label}</dt>
                <dd className="mt-1 font-semibold tabular-nums">{value === undefined ? "—" : money(Number(value))}</dd>
              </div>
            ))}
          </dl>
          {quote && (
            <p className="text-xs text-muted-foreground">
              {quote.installments} pagos, del {day(quote.firstDueDate)} al {day(quote.lastDueDate)}
              {quote.lastInstallmentAmount !== quote.installmentAmount && `; el último es de ${money(quote.lastInstallmentAmount)}`}.{" "}
              {quote.explanation} Es un cálculo con los datos capturados; no constituye una oferta.
            </p>
          )}
          {!quote && settled === request && preview.isError && <p role="alert" className="text-xs text-destructive">{preview.error.message}</p>}
        </section>

        <div className="flex justify-end gap-2 pt-2">
          <Button variant="outline" onClick={onClose}>Cancelar</Button>
          <Button type="submit" busy={create.isPending || create.isSuccess}>Otorgar préstamo</Button>
        </div>
      </form>
    </Dialog>
  );
}
