'use server';

import { revalidatePath } from 'next/cache';
import { ApiClient } from '../api.service';
import { createLoanSchema } from '../validators/loan.validator';
import type { CreateLoanRequest, LoanResponse } from '../types/api.types';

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
 * @param formData The loan creation form data
 * @returns Success response with created loan or error message
 */
export async function createLoanAction(formData: unknown): Promise<{ success: boolean; data?: LoanResponse; error?: string }> {
  try {
    // 1. Validate input using Zod
    const validatedData = createLoanSchema.parse(formData);
    console.log('✅ Loan data validated:', validatedData);

    // 2. Prepare API request
    const payload: CreateLoanRequest = {
      clientId: validatedData.clientId,
      principalAmount: parseFloat(validatedData.principalAmount),
      interestRate: parseFloat(validatedData.interestRate),
      frequency: validatedData.frequency,
      startDate: validatedData.startDate || new Date().toISOString().split('T')[0],
      numberOfInstallments: parseInt(validatedData.numberOfInstallments),
    };

    console.log('📤 Sending to backend:', payload);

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
      
      console.error('❌ Backend error:', response.status, errorMessage);
      
      return {
        success: false,
        error: formatErrorMessage(response.status, errorMessage),
      };
    }

    // 5. Parse success response
    const loanData: LoanResponse = await response.json();
    console.log('✅ Loan created successfully:', loanData);

    // 6. Revalidate cache to refresh dashboard
    revalidatePath('/admin/dashboard');
    revalidatePath('/admin/loans');

    return {
      success: true,
      data: loanData,
    };

  } catch (error) {
    console.error('❌ Error creating loan:', error);

    // Handle Zod validation errors
    if (error instanceof Error && error.message.includes('validation')) {
      return {
        success: false,
        error: 'Invalid form data: ' + error.message,
      };
    }

    return {
      success: false,
      error: 'An unexpected error occurred. Please try again.',
    };
  }
}

/**
 * Get JWT token from storage
 * @returns The JWT token or empty string
 */
function getAuthToken(): string {
  // In Next.js server actions, we might use cookies
  // This is a placeholder - adjust based on your auth implementation
  if (typeof window !== 'undefined') {
    return localStorage.getItem('auth_token') || '';
  }
  return '';
}

/**
 * Format error message based on HTTP status
 * @param status HTTP status code
 * @param message Original error message
 * @returns Formatted user-friendly error message
 */
function formatErrorMessage(status: number, message: string): string {
  const errorMap: Record<number, string> = {
    400: `Invalid request: ${message}`,
    401: 'You are not authorized. Please login again.',
    403: 'You do not have permission to create loans.',
    404: 'Client or resource not found.',
    409: 'This loan already exists.',
    500: 'Server error. Please try again later.',
    502: 'Service unavailable. Please try again later.',
  };

  return errorMap[status] || message;
}
