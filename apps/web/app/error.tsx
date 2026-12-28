"use client";

import { AccessPage } from "@/components/AccessPage";
import { Button } from "@/components/kit/controls";

export default function ErrorPage({ reset }: { reset: () => void }) {
  return (
    <AccessPage title="Algo falló en esta pantalla" subtitle="Tu información está a salvo. Vuelve a intentarlo; si continúa, avisa a la oficina.">
      <Button className="w-full" onClick={reset}>Reintentar</Button>
    </AccessPage>
  );
}
