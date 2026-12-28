"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { Sparkles } from "lucide-react";
import { Button } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Card } from "@/components/kit/layout";
import { dateTime } from "@/lib/format";
import { insightsService } from "@/lib/services/insights.service";

const Section = ({ title, items }: { title: string; items: string[] }) =>
  items.length > 0 && (
    <div>
      <h3 className="text-sm font-medium text-muted-foreground">{title}</h3>
      <ul className="mt-2 list-disc space-y-1.5 pl-5 text-sm">
        {items.map((item) => (
          <li key={item}>{item}</li>
        ))}
      </ul>
    </div>
  );

/** Resumen redactado por IA. No aparece si el servidor no tiene la clave configurada. */
export function PortfolioSummary() {
  const status = useQuery({ queryKey: ["insights", "status"], queryFn: insightsService.status, staleTime: Infinity });
  const summary = useMutation({ mutationFn: insightsService.summarize });
  if (!status.data?.enabled) return null;

  const { data } = summary;
  return (
    <Card className="space-y-4 p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-semibold">Resumen con IA</h2>
          <p className="mt-1 text-sm text-muted-foreground">Usa solo los totales de la cartera, sin datos de clientes.</p>
        </div>
        <Button variant="outline" onClick={() => summary.mutate()} busy={summary.isPending}>
          <Sparkles className="h-4 w-4" aria-hidden="true" />
          {summary.isPending ? "Generando…" : data ? "Actualizar" : "Generar resumen"}
        </Button>
      </div>
      {summary.isError && <Alert>{summary.error.message}</Alert>}
      <div aria-live="polite">
        {data && (
          <div className="space-y-4">
            <p className="text-lg font-medium text-pretty">{data.headline}</p>
            <div className="grid gap-6 md:grid-cols-2">
              <Section title="Hallazgos" items={data.findings} />
              <Section title="Acciones sugeridas" items={data.actions} />
            </div>
            <p className="text-xs text-muted-foreground">
              La IA puede equivocarse: confirma antes de decidir. Generado: {dateTime(data.generatedAt)}
              {data.omitted > 0 && ` · Se omitieron frases con cifras que no coinciden con los datos: ${data.omitted}`}
            </p>
          </div>
        )}
      </div>
    </Card>
  );
}
