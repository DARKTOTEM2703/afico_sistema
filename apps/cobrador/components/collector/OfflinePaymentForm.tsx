/**
 * Offline Payment Form - Record payments offline with GPS
 * SRS v2.2: RF-06 (Offline payments with GPS audit)
 * UX: Capture payment even without internet, sync later
 */

'use client';

import { useState, useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Loader2, CheckCircle2, MapPin, Wifi, WifiOff } from 'lucide-react';
import { gpsService, type GPSCoordinates } from '@/lib/services/gps.service';
import { offlineDB } from '@/lib/db/offline-db';
import { offlineSyncService } from '@/lib/services/offline-sync.service';
import { useAuth } from '@/lib/hooks/useAuth';
import type { OfflinePayment } from '@/lib/types/offline.types';

const paymentSchema = z.object({
    loanId: z.union([z.string(), z.number()]).transform((val) => String(val)),
    amount: z.number().positive('Monto debe ser mayor a 0'),
    paymentMethod: z.literal('CASH'), // Collector can only accept CASH
    reference: z.string().optional(),
    notes: z.string().optional(),
});

type PaymentFormData = z.infer<typeof paymentSchema>;

interface OfflinePaymentFormProps {
    loanId: string | number;
    clientName: string;
    onSuccess?: () => void;
    onCancel?: () => void;
}

