/** Contrato de la API (/api/v1). Las fechas sin hora llegan como "AAAA-MM-DD" en la zona horaria del negocio. */
import type { UserRole } from "./auth.types";

export interface Page<T> {
  items: T[];
  total: number;
}

export type LoanStatus = "ACTIVE" | "OVERDUE" | "DEFAULTED" | "PAID" | "ROLLED_OVER" | "CANCELLED" | "PENDING";
export type PaymentStatus = "AL_CORRIENTE" | "ATRASADO" | "MUY_ATRASADO";
export type Frequency = "DAILY" | "WEEKLY" | "BIWEEKLY" | "MONTHLY";

export interface Loan {
  id: string;
  loanCode: string;
  clientId: string;
  clientName: string;
  clientPhone: string | null;
  clientAddress: string | null;
  collectorId: string | null;
  collectorName: string | null;
  amount: number;
  interestRate: number;
  totalAmount: number;
  paidAmount: number;
  balance: number;
  paymentFrequency: string;
  paymentAmount: number;
  numberOfInstallments: number;
  startDate: string;
  dueDate: string;
  nextPaymentDate: string | null;
  lastPaymentDate: string | null;
  status: LoanStatus;
  paymentStatus: PaymentStatus;
  daysOverdue: number;
  previousLoanId: string | null;
  createdAt: string;
  /** Pago adelantado sin aplicar todavía. */
  creditBalance: number;
  moratoryDue: number;
  /** Saldo pendiente más interés moratorio: lo máximo que se puede cobrar. */
  totalDue: number;
  /** No se puede determinar la mora: faltan datos del contrato o el calendario. */
  moratoryReviewPending: boolean;
}

export interface NewLoan {
  clientId: string;
  principalAmount: number;
  interestRate: number;
  frequency: Frequency;
  numberOfInstallments: number;
  startDate: string;
  collectorId?: string;
}

export interface Installment {
  number: number;
  dueDate: string;
  principal: number;
  interest: number;
  expectedAmount: number;
  paidAmount: number;
  paymentDate: string | null;
  status: "PENDING" | "PARTIAL" | "PAID" | "OVERDUE";
  moratoryDue: number;
}

export interface RouteStop {
  loanId: string;
  loanCode: string;
  clientId: string;
  clientName: string;
  phone: string | null;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  collectorName: string | null;
  amountDue: number;
  balance: number;
  daysOverdue: number;
  paymentStatus: PaymentStatus;
  /** De 0 (vence hoy) a 100; el servidor ya entrega la ruta en este orden. */
  priority: number;
  reasons: string[];
}

export interface PortfolioSummary {
  headline: string;
  findings: string[];
  actions: string[];
  /** Frases descartadas por citar cifras que no están en los datos. */
  omitted: number;
  generatedAt: string;
}

export interface Dashboard {
  capitalColocado: number;
  prestamosActivos: number;
  saldoPendiente: number;
  montoRecuperado: number;
  tasaRecuperacion: number;
  morosos: number;
  saldoVencido: number;
  carteraEnRiesgo: number;
  muyAtrasados: number;
  saldoMuyAtrasado: number;
  cobradoresActivos: number;
  pagosHoy: number;
  montoRecuperadoHoy: number;
  cobranzaDiaria: { fecha: string; total: number }[];
}

export interface Payment {
  id: number;
  paymentCode: string;
  amount: number;
  paymentMethod: string;
  paymentDate: string;
  clientName: string;
  loanId: string;
  loanCode: string;
  collectorName: string | null;
  gpsValidated: boolean | null;
  qrValidated: boolean | null;
  distanceMeters: number | null;
  status: string;
}

export interface NewPayment {
  loanId: string;
  amount: number;
  paymentMethod: string;
  /** Identifica el intento: reenviarlo con el mismo id nunca cobra dos veces. */
  temporaryId: string;
  collectorLatitude?: number;
  collectorLongitude?: number;
  qrCode?: string;
  notes?: string;
}

export interface PaymentReceipt {
  success: boolean;
  duplicate: boolean;
  paymentId: number;
  paymentCode: string;
  amount: number;
  newBalance: number;
  loanStatus: LoanStatus;
  gpsValidated: boolean | null;
  qrValidated: boolean | null;
  distanceMeters: number | null;
  warning: string | null;
}

export interface Client {
  id: string;
  clientCode: string;
  fullName: string;
  phone: string;
  email?: string;
  address: string;
  city?: string;
  state?: string;
  latitude?: number;
  longitude?: number;
  identificationNumber?: string;
  notes?: string;
  status: "ACTIVE" | "INACTIVE" | "SUSPENDED";
  createdAt: string;
  portalLinkExpiresAt?: string;
}

export type ClientInput = Pick<Client, "fullName" | "phone" | "address"> &
  Partial<Omit<Client, "id" | "clientCode" | "createdAt" | "portalLinkExpiresAt">>;

export interface PortalLink {
  url: string;
  expiresAt: string;
}

export interface PortalClient {
  fullName: string;
  clientCode: string;
  qrToken: string;
}

