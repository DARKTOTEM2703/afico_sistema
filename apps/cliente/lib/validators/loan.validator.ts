/**
 * Loan Validators - Zod schemas for loan forms
 * Best Practice: Client-side validation matching backend constraints
 */

import { z } from 'zod';

export const createLoanSchema = z.object({
  clientId: z.number().positive('Client ID must be positive'),
  
  principalAmount: z
    .number()
    .min(100, 'Minimum loan amount is $100')
    .max(100000, 'Maximum loan amount is $100,000'),
  
  interestRate: z
    .number()
    .min(0, 'Interest rate cannot be negative')
    .max(100, 'Interest rate cannot exceed 100%'),
  
  frequency: z.enum(['DAILY', 'WEEKLY'], {
    errorMap: () => ({ message: 'Frequency must be DAILY or WEEKLY' }),
  }),
  
  numberOfInstallments: z
    .number()
    .int()
    .min(1, 'Minimum 1 installment')
    .max(365, 'Maximum 365 installments'),
  
  startDate: z.string().refine(
    (date) => {
      const d = new Date(date);
      return d >= new Date(new Date().setHours(0, 0, 0, 0));
    },
    { message: 'Start date cannot be in the past' }
  ),
});

export const refinanceLoanSchema = z.object({
  originalLoanId: z.number().positive('Original loan ID must be positive'),
  
  newPrincipalAmount: z
    .number()
    .min(100, 'Minimum loan amount is $100')
    .max(100000, 'Maximum loan amount is $100,000'),
  
  interestRate: z
    .number()
    .min(0, 'Interest rate cannot be negative')
    .max(100, 'Interest rate cannot exceed 100%'),
  
  frequency: z.enum(['DAILY', 'WEEKLY']),
  
  numberOfInstallments: z
    .number()
    .int()
    .min(1, 'Minimum 1 installment')
    .max(365, 'Maximum 365 installments'),
  
  refinancingReason: z
    .string()
    .max(500, 'Reason cannot exceed 500 characters')
    .optional(),
});

export type CreateLoanFormData = z.infer<typeof createLoanSchema>;
export type RefinanceLoanFormData = z.infer<typeof refinanceLoanSchema>;
