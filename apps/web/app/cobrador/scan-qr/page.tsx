import { redirect } from "next/navigation";

/** Dirección anterior de la pantalla de cobro: ahora se cobra desde cada visita de la ruta. */
export default function LegacyScanPage() {
  redirect("/cobrador/ruta");
}
