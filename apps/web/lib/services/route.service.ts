import type { RouteStop } from "@/lib/types/api.types";

export type PlannedStop = RouteStop & { suggested: number };

/** El orden de visita (prioridad) lo decide el servidor. */
export function planRoute(stops: RouteStop[]) {
  const planned: PlannedStop[] = stops.map((stop) => ({ ...stop, suggested: Math.min(stop.amountDue, stop.balance) }));
  return {
    stops: planned,
    toCollect: planned.reduce((sum, stop) => sum + Math.round(stop.suggested * 100), 0) / 100,
    late: planned.filter((stop) => stop.daysOverdue > 0).length,
  };
}

export const mapsUrl = ({ latitude, longitude, address }: RouteStop) =>
  latitude != null && longitude != null
    ? `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`
    : address
      ? `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(address)}`
      : null;
