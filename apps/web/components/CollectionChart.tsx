"use client";

import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { day, money, moneyCompact } from "@/lib/format";
import type { Dashboard } from "@/lib/types/api.types";

const tick = { fill: "var(--muted-foreground)", fontSize: 12 };

/** Cobranza por día. La tabla desplegable da los mismos valores sin depender del color ni del cursor. */
export function CollectionChart({ data }: { data: Dashboard["cobranzaDiaria"] }) {
  return (
    <figure className="space-y-3">
      <div className="h-64 w-full" aria-hidden="true">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={data} margin={{ top: 8, right: 0, left: 0, bottom: 0 }}>
            <CartesianGrid stroke="var(--border)" vertical={false} />
            <XAxis
              dataKey="fecha"
              tick={tick}
              axisLine={false}
              tickLine={false}
              minTickGap={16}
              tickFormatter={(value: string) => day(value, { day: "numeric", month: "short" })}
            />
            <YAxis tick={tick} axisLine={false} tickLine={false} width={64} tickFormatter={moneyCompact} />
            <Tooltip
              cursor={{ fill: "var(--muted)" }}
              content={({ active, payload }) => {
                const point = payload?.[0];
                return active && point ? (
                  <div className="rounded-lg border border-border bg-card px-3 py-2 text-sm shadow-md">
                    <p className="font-semibold text-foreground">{money(Number(point.value))}</p>
                    <p className="text-xs text-muted-foreground">
                      {day(point.payload.fecha, { weekday: "long", day: "numeric", month: "long" })}
                    </p>
                  </div>
                ) : null;
              }}
            />
            <Bar dataKey="total" fill="var(--chart)" maxBarSize={24} radius={[4, 4, 0, 0]} isAnimationActive={false} />
          </BarChart>
        </ResponsiveContainer>
      </div>
      <details className="text-sm">
        <summary className="cursor-pointer text-muted-foreground hover:text-foreground">Ver los datos en tabla</summary>
        <table className="mt-3 w-full max-w-sm text-left">
          <thead className="text-xs text-muted-foreground">
            <tr>
              <th scope="col" className="py-1 font-medium">Día</th>
              <th scope="col" className="py-1 text-right font-medium">Cobrado</th>
            </tr>
          </thead>
          <tbody>
            {data.map((row) => (
              <tr key={row.fecha}>
                <th scope="row" className="py-1 font-normal">{day(row.fecha)}</th>
                <td className="py-1 text-right tabular-nums">{money(row.total)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}
