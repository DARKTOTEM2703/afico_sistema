"use client";

import { useEffect, useEffectEvent, useId, useState } from "react";
import { Alert } from "@/components/kit/feedback";

/** Lee un código QR con la cámara y la apaga siempre al salir. */
export function QrScanner({ onScan }: { onScan: (code: string) => void }) {
  const elementId = `qr-${useId().replace(/\W/g, "")}`;
  const [failed, setFailed] = useState(false);
  const handleScan = useEffectEvent(onScan);

  useEffect(() => {
    let active = true;
    let stop = async () => {};

    const start = async () => {
      const { Html5Qrcode } = await import("html5-qrcode"); // pesa bastante: solo se descarga al escanear
      if (!active) return;
      const scanner = new Html5Qrcode(elementId);
      stop = async () => {
        if (scanner.isScanning) await scanner.stop();
        scanner.clear();
      };
      await scanner.start(
        { facingMode: "environment" },
        { fps: 10, qrbox: { width: 240, height: 240 } },
        (code) => {
          if (active) handleScan(code);
          active = false;
        },
        undefined
      );
      if (!active) await stop();
    };

    start().catch(() => active && setFailed(true));
    return () => {
      active = false;
      stop().catch(() => undefined);
    };
  }, [elementId]);

  return (
    <div className="space-y-3">
      <div id={elementId} className={failed ? "hidden" : "min-h-60 w-full overflow-hidden rounded-lg bg-muted"} />
      {failed && <Alert>No se pudo abrir la cámara. Revisa el permiso del navegador o registra el pago sin QR.</Alert>}
    </div>
  );
}
