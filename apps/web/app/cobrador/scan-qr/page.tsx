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
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState(false);
  const [gps, setGps] = useState<{ latitude: number; longitude: number } | null>(null);

  const loanId = searchParams.get("loanId");
  const amount = searchParams.get("amount");

  useEffect(() => {
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => setGps({ latitude: pos.coords.latitude, longitude: pos.coords.longitude }),
        () => setError("Activa los permisos de ubicación para registrar el cobro.")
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
      setError("No se pudo acceder a la cámara.");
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
        throw new Error("Préstamo o monto inválido.");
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
      <div className="flex min-h-[70vh] items-center justify-center p-6">
        <div className="w-full rounded-xl border border-slate-200 bg-white p-8 text-center space-y-3">
          <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-600" />
          <h2 className="text-lg font-semibold text-slate-900">Pago registrado</h2>
          <p className="text-sm text-slate-500">
            Monto: <span className="font-semibold text-slate-900">${amount}</span>
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 space-y-4">
      <div className="flex items-center justify-between">
        <button
          type="button"
          onClick={() => router.push("/cobrador/ruta")}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-700"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Volver a ruta</span>
        </button>
        {amount && (
          <span className="rounded-md bg-[#0B2B48] px-2.5 py-1 text-xs font-semibold text-white tabular-nums">
            Cobro: ${amount}
          </span>
        )}
      </div>

      {error && (
        <div className="flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white p-4">
        <div id="qr-reader" className="w-full" />
        {submitting && (
          <p className="mt-3 text-center text-sm text-slate-500">Procesando cobro...</p>
        )}
      </div>
    </div>
  );
}

export default function CobradorScanQRPage() {
  return (
    <Suspense fallback={<div className="p-6 text-center text-sm text-slate-500">Cargando...</div>}>
      <ScanQRContent />
    </Suspense>
  );
}
