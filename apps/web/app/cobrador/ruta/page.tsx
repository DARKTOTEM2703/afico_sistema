"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { MapPin, Navigation, QrCode, Phone } from "lucide-react";
import { fetchDailyRoute, type ClientStop, type RouteData } from "@/lib/services/route.service";
import { useAuth } from "@/lib/hooks/useAuth";

const STATUS_STYLES: Record<ClientStop["status"], string> = {
  AL_CORRIENTE: "bg-emerald-50 text-emerald-700",
  ATRASADO: "bg-amber-50 text-amber-700",
  MUY_ATRASADO: "bg-rose-50 text-rose-700",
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
      <div className="p-6 text-center text-sm text-slate-500">Cargando ruta del día...</div>
    );
  }

  return (
    <div>
      {/* Header */}
      <div className="bg-[#0B2B48] px-5 pt-6 pb-7 text-white">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs text-slate-300">Ruta del día</p>
            <h1 className="text-xl font-semibold">
              {user?.fullName || user?.email || "Cobrador"}
            </h1>
          </div>
          <span className="rounded-md bg-[#D99B4E] px-2.5 py-1 text-xs font-bold text-[#0B2B48]">
            AFICO
          </span>
        </div>

        <div className="mt-5 grid grid-cols-2 gap-3">
          <div className="rounded-lg border border-white/10 bg-white/5 p-3.5">
            <p className="text-[11px] font-medium text-slate-300">POR COBRAR</p>
            <p className="mt-1 text-xl font-semibold tabular-nums">
              ${(routeData?.totalToCollect ?? 0).toLocaleString("es-MX", { minimumFractionDigits: 2 })}
            </p>
          </div>
          <div className="rounded-lg border border-white/10 bg-white/5 p-3.5">
            <p className="text-[11px] font-medium text-slate-300">CLIENTES</p>
            <p className="mt-1 text-xl font-semibold tabular-nums">
              {routeData?.totalClients ?? 0}
              {(routeData?.overdueClients ?? 0) > 0 && (
                <span className="ml-1.5 text-xs font-normal text-rose-300">
                  ({routeData!.overdueClients} atrasados)
                </span>
              )}
            </p>
          </div>
        </div>
      </div>

      {/* Stops */}
      <div className="space-y-3 p-4">
        {!routeData || routeData.clients.length === 0 ? (
          <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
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
                className="rounded-xl border border-slate-200 bg-white p-4 space-y-3"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="font-semibold text-slate-900">{stop.clientName}</h3>
                    <p className="mt-0.5 flex items-center gap-1 text-xs text-slate-500">
                      <MapPin className="h-3.5 w-3.5 shrink-0" />
                      <span>{stop.address}</span>
                    </p>
                    {stop.phone && (
                      <a
                        href={`tel:${stop.phone}`}
                        className="mt-1 inline-flex items-center gap-1 text-xs text-[#0B2B48] hover:underline"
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

                <div className="flex items-center justify-between border-t border-slate-100 pt-3">
                  <div>
                    <p className="text-[11px] text-slate-500">Monto sugerido</p>
                    <p className="text-base font-semibold text-slate-900 tabular-nums">
                      ${stop.amountToCollect.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {stop.location && (
                      <button
                        type="button"
                        onClick={() => openMaps(stop)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                      >
                        <Navigation className="h-3.5 w-3.5" />
                        <span>Mapa</span>
                      </button>
                    )}
                    <Link
                      href={`/cobrador/scan-qr?${query.toString()}`}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-[#0B2B48] px-3.5 py-2 text-xs font-medium text-white hover:bg-[#0B2B48]/90"
                    >
                      <QrCode className="h-3.5 w-3.5 text-[#D99B4E]" />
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
