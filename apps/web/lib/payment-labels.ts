import type { CashSource } from "@/lib/types/api.types";
import { money } from "@/lib/format";
/**
 * Textos del dinero en un solo lugar.
 * "Pago adelantado" es provisional: depende de la figura jurídica de quien presta y de sus contratos.
 */
export const MONEY_LABELS = {
  received: "Dinero recibido",
  interest: "Aplicado a intereses",
  moratory: "Aplicado a interés moratorio",
  principal: "Redujo tu deuda",
  balance: "Abonado a tu saldo",
  credit: "Pago adelantado",
  refunded: "Reembolso",
  pending: "Saldo pendiente",
} as const;

export const CASH_SOURCE_LABELS: Record<CashSource, string> = {
  OFFICE: "La oficina",
  COLLECTOR: "El cobrador",
  CAPTURE_ERROR: "Error de captura (el dinero nunca se recibió)",
};

type Refundable = { amount: number; refundedAmount?: number; status: string };

/** Lo que de verdad quedó cobrado: igual que en el tablero, sin devoluciones ni pagos que no se completaron. */
export const netAmount = (p: Refundable) => (p.status === "COMPLETED" ? p.amount - (p.refundedAmount ?? 0) : 0);

/** Aviso junto a un pago que no cuenta completo; null en un cobro normal. */
export function paymentNote(p: Refundable): string | null {
  if (p.status === "REFUNDED") return "Reembolsado";
  if (p.status === "CANCELLED") return "Cancelado";
  if (p.status === "PENDING") return "Por confirmar";
  return p.refundedAmount ? `Devuelto ${money(p.refundedAmount)}` : null;
}