/** invitationSent: si salió el correo con el enlace; ausente cuando se asignó una contraseña temporal. */
export type CreatedUser = StaffUser & { invitationSent?: boolean };

export interface StaffUser {
  id: string;
  email: string;
  fullName: string;
  phoneNumber: string | null;
  role: UserRole;
  status: "ACTIVE" | "INACTIVE" | "SUSPENDED" | "DELETED";
  lastLogin: string | null;
}

export interface CollectorOption {
  id: string;
  fullName: string;
}

export interface CollectorPosition {
  collectorId: string;
  collectorName: string;
  latitude: number;
  longitude: number;
  accuracy: number | null;
  updatedAt: string;
}

/** A dónde fue cada peso de un pago. */
export interface Breakdown {
  paymentId: number | null;
  paymentCode: string | null;
  status: string;
  received: number;
  toInterest: number;
  toMoratory: number;
  toPrincipal: number;
  toBalance: number;
  toCredit: number;
  refunded: number;
  installments: { number: number; dueDate: string; interest: number; moratory: number; principal: number; fullyPaid: boolean }[];
  pendingInstallments: number[];
  balance: number;
  totalDue: number;
  moratoryCalculations: MoratoryCalculation[];
  notes: string[];
}

export interface MoratoryCalculation {
  installment: number;
  from: string;
  to: string;
  days: number;
  principal: number;
  amount: number;
  installmentTotal: number;
  charged: number;
  rate: number;
  ratePeriod: RatePeriod;
  dayBasis: number | null;
  rounding: Rounding;
}

export type RatePeriod = "ANNUAL" | "MONTHLY" | "DAILY";
export type Rounding = "HALF_UP" | "HALF_EVEN" | "DOWN";

export interface MoratoryTermsInput {
  rate: number | null;
  ratePeriod: RatePeriod | null;
  dayBasis: number | null;
  rounding: Rounding | null;
  accrualStart: string | null;
  contractReference: string | null;
}

export interface LoanFinance {
  balance: number;
  credit: number;
  creditToReturn: number;
  moratoryDue: number;
  totalDue: number;
  reviewReasons: string[];
  terms: MoratoryTermsInput & { missing: string[] };
  moratoryLines: { installment: number; from: string; to: string; days: number; principal: number; amount: number }[];
  consent: { reference: string; recordedAt: string } | null;
  legalFigure: string;
}

export type AdjustmentType = "PAYMENT_REFUND" | "ADVANCE_RETURN" | "MORATORY_WAIVER";

export interface AdjustmentInput {
  type: AdjustmentType;
  paymentId?: number;
  amount: number;
  reason: string;
}

export interface Adjustment {
  id: number;
  type: AdjustmentType;
  paymentId: number | null;
  amount: number;
  reason: string;
  status: "REQUESTED" | "AUTHORIZED" | "EXECUTED" | "REJECTED";
  requestedBy: string | null;
  requestedAt: string;
  authorizedBy: string | null;
  executedBy: string | null;
  reference: string | null;
  /** La pidió quien consulta: no puede autorizarla. */
  mine: boolean;
}

export interface AdjustmentEffect {
  balanceBefore: number;
  balanceAfter: number;
  creditBefore: number;
  creditAfter: number;
  moratoryBefore: number;
  moratoryAfter: number;
  reopenedInstallments: number[];
}

export interface Reconciliation {
  matches: boolean;
  recordedPaid: number;
  moneyReceived: number;
  differences: { concept: string; recorded: number; expected: number }[];
  pending: string[];
}

export interface SimulationIndicator {
  key: string;
  label: string;
  nature: "SIMULADO" | "PROYECTADO" | "ESTIMACION";
  formula: string;
  total: number;
  lines: { reference: string; detail: string; date: string | null; amount: number }[];
}

export interface SimulationBoard {
  mode: "SIMULATION";
  from: string;
  to: string;
  asOf: string;
  indicators: SimulationIndicator[];
  notes: string[];
  real: { enabled: boolean; note: string };
}

export interface EstimatedExpense {
  id: number;
  name: string;
  category: "NEGOCIO" | "TECNICO";
  monthlyAmount: number;
}

export interface SimulationInput {
  offers: { principal: number; interestRate: number; frequency: Frequency; installments: number; startDate: string }[];
  scenarios: { name: string; uncollectedPercent: number; operatingCost: number; delayDays: number }[];
  moratory?: { rate: number; ratePeriod: RatePeriod; dayBasis: number | null; rounding: Rounding };
  clientId?: number;
}

export interface SimulationResult {
  nature: "ESTIMACION";
  offers: {
    offer: SimulationInput["offers"][number];
    installmentAmount: number;
    totalInterest: number;
    totalPayable: number;
    lastDueDate: string;
    scenarios: {
      scenario: string;
      expectedCollected: number;
      expectedLoss: number;
      moratoryIncome: number;
      operatingCost: number;
      estimatedResult: number;
    }[];
  }[];
  client: {
    loans: number;
    paidOff: number;
    open: number;
    openBalance: number;
    overdueInstallments: number;
    maxDaysOverdue: number;
  } | null;
  assumptions: string[];
}
