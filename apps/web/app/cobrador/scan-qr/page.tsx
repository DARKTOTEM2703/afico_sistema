"use client";

import { useEffect, useRef, useState, Suspense } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import { Html5Qrcode } from "html5-qrcode";
import { CheckCircle2, AlertCircle, ArrowLeft } from "lucide-react";
import apiService from "@/lib/services/api.service";

function ScanQRContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const scannerRef = useRef<Html5Qrcode | null>(null);
  const temporaryIdRef = useRef<string | null>(null);
  const [scanning, setScanning] = useState(false);
  const [cameraError, setCameraError] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState(false);
  const [manualQr, setManualQr] = useState("");
  const [gps, setGps] = useState<{ latitude: number; longitude: number } | null>(null);

  const loanId = searchParams.get("loanId");
  const amount = searchParams.get("amount");

  useEffect(() => {
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => setGps({ latitude: pos.coords.latitude, longitude: pos.coords.longitude }),
        () => {}
      );
    }
    startScanner();
    return () => {
      stopScanner();
    };
  }, []);

  const startScanner = async () => {
    try {
      const qr = new Html5Qrcode("qr-reader");
      scannerRef.current = qr;
      await qr.start(
        { facingMode: "environment" },
        { fps: 10, qrbox: { width: 240, height: 240 } },
        async (decodedText) => {
          await stopScanner();
          await registerPayment(decodedText);
        },
        () => {}
      );
      setScanning(true);
    } catch {
      setCameraError(true);
      setError("No se pudo acceder a la cámara. Puedes ingresar el código manualmente.");
    }
  };

  const stopScanner = async () => {
    if (scannerRef.current && scanning) {
      try {
        await scannerRef.current.stop();
        await scannerRef.current.clear();
      } catch {}
    }
  };

  const registerPayment = async (qrCode: string) => {
    setSubmitting(true);
    setError(null);
    try {
      const loanIdNumber = Number(loanId);
      const amountNumber = Number(amount);
      if (!Number.isInteger(loanIdNumber) || !(amountNumber > 0)) {
        throw new Error("Selecciona primero un cliente desde la ruta del día.");
      }
      if (!temporaryIdRef.current) {
        temporaryIdRef.current = crypto.randomUUID();
      }
      const clientLat = searchParams.get("clientLat");
      const clientLng = searchParams.get("clientLng");

      await apiService.post("/payments", {
        loanId: loanIdNumber,
        amount: amountNumber,
        qrCode,
        paymentMethod: "EFECTIVO",
        collectorLatitude: gps?.latitude,
        collectorLongitude: gps?.longitude,
        clientLatitude: clientLat ? Number(clientLat) : undefined,
        clientLongitude: clientLng ? Number(clientLng) : undefined,
        notes: "Pago registrado desde app cobrador",
        temporaryId: temporaryIdRef.current,
      });

      temporaryIdRef.current = null;
      setSuccess(true);
      setTimeout(() => router.push("/cobrador/ruta"), 1800);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Error al registrar el pago.");
    } finally {
      setSubmitting(false);
    }
  };

  if (success) {
    return (
      <div className="mx-auto flex min-h-[60vh] max-w-md items-center justify-center p-6">
        <div className="w-full space-y-3 rounded-xl border border-border bg-card p-8 text-center shadow-xs">
          <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-500" />
          <h2 className="text-lg font-semibold text-foreground">Pago registrado</h2>
          <p className="text-sm text-muted-foreground">
            Monto: <span className="font-semibold text-foreground tabular-nums">${amount}</span>
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg space-y-4">
      <div className="flex items-center justify-between">
        <button
          type="button"
          onClick={() => router.push("/cobrador/ruta")}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-foreground hover:text-accent"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Volver a ruta</span>
        </button>
        {amount && (
          <span className="rounded-md bg-primary px-3 py-1 text-xs font-semibold text-primary-foreground tabular-nums">
            Cobro: ${amount}
          </span>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="flex items-center gap-2 rounded-lg border border-destructive/40 bg-destructive/10 p-3 text-sm text-destructive"
        >
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="overflow-hidden rounded-xl border border-border bg-card p-5 shadow-xs space-y-4">
        <div id="qr-reader" className={cameraError ? "hidden" : "w-full"} />

        {cameraError && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (manualQr.trim()) registerPayment(manualQr.trim());
            }}
            className="space-y-3"
          >
            <label htmlFor="manual-qr" className="block text-sm font-medium text-foreground">
              Código QR o referencia de cobro
            </label>
            <input
              id="manual-qr"
              type="text"
              required
              value={manualQr}
              onChange={(e) => setManualQr(e.target.value)}
              placeholder="Ej. QR-CLI-001"
              className="w-full rounded-lg border border-input bg-background px-3.5 py-2 text-sm text-foreground"
            />
            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-primary px-4 py-2.5 text-sm font-semibold text-primary-foreground hover:opacity-90 disabled:opacity-60"
            >
              {submitting ? "Registrando..." : "Registrar cobro"}
            </button>
          </form>
        )}

        {submitting && !cameraError && (
          <p className="text-center text-sm text-muted-foreground">Procesando cobro...</p>
        )}
      </div>
    </div>
  );
}

export default function CobradorScanQRPage() {
  return (
    <Suspense fallback={<div className="p-6 text-center text-sm text-muted-foreground">Cargando...</div>}>
      <ScanQRContent />
    </Suspense>
  );
}
