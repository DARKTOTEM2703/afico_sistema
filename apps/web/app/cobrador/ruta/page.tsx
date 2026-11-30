"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { MapPin, Navigation, QrCode, Phone } from "lucide-react";
import { fetchDailyRoute, type ClientStop, type RouteData } from "@/lib/services/route.service";
import { useAuth } from "@/lib/hooks/useAuth";

const STATUS_STYLES: Record<ClientStop["status"], string> = {
  AL_CORRIENTE: "bg-emerald-500/15 text-emerald-500",
  ATRASADO: "bg-amber-500/15 text-amber-500",
  MUY_ATRASADO: "bg-rose-500/15 text-rose-500",
};

const STATUS_LABELS: Record<ClientStop["status"], string> = {
  AL_CORRIENTE: "Al corriente",
  ATRASADO: "Atrasado",
  MUY_ATRASADO: "Mora alta",
};

export default function CobradorRutaPage() {
  const { user } = useAuth();
  const [routeData, setRouteData] = useState<RouteData | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchDailyRoute()
      .then(setRouteData)
      .catch(() => setRouteData(null))
      .finally(() => setLoading(false));
  }, []);

  const openMaps = (stop: ClientStop) => {
    if (!stop.location) return;
    const { latitude, longitude } = stop.location;
    window.open(
      `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`,
      "_blank"
    );
  };

  if (loading) {
    return (
      <div role="status" className="p-6 text-center text-sm text-muted-foreground">
        Cargando ruta del día...
      </div>
    );
  }

  return (
    <div className="space-y-4 p-4">
      <div className="rounded-xl border border-border bg-card p-5 shadow-xs space-y-4">
        <div>
          <p className="text-xs text-muted-foreground">Ruta del día</p>
          <h1 className="text-xl font-semibold text-foreground">
            {user?.fullName || user?.email || "Cobrador"}
          </h1>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div className="rounded-lg border border-border bg-muted/40 p-3.5">
            <p className="text-[11px] font-medium text-muted-foreground">POR COBRAR</p>
            <p className="mt-1 text-xl font-semibold text-foreground tabular-nums">
              ${(routeData?.totalToCollect ?? 0).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
            </p>
          </div>
          <div className="rounded-lg border border-border bg-muted/40 p-3.5">
            <p className="text-[11px] font-medium text-muted-foreground">CLIENTES</p>
            <p className="mt-1 text-xl font-semibold text-foreground tabular-nums">
              {routeData?.totalClients ?? 0}
              {(routeData?.overdueClients ?? 0) > 0 && (
                <span className="ml-1.5 text-xs font-normal text-rose-500">
                  ({routeData!.overdueClients} atrasados)
                </span>
              )}
            </p>
          </div>
        </div>
      </div>

      <div className="space-y-3">
        {!routeData || routeData.clients.length === 0 ? (
          <div className="rounded-xl border border-border bg-card p-8 text-center text-sm text-muted-foreground">
            No hay cobros pendientes en tu ruta.
          </div>
        ) : (
          routeData.clients.map((stop) => {
            const query = new URLSearchParams({
              clientId: stop.id,
              loanId: stop.loanId,
              amount: String(stop.amountToCollect),
              ...(stop.location
                ? {
                    clientLat: String(stop.location.latitude),
                    clientLng: String(stop.location.longitude),
                  }
                : {}),
            });
            return (
              <div
                key={`${stop.id}-${stop.loanId}`}
                className="space-y-3 rounded-xl border border-border bg-card p-4 shadow-xs"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h2 className="font-semibold text-foreground">{stop.clientName}</h2>
                    <p className="mt-0.5 flex items-center gap-1 text-xs text-muted-foreground">
                      <MapPin className="h-3.5 w-3.5 shrink-0" />
                      <span>{stop.address}</span>
                    </p>
                    {stop.phone && (
                      <a
                        href={`tel:${stop.phone}`}
                        className="mt-1 inline-flex items-center gap-1 text-xs text-accent hover:underline"
                      >
                        <Phone className="h-3 w-3" />
                        <span>{stop.phone}</span>
                      </a>
                    )}
                  </div>
                  <span
                    className={`shrink-0 rounded-full px-2.5 py-0.5 text-[11px] font-medium ${STATUS_STYLES[stop.status]}`}
                  >
                    {STATUS_LABELS[stop.status]}
                  </span>
                </div>

                <div className="flex items-center justify-between border-t border-border pt-3">
                  <div>
                    <p className="text-[11px] text-muted-foreground">Monto sugerido</p>
                    <p className="text-base font-semibold text-foreground tabular-nums">
                      ${stop.amountToCollect.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {stop.location && (
                      <button
                        type="button"
                        onClick={() => openMaps(stop)}
                        aria-label={`Abrir mapa hacia ${stop.clientName}`}
                        className="inline-flex items-center gap-1 rounded-lg border border-border px-3 py-2 text-xs font-medium text-foreground hover:bg-muted"
                      >
                        <Navigation className="h-3.5 w-3.5" />
                        <span>Mapa</span>
                      </button>
                    )}
                    <Link
                      href={`/cobrador/scan-qr?${query.toString()}`}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-primary px-3.5 py-2 text-xs font-semibold text-primary-foreground hover:opacity-90"
                    >
                      <QrCode className="h-3.5 w-3.5" />
                      <span>Cobrar</span>
                    </Link>
                  </div>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
