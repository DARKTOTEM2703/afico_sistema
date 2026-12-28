"use client";

import { useEffect } from "react";
import { useAuth } from "@/lib/hooks/useAuth";
import { currentPosition, locationAllowed } from "@/lib/geolocation";
import { staffService } from "@/lib/services/staff.service";

const EVERY_MS = 2 * 60_000;

/** Envía la ubicación del cobrador solo con la app a la vista y si ya dio permiso; aquí nunca se le pide. */
export function LocationReporter() {
  const { user } = useAuth();
  const isCollector = user?.role === "COBRADOR";

  useEffect(() => {
    if (!isCollector) return;
    const report = async () => {
      if (document.visibilityState !== "visible" || !(await locationAllowed())) return;
      const position = await currentPosition();
      if (position) {
        // Es informativo: si falla, el siguiente envío lo compensa y no se interrumpe la cobranza
        await staffService.reportPosition(position.latitude, position.longitude, position.accuracy).catch(() => undefined);
      }
    };
    void report();
    const timer = setInterval(report, EVERY_MS);
    return () => clearInterval(timer);
  }, [isCollector]);

  return null;
}
