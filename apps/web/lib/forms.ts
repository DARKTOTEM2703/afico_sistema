import { ApiError } from "@/lib/services/api.service";

/** Texto limpio de un campo, o undefined si quedó vacío. */
export function text(data: FormData, name: string): string | undefined {
  return String(data.get(name) ?? "").trim() || undefined;
}

export function number(data: FormData, name: string): number | undefined {
  const value = text(data, name);
  return value === undefined ? undefined : Number(value);
}

/** Errores por campo que devuelve la API al validar. */
export const fieldErrors = (error: unknown): Record<string, string> => (error instanceof ApiError ? error.fields : {});
