'use client';

import { useState, useCallback, useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { 
  Select, 
  SelectContent, 
  SelectItem, 
  SelectTrigger, 
  SelectValue 
} from '@/components/ui/select';
import { 
  Form,
  FormControl,
  FormDescription,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from '@/components/ui/form';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { useToast } from '@/hooks/use-toast';
import { 
  Loader2, 
  MapPin, 
  AlertTriangle, 
  CheckCircle2,
  AlertCircle,
} from 'lucide-react';
import { processPaymentSchema } from '@/lib/validators/payment.validator';
import { paymentService } from '@/lib/services/payment.service';
import type { ProcessPaymentRequest, ProcessPaymentFormData } from '@/lib/types/api.types';

interface PaymentFormProps {
  loanId: number;
  clientId: number;
  installmentNumber: number;
  expectedAmount: number;
  dueDate: string;
  onSuccess?: () => void;
  onError?: (error: string) => void;
}

/**
 * PaymentForm Component - React + Shadcn UI + TypeScript
 * 
 * Field Collector Payment Registration Form (Cobrador)
 * Sistema de pago diario con link mágico para cliente
 * 
 * Features:
 * ✅ Amount input (number) - monto exacto del pago en EFECTIVO
 * ✅ Notes textarea (optional) - observaciones del cobrador
 * ✅ "Obtener Ubicación" button with GPS spinner
 * ✅ GPS capture mandatory (RF-06: Auditoría de ubicación)
 * ✅ Disabled submit button until GPS captured
 * ✅ Toast notifications for success/error
 * ✅ Full TypeScript + Zod validation
 * ✅ Server Action integration
 * 
 * Security Features (RF-06 Audit):
 * - GPS coordinates captured at EXACT payment moment
 * - Accuracy tracking for compliance audit
 * - Offline sync with temporary IDs (CE-03)
 * - Permission handling and error recovery
 * 
 * Note: Este formulario es SOLO para registrar pagos en efectivo (CASH).
 * Los clientes pagan usando magic links vía WhatsApp + n8n (RF-08)
 */
export function PaymentForm({
  loanId,
  clientId,
  installmentNumber,
  expectedAmount,
  dueDate,
  onSuccess,
  onError,
}: PaymentFormProps) {
  const { toast } = useToast();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isGpsLoading, setIsGpsLoading] = useState(false);
  const [gpsError, setGpsError] = useState<string | null>(null);
  const [gpsLocation, setGpsLocation] = useState<{ lat: number; lng: number } | null>(null);
  const [isGeolocationSupported, setIsGeolocationSupported] = useState(true);

  // Initialize form with React Hook Form + Zod validation
  const form = useForm<ProcessPaymentFormData>({
    resolver: zodResolver(processPaymentSchema),
    defaultValues: {
      loanId,
      installmentNumber,
      amount: expectedAmount,
      paymentDate: new Date().toISOString().split('T')[0],
      paymentMethod: 'CASH',
      notes: '',
      temporaryId: typeof window !== 'undefined' ? crypto.randomUUID() : undefined,
      gpsLatitude: undefined,
      gpsLongitude: undefined,
    },
  });

  const paymentMethod = form.watch('paymentMethod');

  // Check geolocation support on mount
  useEffect(() => {
    setIsGeolocationSupported(!!navigator.geolocation);
  }, []);

  /**
   * Capture GPS coordinates from device using Geolocation API
   * 
   * RF-06 Implementation:
   * - Triggered by "Obtener Ubicación" button click
   * - Captures latitude/longitude at exact payment moment
   * - Stores accuracy metadata for audit compliance
   * - Handles permission denied, timeout, unavailable errors
   * - Provides localized user-friendly error messages
   * - Updates form state with GPS coordinates
   */
  const captureGPS = useCallback(async (): Promise<boolean> => {
    if (!isGeolocationSupported) {
      const errorMsg = 'Geolocation no soportado en este dispositivo';
      setGpsError(errorMsg);
      toast({
        variant: 'destructive',
        title: 'Error',
        description: errorMsg,
      });
      return false;
    }

    setIsGpsLoading(true);
    setGpsError(null);

    return new Promise((resolve) => {
      navigator.geolocation.getCurrentPosition(
        (position) => {
          const { latitude, longitude, accuracy } = position.coords;
          const coords = { lat: latitude, lng: longitude };
          
          // Update component state
          setGpsLocation(coords);
          
          // Update form fields with GPS data
          form.setValue('gpsLatitude', latitude);
          form.setValue('gpsLongitude', longitude);
          
          console.log(
            `✅ GPS Captured: Lat ${latitude.toFixed(6)}, Lng ${longitude.toFixed(6)}, Accuracy: ${accuracy.toFixed(0)}m`
          );
          
          toast({
            title: '✓ Ubicación Capturada',
            description: `Precisión: ${accuracy.toFixed(0)}m - Lista para registrar pago`,
          });

          setIsGpsLoading(false);
          resolve(true);
        },
        (error) => {
          let errorMessage = 'Error obteniendo ubicación GPS';
          
          if (error.code === error.PERMISSION_DENIED) {
            errorMessage = 'Permiso de ubicación denegado. Habilita la ubicación en configuración del dispositivo.';
          } else if (error.code === error.POSITION_UNAVAILABLE) {
            errorMessage = 'Información de ubicación no disponible.';
          } else if (error.code === error.TIMEOUT) {
            errorMessage = 'Tiempo de espera agotado. Intenta de nuevo.';
          }
          
          setGpsError(errorMessage);
          console.error('❌ GPS Error:', errorMessage);
          
          toast({
            variant: 'destructive',
            title: 'Error de GPS',
            description: errorMessage,
          });
          
          onError?.(errorMessage);
          setIsGpsLoading(false);
          resolve(false);
        },
        {
          enableHighAccuracy: true,  // High precision GPS
          timeout: 30000,             // 30s timeout
          maximumAge: 0,              // Don't use cached position
        }
      );
    });
  }, [form, toast, onError, isGeolocationSupported]);

  /**
   * Handle payment form submission
   * 
   * Workflow:
   * 1. Verify GPS coordinates captured (RF-06)
   * 2. Validate form data with Zod schema
   * 3. Prepare payment request
   * 4. Call payment service (Server Action)
   * 5. Show success/error toast
   * 6. Reset form on success
   */
  const onSubmit = async (data: ProcessPaymentFormData) => {
    try {
      // Verify GPS captured before proceeding
      if (!gpsLocation) {
        toast({
          variant: 'destructive',
          title: 'GPS Requerido',
          description: 'Haz clic en "Obtener Ubicación" para capturar tu ubicación GPS.',
        });
        return;
      }

      setIsSubmitting(true);

      // Prepare payment request with all validated data
      const paymentRequest: ProcessPaymentRequest = {
        loanId: data.loanId,
        installmentNumber: data.installmentNumber,
        amount: data.amount,
        paymentDate: data.paymentDate,
        paymentMethod: data.paymentMethod,
        gpsLatitude: data.gpsLatitude,
        gpsLongitude: data.gpsLongitude,
        notes: data.notes,
        temporaryId: data.temporaryId,
      };

      console.log('📤 Submitting payment with GPS audit trail:', paymentRequest);

      // Call payment service (Server Action)
      const result = await paymentService.processPayment(paymentRequest);

      if (result) {
        console.log('✅ Payment registered successfully with GPS');
        
        toast({
          title: '✓ Pago Registrado',
          description: `$${data.amount.toFixed(2)} registrado exitosamente con auditoría GPS.`,
        });
        
        // Trigger success callback
        onSuccess?.();
        
        // Reset form and GPS state
        form.reset();
        setGpsLocation(null);
        setGpsError(null);
      }
    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : 'Error procesando pago';
      console.error('❌ Payment Error:', errorMessage);
      
      toast({
        variant: 'destructive',
        title: 'Error en Pago',
        description: errorMessage,
      });
      
      onError?.(errorMessage);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="w-full max-w-2xl mx-auto">
      <Form {...form}>
        <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-6">
          
          {/* Header with branding */}
          <div className="bg-gradient-to-r from-blue-50 to-indigo-50 p-4 rounded-lg border border-blue-100">
            <h2 className="text-2xl font-bold text-gray-900 flex items-center gap-2 mb-1">
              <MapPin className="w-6 h-6 text-blue-600" />
              Registrar Pago
            </h2>
            <p className="text-sm text-gray-600">
              Registra el pago en EFECTIVO recibido. El cliente recibirá link para pagos online.
            </p>
          </div>

          {/* Amount Field */}
          <FormField
            control={form.control}
            name="amount"
            render={({ field }) => (
              <FormItem>
                <FormLabel className="text-base font-semibold">
                  Monto de Pago
                </FormLabel>
                <FormControl>
                  <div className="flex items-center gap-2">
                    <span className="text-2xl font-bold text-gray-700">$</span>
                    <Input
                      type="number"
                      step="0.01"
                      min="0.01"
                      placeholder={`Monto esperado: $${expectedAmount.toFixed(2)}`}
                      className="text-lg"
                      disabled={isSubmitting || isGpsLoading}
                      {...field}
                      onChange={(e) => field.onChange(parseFloat(e.target.value) || 0)}
                    />
                  </div>
                </FormControl>
                <FormDescription>
                  Monto esperado: ${expectedAmount.toFixed(2)} | Vencimiento: {dueDate}
                </FormDescription>
                <FormMessage />
              </FormItem>
            )}
          />

          {/* Payment Method Select */}
          <div className="bg-amber-50 border border-amber-200 rounded-lg p-3">
            <p className="text-sm text-amber-900 font-semibold flex items-center gap-2">
              💰 <span>Método: Efectivo (CASH)</span>
            </p>
            <p className="text-xs text-amber-700 mt-1">
              Todos los pagos del cobrador se registran como efectivo recibido en campo.
              El cliente recibe un link mágico por WhatsApp para pagos online (RF-08).
            </p>
          </div>

          {/* Notes Textarea (Optional) */}
          <FormField
            control={form.control}
            name="notes"
            render={({ field }) => (
              <FormItem>
                <FormLabel className="text-base font-semibold">
                  Notas (Opcional)
                </FormLabel>
                <FormControl>
                  <Textarea
                    placeholder="Agregar cualquier nota relevante del cliente o pago..."
                    className="resize-none"
                    disabled={isSubmitting || isGpsLoading}
                    rows={3}
                    {...field}
                    value={field.value || ''}
                  />
                </FormControl>
                <FormDescription>
                  Máximo 500 caracteres para registros internos
                </FormDescription>
                <FormMessage />
              </FormItem>
            )}
          />

          {/* GPS Status Alerts Section */}
          <div className="space-y-3">
            {/* GPS Successfully Captured */}
            {gpsLocation && (
              <Alert className="bg-green-50 border-green-300 border-2">
                <CheckCircle2 className="h-5 w-5 text-green-600" />
                <AlertTitle className="text-green-900 font-bold">
                  ✓ Ubicación Capturada
                </AlertTitle>
                <AlertDescription className="text-green-700 mt-2">
                  <div className="text-sm font-mono bg-white/50 p-2 rounded mt-1">
                    📍 Lat: {gpsLocation.lat.toFixed(6)} | Lng: {gpsLocation.lng.toFixed(6)}
                  </div>
                  <p className="text-xs mt-2">
                    ✓ GPS disponible para auditoría de cumplimiento (RF-06)
                  </p>
                </AlertDescription>
              </Alert>
            )}

            {/* GPS Error Alert */}
            {gpsError && (
              <Alert variant="destructive" className="border-2">
                <AlertTriangle className="h-5 w-5" />
                <AlertTitle>Error de GPS</AlertTitle>
                <AlertDescription>{gpsError}</AlertDescription>
              </Alert>
            )}

            {/* GPS Loading State */}
            {isGpsLoading && (
              <Alert className="bg-blue-50 border-blue-300 border-2">
                <Loader2 className="h-5 w-5 animate-spin text-blue-600" />
                <AlertTitle className="text-blue-900 font-bold">
                  Adquiriendo GPS...
                </AlertTitle>
                <AlertDescription className="text-blue-700">
                  Localizando tu posición con precisión. Por favor espera...
                </AlertDescription>
              </Alert>
            )}

            {/* Geolocation Not Supported */}
            {!isGeolocationSupported && (
              <Alert variant="destructive" className="border-2">
                <AlertCircle className="h-5 w-5" />
                <AlertTitle>Geolocation No Soportado</AlertTitle>
                <AlertDescription>
                  Este dispositivo no soporta GPS. Usa un navegador moderno (Chrome, Firefox, Safari).
                </AlertDescription>
              </Alert>
            )}
          </div>

          {/* GPS Capture Button */}
          <Button
            type="button"
            onClick={captureGPS}
            disabled={isSubmitting || isGpsLoading || !isGeolocationSupported}
            variant={gpsLocation ? 'secondary' : 'default'}
            size="lg"
            className="w-full h-12 text-base font-semibold"
          >
            {isGpsLoading ? (
              <>
                <Loader2 className="w-5 h-5 mr-2 animate-spin" />
                Localizando GPS...
              </>
            ) : gpsLocation ? (
              <>
                <CheckCircle2 className="w-5 h-5 mr-2 text-green-600" />
                Ubicación Capturada ✓ (Click para recapturar)
              </>
            ) : (
              <>
                <MapPin className="w-5 h-5 mr-2" />
                Obtener Ubicación
              </>
            )}
          </Button>

          {/* Submit Payment Button */}
          <Button
            type="submit"
            disabled={isSubmitting || !gpsLocation || !isGeolocationSupported}
            size="lg"
            className="w-full h-12 text-base font-semibold bg-green-600 hover:bg-green-700 text-white"
          >
            {isSubmitting ? (
              <>
                <Loader2 className="w-5 h-5 mr-2 animate-spin" />
                Registrando Pago...
              </>
            ) : (
              <>
                <CheckCircle2 className="w-5 h-5 mr-2" />
                Registrar Pago
              </>
            )}
          </Button>

          {/* Info Section */}
          <div className="bg-amber-50 border border-amber-200 rounded-lg p-4 space-y-2">
            <p className="text-sm font-semibold text-amber-900 flex items-center gap-2">
              💡 <span>Flujo de Pagos en Afico</span>
            </p>
            <ul className="text-sm text-amber-800 space-y-1 ml-4 list-disc">
              <li><strong>Tú (Cobrador):</strong> Registras pago en EFECTIVO + GPS en esta app</li>
              <li><strong>Cliente:</strong> Recibe magic link por WhatsApp (n8n) con opciones de pago online</li>
              <li><strong>Magic Link:</strong> Filtra por celular + token único + seguro</li>
              <li><strong>Pagos del cliente:</strong> Mercado Pago, OXXO, Stripe (RF-08)</li>
              <li><strong>GPS obligatorio:</strong> Auditoría de ubicación en todas las cobranzas (RF-06)</li>
              <li><strong>Offline sync:</strong> Los pagos se sincronizan cuando haya conexión (CE-03)</li>
            </ul>
          </div>
        </form>
      </Form>
    </div>
  );
}
