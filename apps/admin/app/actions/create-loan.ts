'use server';

import { revalidatePath } from 'next/cache';
import { ApiClient } from '@/lib/services/api.service';
import { createLoanSchema } from '@/lib/validators/loan.validator';
import type { CreateLoanRequest, LoanResponse } from '@/lib/types/api.types';

const apiClient = ApiClient.getInstance();

/**
 * Server Action: Create Loan
 * 
 * Communicates with Java Spring Boot Backend
 * Endpoint: POST http://localhost:8080/api/v1/loans
 * 
 * Business Rules:
 * - RN-01: Sunday exclusion applied by backend
 * - RF-06: GPS optional (captured separately for payments)
 * - CE-05: Version field for optimistic locking
 * 
 * SECURITY: Server action runs on server, not exposed to client
 * 
 * @param formData The loan creation form data
 * @returns Success response with created loan or error message
 */
export async function createLoanAction(formData: unknown): Promise<{ success: boolean; data?: LoanResponse; error?: string }> {
  try {
    // 1. Validate input using Zod
    const validatedData = createLoanSchema.parse(formData);
    console.log('✅ Loan data validated (fields omitted for security)');

    // 2. Prepare API request
    const payload: CreateLoanRequest = {
      clientId: validatedData.clientId,
      principalAmount: parseFloat(validatedData.principalAmount),
      interestRate: parseFloat(validatedData.interestRate),
      frequency: validatedData.frequency,
      startDate: validatedData.startDate || new Date().toISOString().split('T')[0],
      numberOfInstallments: parseInt(validatedData.numberOfInstallments),
    };

    console.log('📤 Sending to backend (sensitive data redacted)');

    // 3. Make fetch request to Java backend
    const response = await fetch('http://localhost:8080/api/v1/loans', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${getAuthToken()}`,
      },
      body: JSON.stringify(payload),
    });

    // 4. Handle backend errors
    if (!response.ok) {
      const errorData = await response.json();
      const errorMessage = errorData.message || errorData.error || 'Failed to create loan';
      
      console.error('❌ Backend error:', response.status);
      
      return {
        success: false,
        error: formatErrorMessage(response.status, errorMessage),
      };
    }

    // 5. Parse success response
    const loanData: LoanResponse = await response.json();
    console.log('✅ Loan created successfully');

    // 6. Revalidate cache to refresh dashboard
    revalidatePath('/admin/dashboard');
    revalidatePath('/admin/loans');

    return {
      success: true,
      data: loanData,
    };

  } catch (error) {
    console.error('❌ Error creating loan');

    // Handle Zod validation errors  
    if (error instanceof Error && error.message.includes('validation')) {
      return {
        success: false,
        error: 'Invalid form data',
      };
    }

    return {
      success: false,
      error: 'An unexpected error occurred. Please try again.',
    };
  }
}

/**
 * Get JWT token from storage (SECURITY: Server-side only)
 * @returns The JWT token or empty string
 */
function getAuthToken(): string {
  // Server-side token retrieval
  // In production, use cookies or environment variables
  if (typeof process !== 'undefined' && process.env.JWT_TOKEN) {
    return process.env.JWT_TOKEN;
  }
  return '';
}

/**
 * Format error message based on HTTP status
 * SECURITY: Don't expose internal errors
 * @param status HTTP status code
 * @param message Original error message
 * @returns Formatted user-friendly error message
 */
function formatErrorMessage(status: number, message: string): string {
  const errorMap: Record<number, string> = {
    400: 'Invalid request data',
    401: 'You are not authorized. Please login again.',
    403: 'You do not have permission to create loans.',
    404: 'Client or resource not found.',
    409: 'This loan already exists.',
    500: 'Server error. Please try again later.',
    502: 'Service unavailable. Please try again later.',
  };

  return errorMap[status] || 'An error occurred. Please try again.';
}