export function OfflinePaymentForm({
    loanId,
    clientName,
    onSuccess,
    onCancel,
}: OfflinePaymentFormProps) {
    const { user, isAuthenticated } = useAuth();
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [gpsCoordinates, setGpsCoordinates] = useState<GPSCoordinates | null>(null);
    const [gpsError, setGpsError] = useState<string | null>(null);
    const [isOnline, setIsOnline] = useState(navigator.onLine);
    const [paymentSaved, setPaymentSaved] = useState(false);

    const {
        register,
        handleSubmit,
        formState: { errors },
        setValue,
    } = useForm<PaymentFormData>({
        resolver: zodResolver(paymentSchema),
        defaultValues: {
            loanId: String(loanId),
            paymentMethod: 'CASH',
        },
    });

    // Monitor online status
    useEffect(() => {
        const handleOnline = () => setIsOnline(true);
        const handleOffline = () => setIsOnline(false);

        window.addEventListener('online', handleOnline);
        window.addEventListener('offline', handleOffline);

        return () => {
            window.removeEventListener('online', handleOnline);
            window.removeEventListener('offline', handleOffline);
        };
    }, []);

    // Capture GPS on mount
    useEffect(() => {
        const captureGPS = async () => {
            try {
                const coords = await gpsService.getCurrentPosition();
                setGpsCoordinates(coords);
                setGpsError(null);
            } catch (error) {
                setGpsError(error instanceof Error ? error.message : 'GPS no disponible');
            }
        };

        captureGPS();
    }, []);

    const onSubmit = async (data: PaymentFormData) => {
        // Validate user is authenticated
        if (!isAuthenticated || !user) {
            alert('Debes estar autenticado para registrar pagos');
            return;
        }

        // Validate GPS was captured
        if (!gpsCoordinates) {
            alert('Esperando captura de GPS. Por favor intenta de nuevo en un momento.');
            return;
        }

        setIsSubmitting(true);

        try {
            // Generate temporary ID (UUID requerido por el backend para idempotencia)
            const temporaryId = crypto.randomUUID();

            // Create offline payment with real user data
            const offlinePayment: OfflinePayment = {
                temporaryId,
                loanId: Number(data.loanId),
                amount: data.amount,
                paymentDate: new Date().toISOString(),
                paymentMethod: data.paymentMethod,
                reference: data.reference,
                notes: data.notes,
                gpsLatitude: gpsCoordinates.latitude,
                gpsLongitude: gpsCoordinates.longitude,
                gpsAccuracy: gpsCoordinates.accuracy,
                collectorId: String(user.id),
                collectorName: user.fullName,
                syncStatus: 'PENDING',
                syncAttempts: 0,
                createdAt: new Date().toISOString(),
            };

            // Save to IndexedDB
            await offlineDB.saveOfflinePayment(offlinePayment);

            // Add to sync queue with explicit required fields
            await offlineDB.addToQueue({
                id: temporaryId,
                type: 'PAYMENT',
                priority: 'NORMAL',
                data: {
                    temporaryId,
                    loanId: Number(data.loanId),
                    amount: data.amount,
                    paymentDate: offlinePayment.paymentDate,
                    paymentMethod: data.paymentMethod,
                    reference: data.reference,
                    notes: data.notes,
                    gpsLatitude: gpsCoordinates.latitude,
                    gpsLongitude: gpsCoordinates.longitude,
                    gpsAccuracy: gpsCoordinates.accuracy,
                    collectorId: String(user.id),
                    collectorName: user.fullName,
                },
                syncStatus: 'PENDING',
                createdAt: new Date().toISOString(),
                attempts: 0,
                attemptCount: 0,
                offlineId: temporaryId,
            });

            setPaymentSaved(true);

            // Try to sync immediately if online
            if (isOnline) {
                try {
                    await offlineSyncService.syncPendingItems();
                } catch {
                    // Sync will retry later
                    console.log('Sync will retry later');
                }
            }

            // Call success callback after delay
            setTimeout(() => {
                onSuccess?.();
            }, 2000);
        } catch (error) {
            console.error('Failed to save payment:', error);
            alert('Error al guardar el pago. Por favor intenta de nuevo.');
        } finally {
            setIsSubmitting(false);
        }
    };

    if (paymentSaved) {
        return (
            <Card>
                <CardHeader className="text-center">
                    <div className="flex justify-center mb-4">
                        <CheckCircle2 className="h-16 w-16 text-green-500" />
                    </div>
                    <CardTitle>¡Pago registrado!</CardTitle>
                </CardHeader>
                <CardContent className="space-y-4">
                    <Alert>
                        <AlertDescription>
                            {isOnline
                                ? 'El pago se guardó y sincronizó correctamente.'
                                : 'El pago se guardó localmente. Se sincronizará cuando haya conexión.'}
                        </AlertDescription>
                    </Alert>

                    {gpsCoordinates && (
                        <Alert>
                            <MapPin className="h-4 w-4" />
                            <AlertDescription>
                                GPS: {gpsService.formatCoordinates(
                                    gpsCoordinates.latitude,
                                    gpsCoordinates.longitude
                                )}
                            </AlertDescription>
                        </Alert>
                    )}
                </CardContent>
            </Card>
        );
    }

    return (
        <Card>
            <CardHeader>
                <CardTitle>Registrar Pago - {clientName}</CardTitle>
                <div className="flex items-center gap-2 text-sm">
                    {isOnline ? (
                        <>
                            <Wifi className="h-4 w-4 text-green-500" />
                            <span className="text-green-500">En línea</span>
                        </>
                    ) : (
                        <>
                            <WifiOff className="h-4 w-4 text-amber-500" />
                            <span className="text-amber-500">Sin conexión (modo offline)</span>
                        </>
                    )}
                </div>
            </CardHeader>

            <CardContent>
                <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
                    {/* GPS Status */}
                    {gpsCoordinates ? (
                        <Alert>
                            <MapPin className="h-4 w-4" />
                            <AlertDescription>
                                GPS capturado: {gpsService.formatCoordinates(
                                    gpsCoordinates.latitude,
                                    gpsCoordinates.longitude
                                )}
                                {gpsCoordinates.accuracy && (
                                    <> (precisión: {Math.round(gpsCoordinates.accuracy)}m)</>
                                )}
                            </AlertDescription>
                        </Alert>
                    ) : gpsError ? (
                        <Alert variant="destructive">
                            <AlertDescription>GPS: {gpsError}</AlertDescription>
                        </Alert>
                    ) : (
                        <Alert>
                            <Loader2 className="h-4 w-4 animate-spin" />
                            <AlertDescription>Capturando GPS...</AlertDescription>
                        </Alert>
                    )}

                    {/* Amount */}
                    <div className="space-y-2">
                        <Label htmlFor="amount">Monto *</Label>
                        <Input
                            id="amount"
                            type="number"
                            step="0.01"
                            placeholder="0.00"
                            {...register('amount', { valueAsNumber: true })}
                            disabled={isSubmitting}
                            autoFocus
                        />
                        {errors.amount && (
                            <p className="text-sm text-destructive">{errors.amount.message}</p>
                        )}
                    </div>

                    {/* Payment Method - CASH ONLY (RF-08: Online payments via Magic Link) */}
                    <div className="space-y-2 bg-blue-50 border border-blue-200 rounded-lg p-3">
                        <Label className="text-blue-900 font-semibold">Método de Pago</Label>
                        <div className="flex items-center gap-2 py-2">
                            <input
                                type="radio"
                                id="paymentMethod"
                                value="CASH"
                                checked
                                disabled
                                className="cursor-not-allowed"
                            />
                            <label htmlFor="paymentMethod" className="text-sm font-medium text-blue-900">
                                Efectivo (CASH) - Único método disponible para cobradores
                            </label>
                        </div>
                        <p className="text-xs text-blue-700">
                            ℹLos clientes pueden pagar online (Mercado Pago, Stripe, OXXO) mediante el Magic Link enviado por WhatsApp
                        </p>
                    </div>

                    {/* Reference */}
                    <div className="space-y-2">
                        <Label htmlFor="reference">Referencia (opcional)</Label>
                        <Input
                            id="reference"
                            placeholder="Número de operación, cheque, etc."
                            {...register('reference')}
                            disabled={isSubmitting}
                        />
                    </div>

                    {/* Notes */}
                    <div className="space-y-2">
                        <Label htmlFor="notes">Notas (opcional)</Label>
                        <Textarea
                            id="notes"
                            placeholder="Observaciones adicionales"
                            {...register('notes')}
                            disabled={isSubmitting}
                            rows={3}
                        />
                    </div>

                    {/* Actions */}
                    <div className="flex gap-2">
                        <Button
                            type="submit"
                            className="flex-1"
                            disabled={isSubmitting || !gpsCoordinates}
                        >
                            {isSubmitting ? (
                                <>
                                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                                    Guardando...
                                </>
                            ) : (
                                'Guardar Pago'
                            )}
                        </Button>

                        {onCancel && (
                            <Button
                                type="button"
                                variant="outline"
                                onClick={onCancel}
                                disabled={isSubmitting}
                            >
                                Cancelar
                            </Button>
                        )}
                    </div>

                    {!isOnline && (
                        <Alert>
                            <AlertDescription className="text-xs">
                                Este pago se guardará localmente y se sincronizará automáticamente
                                cuando recuperes la conexión a internet.
                            </AlertDescription>
                        </Alert>
                    )}
                </form>
            </CardContent>
        </Card>
    );
}

export default OfflinePaymentForm;
