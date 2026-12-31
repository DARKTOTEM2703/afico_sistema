"use client";

import { useQuery } from "@tanstack/react-query";
import { isoDay } from "@/lib/format";
import { simulationService } from "@/lib/services/simulation.service";

/** La fecha con la que se calcula el dinero. En la simulación puede estar adelantada; mientras llega, es la de hoy. */
export function useBusinessDate() {
  const { data } = useQuery({ queryKey: ["simulation", "mode"], queryFn: simulationService.mode });
  return {
    date: data?.businessDate ?? isoDay(),
    simulated: !!data && data.businessDate !== data.realDate,
    maxDaysToFirstPayment: data?.maxDaysToFirstPayment, // sin dato todavía, decide el servidor
  };
}
