import Link from "next/link";
import { AccessPage } from "@/components/AccessPage";
import { buttonClass } from "@/components/kit/controls";

export default function NotFound() {
  return (
    <AccessPage title="No encontramos esta página" subtitle="Puede que la dirección haya cambiado.">
      <Link href="/" className={buttonClass("primary", "w-full")}>Ir al inicio</Link>
    </AccessPage>
  );
}
