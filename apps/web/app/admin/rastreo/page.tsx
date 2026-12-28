"use client";

import { useQuery } from "@tanstack/react-query";
import { MapPin, RefreshCw } from "lucide-react";
import { Button } from "@/components/kit/controls";
import { QueryState } from "@/components/kit/feedback";
import { Card, PageHeader } from "@/components/kit/layout";
import { dateTime } from "@/lib/format";
import { staffService } from "@/lib/services/staff.service";

export default function AdminRastreoPage() {
  const positions = useQuery({ queryKey: ["gps"], queryFn: staffService.positions, refetchInterval: 60_000 });
  return (
    <div className="space-y-6">
      <PageHeader title="Rastreo" subtitle="Última ubicación de cada cobrador mientras usa la app. Se actualiza cada minuto.">
        <Button variant="outline" onClick={() => positions.refetch()} disabled={positions.isFetching}>
          <RefreshCw className={`h-4 w-4 ${positions.isFetching ? "animate-spin" : ""}`} aria-hidden="true" />
          Actualizar
        </Button>
      </PageHeader>
      <Card className="overflow-hidden">
        <QueryState
          query={positions}
          loading="Consultando ubicaciones…"
          isEmpty={(rows) => rows.length === 0}
          empty="Ningún cobrador ha compartido su ubicación."
        >
          {(rows) => (
            <ul className="divide-y divide-border">
              {rows.map((row) => (
                <li key={row.collectorId} className="flex flex-wrap items-center justify-between gap-3 p-5">
                  <div>
                    <p className="font-medium">{row.collectorName}</p>
                    <p className="text-sm text-muted-foreground">
                      {dateTime(row.updatedAt)}
                      {row.accuracy != null && ` · precisión de ${Math.round(row.accuracy)} m`}
                    </p>
                  </div>
                  <a
                    href={`https://www.google.com/maps/search/?api=1&query=${row.latitude},${row.longitude}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex min-h-10 items-center gap-1.5 text-sm underline underline-offset-4"
                  >
                    <MapPin className="h-4 w-4" aria-hidden="true" />
                    Ver a {row.collectorName} en el mapa
                  </a>
                </li>
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  );
}
