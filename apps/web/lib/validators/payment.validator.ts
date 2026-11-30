/**
 * Payment Validators - Zod schemas for payment forms
 * SRS v2.2: RF-06 (GPS), CE-01 (Partial payments)
 */

import { z } from 'zod';

export const processPaymentSchema = z.object({
  loanId: z.number().positive('Loan ID must be positive'),
  
  installmentNumber: z.number().int().positive('Installment number must be positive'),
  
  amount: z
    .number()
    .positive('Payment amount must be greater than zero')
    .min(0.01, 'Minimum payment is $0.01'),
  
  paymentDate: z.string().refine(
    (date) => {
      const d = new Date(date);
      return d <= new Date();
    },
    { message: 'Payment date cannot be in the future' }
  ),
  
  paymentMethod: z.enum(['CASH', 'BANK_TRANSFER', 'MERCADO_PAGO', 'STRIPE', 'OXXO'], {
    errorMap: () => ({ message: 'Invalid payment method' }),
  }),
  
  // RF-06: GPS coordinates (optional for some payment methods)
  gpsLatitude: z
    .number()
    .min(-90, 'Invalid latitude')
    .max(90, 'Invalid latitude')
    .optional(),
  
  gpsLongitude: z
    .number()
    .min(-180, 'Invalid longitude')
    .max(180, 'Invalid longitude')
    .optional(),
  
  notes: z.string().max(500, 'Notes cannot exceed 500 characters').optional(),
  
  // CE-03: Offline sync
  temporaryId: z.string().uuid().optional(),
}).refine(
  (data) => {
    // If cash payment, GPS is required
    if (data.paymentMethod === 'CASH') {
      return data.gpsLatitude !== undefined && data.gpsLongitude !== undefined;
    }
    return true;
  },
  {
    message: 'GPS coordinates are required for cash payments',
    path: ['gpsLatitude'],
  }
);

export type ProcessPaymentFormData = z.infer<typeof processPaymentSchema>;
