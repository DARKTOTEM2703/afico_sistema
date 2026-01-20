/**
 * API Types - Shared TypeScript DTOs
 * Mirrors backend DTOs for type safety
 * Best Practice: Single source of truth for API contracts
 */

// ============================================================================
// REQUEST DTOs
// ============================================================================

export interface CreateLoanRequest {
  clientId: number;
  principalAmount: number;
  interestRate: number;
  frequency: 'DAILY' | 'WEEKLY';
  numberOfInstallments: number;
  startDate: string; // ISO 8601 format
}

export interface ProcessPaymentRequest {
  loanId: number;
  installmentNumber: number;
  amount: number;
  paymentDate: string; // ISO 8601 format
  paymentMethod: 'CASH' | 'BANK_TRANSFER' | 'MERCADO_PAGO' | 'STRIPE' | 'OXXO';
  gpsLatitude?: number; // RF-06: GPS tracking
  gpsLongitude?: number;
  notes?: string;
  temporaryId?: string; // CE-03: Offline sync
}

// Form-specific type with Zod validation
export type ProcessPaymentFormData = ProcessPaymentRequest

export interface RefinanceLoanRequest {
  originalLoanId: number;
  newPrincipalAmount: number;
  interestRate: number;
  frequency: 'DAILY' | 'WEEKLY';
  numberOfInstallments: number;
  refinancingReason?: string;
}

// ============================================================================
// RESPONSE DTOs
// ============================================================================

export interface LoanResponse {
  id: number;
  clientId: number;
  clientName: string;
  principalAmount: number;
  interestRate: number;
  totalAmount: number;
  totalInterest: number;
  remainingBalance: number;
  frequency: 'DAILY' | 'WEEKLY';
  numberOfInstallments: number;
  paidInstallments: number;
  startDate: string;
  endDate: string;
  status: 'PENDING' | 'ACTIVE' | 'PAID' | 'OVERDUE' | 'REFINANCED';
  previousLoanId?: number; // RN-03: Refinancing
  rolloverBalance?: number;
  rolloverDate?: string;
  createdAt: string;
  updatedAt: string;
  version: number; // CE-05: Optimistic locking
}

export interface PaymentResponse {
  id: number;
  loanId: number;
  installmentNumber: number;
  amount: number;
  expectedAmount: number;
  remainingAmount: number; // CE-01: Partial payments
  paymentDate: string;
  dueDate: string;
  paymentMethod: string;
  status: 'PAID' | 'PARTIAL' | 'OVERDUE' | 'PENDING'; // RN-02: Traffic light
  gpsLatitude?: number; // RF-06: GPS
  gpsLongitude?: number;
  gpsAccuracy?: number;
  notes?: string;
  collectorName?: string;
  createdAt: string;
  updatedAt: string;
}

export interface ClientResponse {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  address: string;
  homeLatitude?: number; // RF-03: Audit map
  homeLongitude?: number;
  documentType: string;
  documentNumber: string;
  photoUrl?: string; // RF-01: S3 storage
  status: 'ACTIVE' | 'INACTIVE' | 'BLACKLISTED';
  totalLoans: number;
  activeLoans: number;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface InstallmentResponse {
  installmentNumber: number;
  dueDate: string;
  amount: number;
  principalAmount: number;
  interestAmount: number;
  remainingBalance: number;
  status: 'PAID' | 'PARTIAL' | 'OVERDUE' | 'PENDING' | 'CURRENT' | 'HOLIDAY';
  statusColor: 'GREEN' | 'RED' | 'BLUE' | 'YELLOW' | 'WHITE' | 'STRIKETHROUGH'; // RN-02
  paidAmount: number;
  paidDate?: string;
  isHoliday: boolean; // RN-01: Sundays excluded
}

export interface AmortizationScheduleResponse {
  loanId: number;
  installments: InstallmentResponse[];
}

export interface ValidationError {
  field: string;
  message: string;
  rejectedValue?: any;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  path: string;
  timestamp: string;
  validationErrors?: ValidationError[];
}

// ============================================================================
// PAGINATED RESPONSES
// ============================================================================

export interface PaginatedResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  pageNumber: number;
  pageSize: number;
  first: boolean;
  last: boolean;
}

// ============================================================================
// AUTH DTOs
// ============================================================================

export interface MagicLinkRequest {
  email: string;
  userType: 'CLIENT' | 'COLLECTOR' | 'ADMIN';
}

export interface MagicLinkResponse {
  message: string;
  expiresIn: number; // seconds
}

export interface AuthTokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
}

export interface UserResponse {
  id: number;
  email: string;
  fullName: string;
  role: 'CLIENT' | 'COLLECTOR' | 'ADMIN';
  photoUrl?: string;
  createdAt: string;
}
