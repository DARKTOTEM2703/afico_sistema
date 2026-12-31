/** Formatos únicos de la app (es-MX). */
const pesos = new Intl.NumberFormat("es-MX", { style: "currency", currency: "MXN" });
const compact = new Intl.NumberFormat("es-MX", { style: "currency", currency: "MXN", notation: "compact" });

export const money = (value: number | null | undefined) => pesos.format(Number(value) || 0);
export const moneyCompact = (value: number) => compact.format(value);
export const percent = (value: number) => `${(Number(value) || 0).toLocaleString("es-MX", { maximumFractionDigits: 1 })}%`;

/** "2026-01-31" es un día del calendario, no un instante: new Date() lo leería en UTC y en México mostraría el 30. */
export function parseDay(day: string): Date {
  const [year = NaN, month = NaN, date = NaN] = day.slice(0, 10).split("-").map(Number);
  return new Date(year, month - 1, date);
}

export function day(value: string | null | undefined, options: Intl.DateTimeFormatOptions = { dateStyle: "medium" }) {
  return value ? parseDay(value).toLocaleDateString("es-MX", options) : "—";
}

export const dateTime = (value: string | null | undefined) =>
  value ? new Date(value).toLocaleString("es-MX", { dateStyle: "short", timeStyle: "short" }) : "—";

/** Fecha local en formato AAAA-MM-DD, el que usan la API y <input type="date">. */
export function isoDay(date = new Date()): string {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Último primer pago que acepta el servidor; sin el límite todavía, no se acota. */
export function latestFirstPayment(today: string, maxDays?: number): string | undefined {
  if (maxDays === undefined) return undefined;
  const date = parseDay(today);
  date.setDate(date.getDate() + maxDays);
  return isoDay(date);
}

/**
 * Primer pago por omisión, como lo calcula el servidor: sobre saldos, un periodo después de la fecha de negocio
 * (en domingo, el lunes); con cargo fijo, ese mismo día.
 */
export function defaultFirstPayment(today: string, frequency: string, method: string): string {
  if (method !== "AMORTIZED") return today;
  const date = parseDay(today);
  if (frequency === "MONTHLY") {
    // Como el servidor: 31 de enero + 1 mes = último día de febrero
    const dayOfMonth = date.getDate();
    date.setDate(1);
    date.setMonth(date.getMonth() + 1);
    date.setDate(Math.min(dayOfMonth, new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate()));
  } else {
    date.setDate(date.getDate() + (frequency === "DAILY" ? 1 : frequency === "WEEKLY" ? 7 : 14));
  }
  if (date.getDay() === 0) date.setDate(date.getDate() + 1);
  return isoDay(date);
}

export const FREQUENCY_LABELS: Record<string, string> = {
  DAILY: "Diario",
  WEEKLY: "Semanal",
  BIWEEKLY: "Quincenal",
  MONTHLY: "Mensual",
};

export const METHOD_LABELS: Record<string, string> = {
  EFECTIVO: "Efectivo",
  TRANSFERENCIA: "Transferencia",
  TARJETA: "Tarjeta",
  CHEQUE: "Cheque",
};
