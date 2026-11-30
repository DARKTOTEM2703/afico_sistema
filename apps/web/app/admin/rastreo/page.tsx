"use client";

import { useEffect, useState } from "react";
import apiService from "@/lib/services/api.service";
import { MapPin, RefreshCw } from "lucide-react";

interface CollectorLocation {
  collectorId?: number;
  collectorName?: string;
  latitude?: number;
  longitude?: number;
  updatedAt?: string;
}

export default function AdminRastreoPage() {
  const [locations, setLocations] = useState<CollectorLocation[]>([]);
  const [loading, setLoading] = useState(true);

  const load = () => {
    setLoading(true);
    apiService
      .get<CollectorLocation[]>("/gps/collectors")
      .then((rows) => setLocations(Array.isArray(rows) ? rows : []))
      .catch(() => setLocations([]))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Rastreo GPS</h1>
          <p className="text-sm text-slate-500">Última ubicación reportada por cobradores en ruta.</p>
        </div>
        <button
          type="button"
          onClick={load}
          className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          <span>Actualizar</span>
        </button>
      </div>

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Consultando ubicaciones...
        </div>
      ) : locations.length === 0 ? (
        <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          No hay cobradores reportando ubicación en este momento.
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {locations.map((loc, idx) => (
            <div
              key={loc.collectorId ?? idx}
              className="rounded-xl border border-slate-200 bg-white p-5 space-y-3"
            >
              <div className="flex items-center justify-between">
                <span className="font-medium text-slate-900">
                  {loc.collectorName || `Cobrador #${loc.collectorId ?? idx + 1}`}
                </span>
                <MapPin className="h-4 w-4 text-[#0B2B48]" />
              </div>
              {loc.latitude != null && loc.longitude != null ? (
                <p className="font-mono text-xs text-slate-600">
                  {loc.latitude.toFixed(5)}, {loc.longitude.toFixed(5)}
                </p>
              ) : (
                <p className="text-xs text-slate-400">Sin coordenadas</p>
              )}
              {loc.updatedAt && (
                <p className="text-xs text-slate-400">
                  Actualizado: {new Date(loc.updatedAt).toLocaleTimeString("es-MX")}
                </p>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
