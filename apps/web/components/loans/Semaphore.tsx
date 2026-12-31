"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { Button, TextField } from "@/components/kit/controls";
import { Alert, DELINQUENCY, Badge } from "@/components/kit/feedback";
import { Card, DataTable, Dialog } from "@/components/kit/layout";
import { money } from "@/lib/format";
import { useAuth } from "@/lib/hooks/useAuth";
import { loanService } from "@/lib/services/loan.service";
import type { Dashboard, DelinquencyRanges } from "@/lib/types/api.types";

const rangeText = (level: keyof typeof DELINQUENCY, r: DelinquencyRanges) =>
  ({
    AL_CORRIENTE: "0 días",
    ATRASADO: `1 a ${r.recentMaxDays} días`,
    MUY_ATRASADO: `${r.recentMaxDays + 1} a ${r.followUpMaxDays} días`,
    PROLONGADO: `${r.followUpMaxDays + 1} días o más`,
  })[level];

function RangesDialog({ ranges, onClose }: { ranges: DelinquencyRanges; onClose: () => void }) {
  const queryClient = useQueryClient();
  const save = useMutation({
    mutationFn: loanService.saveRanges,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["loans"] });
      onClose();
    },
  });
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    save.mutate({ recentMaxDays: Number(data.get("recentMaxDays")), followUpMaxDays: Number(data.get("followUpMaxDays")) });
  };
  return (
    <Dialog title="Rangos del semáforo" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <p className="text-sm text-muted-foreground">Solo cambian los colores y la prioridad de cobro. No cambian cargos ni saldos.</p>
        <TextField id="recentMaxDays" label="Atraso reciente: hasta el día" type="number" required min={1} max={365} step={1} defaultValue={ranges.recentMaxDays} />
        <TextField id="followUpMaxDays" label="Requiere seguimiento: hasta el día" hint="Después de este día es morosidad prolongada." type="number" required min={2} max={3650} step={1} defaultValue={ranges.followUpMaxDays} />
        {save.isError && <Alert>{save.error.message}</Alert>}
        <Button type="submit" busy={save.isPending} className="w-full">Guardar rangos</Button>
      </form>
    </Dialog>
  );
}

export function Semaphore({ dashboard }: { dashboard: Dashboard }) {
  const { user } = useAuth();
  const [editing, setEditing] = useState(false);
  const { levels, late } = dashboard.semaforo;
  return (
    <Card className="overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border px-5 py-4">
        <h2 className="text-base font-semibold">Semáforo de atraso</h2>
        {user?.role === "ADMIN" && <Button variant="outline" onClick={() => setEditing(true)}>Cambiar rangos</Button>}
      </div>
      <ul className="grid gap-4 p-5 sm:grid-cols-2 xl:grid-cols-4">
        {levels.map(({ level, loans }) => (
          <li key={level} className="space-y-1">
            <Badge tone={DELINQUENCY[level][0]}>{DELINQUENCY[level][1]}</Badge>
            <p className="text-2xl font-semibold">{loans}</p>
            <p className="text-xs text-muted-foreground">{rangeText(level, dashboard.rangos)}</p>
          </li>
        ))}
      </ul>
      {late.length > 0 && (
        <div className="border-t border-border">
          <p className="px-5 pt-3 text-xs text-muted-foreground">
            Los {late.length} con más días de atraso. La lista completa está en Préstamos → Con atraso.
          </p>
          <DataTable
            label="Préstamos con más atraso"
            rows={late}
            rowKey={(l) => l.loanId}
            columns={[
              { header: "Cliente", cell: (l) => <Link className="underline underline-offset-4" href={`/admin/prestamos/${l.loanId}`}>{l.clientName}</Link> },
              { header: "Préstamo", cell: (l) => l.loanCode },
              { header: "Atraso", cell: (l) => <Badge tone={DELINQUENCY[l.level][0]}>{l.daysOverdue > 0 ? `${l.daysOverdue} ${l.daysOverdue === 1 ? "día" : "días"}` : "Vencido"}</Badge> },
              { header: "Saldo", numeric: true, cell: (l) => money(l.balance) },
            ]}
          />
        </div>
      )}
      {editing && <RangesDialog ranges={dashboard.rangos} onClose={() => setEditing(false)} />}
    </Card>
  );
}
