'use client';

import { useEffect, useRef, useState, Suspense } from 'react';
import { useSearchParams, useRouter } from 'next/navigation';
import { Html5Qrcode } from 'html5-qrcode';
import { X, CheckCircle, AlertCircle, Navigation as NavigationIcon } from 'lucide-react';
import apiService from '@/lib/services/api.service';

function ScanQRContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const scannerRef = useRef<Html5Qrcode | null>(null);
  const temporaryIdRef = useRef<string | null>(null);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [validatingPayment, setValidatingPayment] = useState(false);
  const [paymentSuccess, setPaymentSuccess] = useState(false);
  const [gpsCoordinates, setGpsCoordinates] = useState<{latitude: number, longitude: number} | null>(null);

  const clientId = searchParams.get('clientId');
  const loanId = searchParams.get('loanId');
  const amount = searchParams.get('amount');

  useEffect(() => {
    // Obtener ubicación GPS del cobrador
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (position) => {
          setGpsCoordinates({
            latitude: position.coords.latitude,
            longitude: position.coords.longitude
          });
        },
        (error) => {
          console.error('Error getting location:', error);
          setError('No se pudo obtener tu ubicación. Verifica los permisos de GPS.');
        }
      );
    }

    // Inicializar escáner
    startScanner();

    return () => {
      stopScanner();
    };
  }, []);

  const startScanner = async () => {
    try {
      const html5QrCode = new Html5Qrcode('qr-reader');
      scannerRef.current = html5QrCode;

      await html5QrCode.start(
        { facingMode: 'environment' }, // Cámara trasera
        {
          fps: 10,
          qrbox: { width: 250, height: 250 }
        },
        onScanSuccess,
        onScanError
      );

      setScanning(true);
    } catch (err) {
      console.error('Error starting scanner:', err);
      setError('No se pudo acceder a la cámara. Verifica los permisos.');
    }
  };

  const stopScanner = async () => {
    if (scannerRef.current && scanning) {
      try {
        await scannerRef.current.stop();
        await scannerRef.current.clear();
      } catch (err) {
        console.error('Error stopping scanner:', err);
      }
    }
  };

  const onScanSuccess = async (decodedText: string) => {
    console.log('QR Code scanned:', decodedText);
    
    // Detener escaneo
    await stopScanner();
    setScanning(false);

    // Validar que tenemos GPS
    if (!gpsCoordinates) {
      setError('No se pudo obtener tu ubicación. Intenta de nuevo.');
      return;
    }

    // Registrar pago
    await registerPayment(decodedText);
  };

  const onScanError = (errorMessage: string) => {
    // Ignorar errores de escaneo (son normales mientras busca el QR)
    // console.log('Scan error:', errorMessage);
  };

  const registerPayment = async (qrCode: string) => {
    setValidatingPayment(true);
    setError(null);

    try {
      const loanIdNumber = Number(loanId);
      const amountNumber = Number(amount);
      if (!Number.isInteger(loanIdNumber) || !(amountNumber > 0)) {
        throw new Error('Préstamo o monto inválido');
      }

      const clientLat = searchParams.get('clientLat');
      const clientLng = searchParams.get('clientLng');
      if (!temporaryIdRef.current) {
        temporaryIdRef.current = crypto.randomUUID();
      }
      const requestBody = {
        loanId: loanIdNumber,
        amount: amountNumber,
        qrCode,
        paymentMethod: 'EFECTIVO',
        collectorLatitude: gpsCoordinates?.latitude,
        collectorLongitude: gpsCoordinates?.longitude,
        clientLatitude: clientLat ? Number(clientLat) : undefined,
        clientLongitude: clientLng ? Number(clientLng) : undefined,
        notes: 'Pago registrado desde app móvil',
        temporaryId: temporaryIdRef.current,
      };

      await apiService.post('/payments', requestBody);
      temporaryIdRef.current = null;
      setPaymentSuccess(true);
      setTimeout(() => {
        router.push('/ruta');
      }, 2000);
    } catch (err) {
      console.error('Error registering payment:', err);
      setError(err instanceof Error && err.message ? err.message : 'Error al registrar el pago');
      
      // Reiniciar escáner después de 3 segundos
      setTimeout(() => {
        setError(null);
        startScanner();
      }, 3000);
    } finally {
      setValidatingPayment(false);
    }
  };

  const handleCancel = async () => {
    await stopScanner();
    router.push('/ruta');
  };

  if (paymentSuccess) {
    return (
      <div className="min-h-screen bg-green-50 flex items-center justify-center p-4">
        <div className="bg-white rounded-lg shadow-xl p-8 text-center max-w-md">
          <CheckCircle className="w-20 h-20 text-green-500 mx-auto mb-4" />
          <h2 className="text-2xl font-bold text-gray-900 mb-2">¡Pago Registrado!</h2>
          <p className="text-gray-600 mb-4">
            El pago de <span className="font-bold text-green-600">${amount}</span> ha sido registrado correctamente.
          </p>
          <p className="text-sm text-gray-500">Redirigiendo...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gray-900 relative">
      {/* Header */}
      <div className="absolute top-0 left-0 right-0 z-10 p-4">
        <div className="flex items-center justify-between">
          <button
            onClick={handleCancel}
            className="p-2 bg-white/20 backdrop-blur rounded-full hover:bg-white/30 transition-colors"
          >
            <X className="w-6 h-6 text-white" />
          </button>
          
          <div className="bg-white/20 backdrop-blur px-4 py-2 rounded-full">
            <span className="text-white font-medium">Escanear QR</span>
          </div>
        </div>
      </div>

      {/* Scanner Area */}
      <div className="flex flex-col items-center justify-center min-h-screen p-4">
        <div className="w-full max-w-md">
          {/* QR Scanner */}
          <div id="qr-reader" className="rounded-lg overflow-hidden shadow-2xl mb-6"></div>

          {/* Client Info Card */}
          <div className="bg-white rounded-lg shadow-lg p-6 mb-4">
            <h3 className="text-lg font-semibold text-gray-900 mb-4">Información del Pago</h3>
            
            <div className="space-y-3">
              <div className="flex justify-between">
                <span className="text-gray-600">Monto:</span>
                <span className="font-bold text-green-600 text-xl">${amount}</span>
              </div>
              
              <div className="flex justify-between">
                <span className="text-gray-600">Préstamo ID:</span>
                <span className="font-mono text-sm">{loanId}</span>
              </div>

              {gpsCoordinates && (
                <div className="flex items-center text-sm text-green-600 mt-2">
                  <NavigationIcon className="w-4 h-4 mr-2" />
                  <span>Ubicación GPS capturada </span>
                </div>
              )}
            </div>
          </div>

          {/* Instructions */}
          {scanning && !error && (
            <div className="bg-blue-500 text-white rounded-lg p-4 text-center">
              <p className="font-medium mb-2">Apunta la cámara al código QR del cliente</p>
              <p className="text-sm text-blue-100">El escaneo es automático</p>
            </div>
          )}

          {/* Loading State */}
          {validatingPayment && (
            <div className="bg-white rounded-lg shadow-lg p-6 text-center">
              <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600 mx-auto mb-4"></div>
              <p className="text-gray-700 font-medium">Validando pago...</p>
              <p className="text-sm text-gray-500 mt-2">Verificando ubicación y código QR</p>
            </div>
          )}

          {/* Error State */}
          {error && (
            <div className="bg-red-500 text-white rounded-lg p-4 flex items-start">
              <AlertCircle className="w-6 h-6 mr-3 flex-shrink-0 mt-0.5" />
              <div>
                <p className="font-medium mb-1">Error</p>
                <p className="text-sm">{error}</p>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* GPS Status */}
      {!gpsCoordinates && (
        <div className="fixed bottom-4 left-4 right-4 bg-orange-500 text-white rounded-lg p-4 text-center">
          <p className="font-medium">Obteniendo tu ubicación GPS...</p>
          <p className="text-sm text-orange-100 mt-1">
            Por favor, acepta los permisos de ubicación
          </p>
        </div>
      )}
    </div>
  );
}

function ScanQRPageContent() {
  return (
    <Suspense fallback={
      <div className="min-h-screen bg-gray-900 flex items-center justify-center">
        <div className="text-white">Cargando escáner...</div>
      </div>
    }>
      <ScanQRContent />
    </Suspense>
  );
}

export default function ScanQRPage() {
  return (
    <Suspense fallback={null}>
      <ScanQRPageContent />
    </Suspense>
  )
}
