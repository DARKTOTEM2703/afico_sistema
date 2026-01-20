/**
 * Loan Domain Types
 * Business logic types for loan management
 */

export type LoanFrequency = 'DAILY' | 'WEEKLY';

export type LoanStatus = 'PENDING' | 'ACTIVE' | 'PAID' | 'OVERDUE' | 'REFINANCED';

export type PaymentStatus = 'PAID' | 'PARTIAL' | 'OVERDUE' | 'PENDING' | 'CURRENT' | 'HOLIDAY';

export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'MERCADO_PAGO' | 'STRIPE' | 'OXXO';

// RN-02: Traffic Light Colors
export type StatusColor = 
  | 'GREEN'       // 🟢 PAID
  | 'RED'         // 🔴 OVERDUE
  | 'BLUE'        // 🔵 CURRENT (today)
  | 'YELLOW'      // 🟡 PARTIAL
  | 'WHITE'       // ⚪ PENDING (future)
  | 'STRIKETHROUGH'; // ❌ HOLIDAY (Sundays)

export interface LoanSummary {
  totalLoans: number;
  activeLoans: number;
  paidLoans: number;
  overdueLoans: number;
  totalPrincipal: number;
  totalCollected: number;
  totalPending: number;
}

export interface PaymentStatistics {
  totalPayments: number;
  totalAmount: number;
  averagePaymentAmount: number;
  onTimePayments: number;
  latePayments: number;
  partialPayments: number;
}

export interface CollectionRoute {
  id: number;
  collectorId: number;
  collectorName: string;
  clients: RouteClient[];
  totalExpected: number;
  totalCollected: number;
  completionPercentage: number;
  date: string;
}

export interface RouteClient {
  clientId: number;
  clientName: string;
  address: string;
  latitude: number;
  longitude: number;
  loanId: number;
  expectedAmount: number;
  collectedAmount: number;
  status: PaymentStatus;
  priority: 'HIGH' | 'MEDIUM' | 'LOW'; // RF-04: Smart routing
  distance?: number; // km from previous client
}
