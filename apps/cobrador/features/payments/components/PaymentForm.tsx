'use client';

import { useState, useCallback } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Loader2, MapPin, AlertTriangle } from 'lucide-react';
import { processPaymentSchema } from '@/lib/validators/payment.validator';
import { paymentService } from '@/lib/services/payment.service';
import type { ProcessPaymentRequest } from '@/lib/types/api.types';

interface PaymentFormProps {
  loanId: string;
  clientId: string;
  expectedAmount: number;
  onSuccess?: () => void;
  onError?: (error: string) => void;
}

/**
 * PaymentForm Component
 * 
 * Captures payment information with mandatory GPS location (RF-06)
 * - Amount
 * - Payment method (CASH, TRANSFER, etc.)
 * - GPS coordinates (Latitude/Longitude)
 * 
 * Workflow:
 * 1. User enters amount + method
 * 2. User clicks "Register Payment"
 * 3. Component requests GPS permission
 * 4. GPS coordinates are captured
 * 5. Payment is submitted to backend with GPS audit trail
 */
export function PaymentForm({
  loanId,
  clientId,
  expectedAmount,
  onSuccess,
  onError,
}: PaymentFormProps) {
  const [isLoading, setIsLoading] = useState(false);
  const [gpsLoading, setGpsLoading] = useState(false);
  const [gpsError, setGpsError] = useState<string | null>(null);
  const [gpsLocation, setGpsLocation] = useState<{ lat: number; lng: number } | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors },
    reset,
    setValue,
  } = useForm({
    resolver: zodResolver(processPaymentSchema),
    defaultValues: {
      amount: expectedAmount,
      paymentMethod: 'CASH',
      temporaryId: crypto.randomUUID(),
    },
  });

  const amount = watch('amount');
  const paymentMethod = watch('paymentMethod');

  /**
   * Request GPS coordinates from the device
   * Triggered when user clicks "Register Payment"
   */
  const requestGPS = useCallback(async (): Promise<{ lat: number; lng: number } | null> => {
    return new Promise((resolve) => {
      if (!navigator.geolocation) {
        const error = 'Geolocation is not supported on this device';
        setGpsError(error);
        onError?.(error);
        resolve(null);
        return;
      }

      setGpsLoading(true);
      setGpsError(null);

      navigator.geolocation.getCurrentPosition(
        (position) => {
          const { latitude, longitude, accuracy } = position.coords;
          const coords = { lat: latitude, lng: longitude };
          
          setGpsLocation(coords);
          console.log(`✅ GPS captured: Lat ${latitude}, Lng ${longitude}, Accuracy: ${accuracy}m`);
          
          setGpsLoading(false);
          resolve(coords);
        },
        (error) => {
          let errorMessage = 'Failed to get GPS location';
          
          if (error.code === error.PERMISSION_DENIED) {
            errorMessage = 'GPS permission denied. Please enable location in your device settings.';
          } else if (error.code === error.POSITION_UNAVAILABLE) {
            errorMessage = 'Location information is unavailable.';
          } else if (error.code === error.TIMEOUT) {
            errorMessage = 'GPS request timed out. Please try again.';
          }
          
          setGpsError(errorMessage);
          console.error('❌ GPS error:', errorMessage);
          
          setGpsLoading(false);
          onError?.(errorMessage);
          resolve(null);
        },
        {
          enableHighAccuracy: true,  // Request high accuracy GPS
          timeout: 30000,             // 30 second timeout
          maximumAge: 0,              // Don't use cached position
        }
      );
    });
  }, [onError]);

  /**
   * Submit payment to backend
   * Triggered after GPS coordinates are obtained
   */
  const onSubmit = async (data: any) => {
    try {
      setIsLoading(true);

      // 1. Request GPS coordinates
      console.log('🗺️ Requesting GPS coordinates...');
      const gpsCoords = await requestGPS();

      if (!gpsCoords) {
        setIsLoading(false);
        return; // Error already displayed
      }

      // 2. Prepare payment request with GPS
      const paymentRequest: ProcessPaymentRequest = {
        loanId,
        clientId,
        amount: parseFloat(data.amount),
        paymentMethod: data.paymentMethod,
        gpsLatitude: gpsCoords.lat,
        gpsLongitude: gpsCoords.lng,
        temporaryId: data.temporaryId, // For offline sync (CE-04)
      };

      console.log('📤 Submitting payment with GPS:', paymentRequest);

      // 3. Call payment service
      const result = await paymentService.processPayment(paymentRequest);

      if (result.success) {
        console.log('✅ Payment registered successfully');
        
        // Show success feedback
        onSuccess?.();
        
        // Reset form
        reset();
        setGpsLocation(null);
      } else {
        throw new Error(result.error || 'Failed to process payment');
      }

    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : 'An error occurred';
      console.error('❌ Payment submission error:', errorMessage);
      setGpsError(errorMessage);
      onError?.(errorMessage);
    } finally {
      setIsLoading(false);
      setGpsLoading(false);
    }
  };

  return (
    <div className="w-full max-w-md mx-auto p-6 bg-white rounded-lg shadow-lg">
      <h2 className="text-2xl font-bold mb-6 text-gray-900">Register Payment</h2>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {/* Amount Input */}
        <div>
          <label htmlFor="amount" className="block text-sm font-medium text-gray-700 mb-2">
            Payment Amount (Required)
          </label>
          <Input
            id="amount"
            type="number"
            step="0.01"
            placeholder={`Expected: $${expectedAmount}`}
            {...register('amount', { required: 'Amount is required' })}
            className={errors.amount ? 'border-red-500' : ''}
            disabled={isLoading || gpsLoading}
          />
          {errors.amount && (
            <p className="mt-1 text-sm text-red-600">{errors.amount.message as string}</p>
          )}
        </div>

        {/* Payment Method Select */}
        <div>
          <label htmlFor="method" className="block text-sm font-medium text-gray-700 mb-2">
            Payment Method
          </label>
          <Select defaultValue="CASH" onValueChange={(value) => setValue('paymentMethod', value)}>
            <SelectTrigger id="method" disabled={isLoading || gpsLoading}>
              <SelectValue placeholder="Select payment method" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="CASH">💵 Cash</SelectItem>
              <SelectItem value="TRANSFER">🏦 Bank Transfer</SelectItem>
              <SelectItem value="MERCADO_PAGO">💳 Mercado Pago</SelectItem>
              <SelectItem value="OXXO">🏪 OXXO</SelectItem>
            </SelectContent>
          </Select>
          {errors.paymentMethod && (
            <p className="mt-1 text-sm text-red-600">{errors.paymentMethod.message as string}</p>
          )}
        </div>

        {/* GPS Status Display */}
        {gpsLocation && (
          <div className="p-3 bg-green-50 border border-green-200 rounded-lg flex items-start gap-2">
            <MapPin className="w-5 h-5 text-green-600 mt-0.5 flex-shrink-0" />
            <div className="text-sm">
              <p className="font-semibold text-green-800">GPS Captured</p>
              <p className="text-green-700">
                Lat: {gpsLocation.lat.toFixed(6)} | Lng: {gpsLocation.lng.toFixed(6)}
              </p>
            </div>
          </div>
        )}

        {/* GPS Error Display */}
        {gpsError && (
          <Alert className="border-red-300 bg-red-50">
            <AlertTriangle className="h-4 w-4 text-red-600" />
            <AlertDescription className="text-red-800">{gpsError}</AlertDescription>
          </Alert>
        )}

        {/* Loading State During GPS Request */}
        {gpsLoading && (
          <div className="p-3 bg-blue-50 border border-blue-200 rounded-lg flex items-center gap-2">
            <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
            <span className="text-sm text-blue-800 font-medium">Acquiring GPS coordinates...</span>
          </div>
        )}

        {/* Submit Button */}
        <Button
          type="submit"
          disabled={isLoading || gpsLoading}
          className="w-full bg-blue-600 hover:bg-blue-700 text-white font-semibold py-2"
        >
          {isLoading || gpsLoading ? (
            <>
              <Loader2 className="w-4 h-4 mr-2 animate-spin" />
              Processing...
            </>
          ) : (
            <>
              <MapPin className="w-4 h-4 mr-2" />
              Register Payment & Capture GPS
            </>
          )}
        </Button>

        {/* Info Message */}
        <p className="text-xs text-gray-600 text-center mt-4">
          💡 GPS location will be captured automatically when you click the button above.
          Make sure location permissions are enabled on your device.
        </p>
      </form>
    </div>
  );
}
