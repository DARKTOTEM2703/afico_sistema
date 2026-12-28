import type { Metadata } from "next";
import { AccessPage } from "@/components/AccessPage";

export const metadata: Metadata = { title: "Resultado del pago — AFICO" };

/** Mercado Pago regresa aquí. El saldo solo cambia cuando el servidor confirma el pago, no por esta dirección. */
const RESULTS = {
  aprobado: ["Recibimos tu pago", "En unos minutos lo verás reflejado en tu portal."],
  pendiente: ["Tu pago está en proceso", "Te avisaremos cuando se confirme. No necesitas pagar de nuevo."],
  rechazado: ["El pago no se completó", "No se registró ningún abono a tu préstamo. Intenta de nuevo o habla con tu cobrador."],
} as const;

export default async function PaymentResultPage({ searchParams }: { searchParams: Promise<{ resultado?: string }> }) {
  const { resultado } = await searchParams;
  const [title, detail] = RESULTS[resultado as keyof typeof RESULTS] ?? RESULTS.pendiente;
  return <AccessPage title={title} subtitle={detail} />;
}
