/**
 * Intento de cobro sin confirmar. Si se corta la red al enviar un pago no se sabe si el servidor lo guardó; se conserva
 * el mismo identificador (aunque se cierre la app) para que reintentar nunca cobre dos veces.
 */
import type { NewPayment } from "@/lib/types/api.types";

const key = (loanId: string) => `afico_cobro_${loanId}`;

export const paymentAttempt = {
  pending(loanId: string): NewPayment | null {
    try {
      return JSON.parse(localStorage.getItem(key(loanId)) ?? "null");
    } catch {
      return null;
    }
  },
  save: (payment: NewPayment) => localStorage.setItem(key(payment.loanId), JSON.stringify(payment)),
  clear: (loanId: string) => localStorage.removeItem(key(loanId)),
};
