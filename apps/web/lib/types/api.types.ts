/** Contrato de la API (/api/v1). Las fechas sin hora llegan como "AAAA-MM-DD" en la zona horaria del negocio. */
import type { UserRole } from "./auth.types";

export interface Page<T> {
  items: T[];
  total: number;
}

export type LoanStatus = "ACTIVE" | "OVERDUE" | "DEFAULTED" | "PAID" | "ROLLED_OVER" | "CANCELLED" | "PENDING";
export type PaymentStatus = "AL_CORRIENTE" | "ATRASADO" | "MUY_ATRASADO" | "PROLONGADO";
export type Frequency = "DAILY" | "WEEKLY" | "BIWEEKLY" | "MONTHLY";
/** AMORTIZED: cuota fija sobre saldos, tasa anual. FLAT: cargo fijo sobre el capital por todo el plazo. */
export type InterestMethod = "AMORTIZED" | "FLAT";

export interface Loan {
  id: string;
  loanCode: string;
  clientId: string;
  clientName: string;
  clientPhone?: string | null;
  clientAddress?: string | null;
  collectorId?: string | null;
  collectorName?: string | null;
  amount: number;
  interestRate: number;
  interestMethod: InterestMethod;
  termMonths?: number;
  totalAmount: number;
  paidAmount: number;
  balance: number;
  paymentFrequency: string;
  paymentAmount: number;
  numberOfInstallments: number;
  startDate: string;
  dueDate: string;
  nextPaymentDate?: string | null;
  lastPaymentDate?: string | null;
  status: LoanStatus;
  paymentStatus: PaymentStatus;
  daysOverdue: number;
  previousLoanId?: string | null;
  createdAt: string;
  /** Pago adelantado sin aplicar todavía. */
  creditBalance: number;
  moratoryDue: number;
  /** Saldo pendiente más interés moratorio: lo máximo que se puede cobrar. */
  totalDue: number;
  /** No se puede determinar la mora: faltan datos del contrato o el calendario. */
  moratoryReviewPending: boolean;
  /** Interés pactado que no se cobra por haber liquidado antes; totalAmount ya lo descuenta. */
  interestNotCharged: number;
}

/** Lo que cuesta dejar en cero hoy un préstamo de cuota fija sobre saldos. */
export interface PayoffQuote {
  asOf: string;
  principal: number;
  interestOverdue: number;
  interestCurrent: number;
  moratory: number;
  credit: number;
  amount: number;
  interestNotCharged: number;
}

export interface Settlement {
  kind: "PAYOFF" | "REFINANCE";
  settledOn: string;
  newLoanId?: number | null;
  principal: number;
  interestOverdue: number;
  interestCurrent: number;
  moratory: number;
  creditUsed: number;
  amount: number;
  interestNotCharged: number;
}

/** Con cuota fija sobre saldos se captura el plazo en meses; con cargo fijo, el número de cuotas. */
export interface LoanTerms {
  principalAmount: number;
  interestRate: number;
  frequency: Frequency;
  interestMethod: InterestMethod;
  termMonths?: number;
  numberOfInstallments?: number;
}

export interface NewLoan extends LoanTerms {
  /** Identifica el envío: repetirlo devuelve el mismo préstamo. */
  requestId?: string;
  clientId: string;
  /** Fecha del primer pago; sobre saldos, sin ella es un periodo después de la fecha de negocio. */
  startDate?: string;
  collectorId?: string;
}

export interface LoanQuote {
  interestMethod: InterestMethod;
  installments: number;
  installmentAmount: number;
  lastInstallmentAmount: number;
  totalInterest: number;
  totalPayable: number;
  firstDueDate: string;
  lastDueDate: string;
  explanation: string;
}

export interface OverdueInstallment {
  number: number;
  dueDate: string;
  days: number;
  principal: number;
  interest: number;
  moratory: number;
  total: number;
}

/** De dónde sale cada importe. Un campo ausente no se puede determinar: está pendiente de revisión. */
export interface LoanStatement {
  asOf: string;
  interestMethod: InterestMethod;
  methodExplanation: string;
  principal: number;
  interestRate: number;
  frequency: string;
  installments: number;
  termMonths?: number;
  installmentAmount: number;
  totalInterest: number;
  totalPayable: number;
  paid: number;
  balance: number;
  credit: number;
  scheduled: boolean;
  principalPaid?: number;
  interestPaid?: number;
  paidOutside?: number;
  interestOverdue?: number;
  interestUpcoming?: number;
  moratoryPaid: number;
  moratoryWaived: number;
  moratoryDue: number;
  level: PaymentStatus;
  daysOverdue: number;
  overdueInstallments: OverdueInstallment[];
  overduePrincipal?: number;
  overdueTotal?: number;
  dueToday?: number;
  totalDue: number;
  reviewReasons: string[];
  interestNotCharged: number;
  settlements: Settlement[];
}

export interface DelinquencyRanges {
  recentMaxDays: number;
  followUpMaxDays: number;
}

export interface Installment {
  number: number;
  dueDate: string;
  principal: number;
  interest: number;
  expectedAmount: number;
  paidAmount: number;
  paymentDate?: string | null;
  status: "PENDING" | "PARTIAL" | "PAID" | "OVERDUE";
  moratoryDue: number;
  interestNotCharged: number;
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
  fecha: string;
  rangos: DelinquencyRanges;
  semaforo: {
    levels: { level: PaymentStatus; loans: number }[];
    late: { loanId: string; loanCode: string; clientName: string; daysOverdue: number; level: PaymentStatus; balance: number }[];
  };
}

export interface SimulationMode {
  mode: "SIMULATION";
  realDate: string;
  businessDate: string;
  /** Días máximos entre el alta de un préstamo y su primer pago. */
  maxDaysToFirstPayment: number;
}

export interface SimulationDate {
  realDate: string;
  businessDate: string;
  simulated: boolean;
  futurePayments: number;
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
  collectorName?: string | null;
  gpsValidated?: boolean | null;
  qrValidated?: boolean | null;
  distanceMeters?: number | null;
  status: string;
  refundedAmount: number;
  /** Solo en los cobros de hoy: lo que ya no se entrega en efectivo. */
  cashDeducted?: number;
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
  gpsValidated?: boolean | null;
  qrValidated?: boolean | null;
  distanceMeters?: number | null;
  warning?: string | null;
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
  phoneNumber?: string | null;
  role: UserRole;
  status: "ACTIVE" | "INACTIVE" | "SUSPENDED" | "DELETED";
  lastLogin?: string | null;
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
  paymentId?: number | null;
  paymentCode?: string | null;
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
  /** Solo en la revisión de un cobro que pagaría interés que todavía no se genera. */
  ahead?: { interest: number; payoffAmount: number; payoffSavings: number } | null;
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
  rate?: number | null;
  ratePeriod?: RatePeriod | null;
  dayBasis?: number | null;
  rounding?: Rounding | null;
  accrualStart?: string | null;
  contractReference?: string | null;
  /** Desde qué día rigen; hoy si falta. */
  effectiveFrom?: string | null;
  /** Corrección hacia atrás: la autoriza otra persona. */
  retroactive?: boolean;
  reason?: string | null;
}

export interface TermsChange {
  id: number;
  rate?: number | null;
  ratePeriod?: RatePeriod | null;
  effectiveFrom: string;
  retroactive: boolean;
  reduces: boolean;
  reason?: string | null;
  moratoryBefore: number;
  moratoryAfter: number;
  status: "REQUESTED" | "APPLIED" | "REJECTED";
  requestedBy: string;
  requestedAt: string;
  decidedBy?: string | null;
  decidedAt?: string | null;
  mine: boolean;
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
  consent?: { reference: string; recordedAt: string } | null;
  legalFigure: string;
  pendingTerms?: TermsChange | null;
}

export type AdjustmentType = "PAYMENT_REFUND" | "ADVANCE_RETURN" | "MORATORY_WAIVER";

export interface AdjustmentInput {
  type: AdjustmentType;
  paymentId?: number;
  amount: number;
  reason: string;
}

export type CashSource = "OFFICE" | "COLLECTOR" | "CAPTURE_ERROR";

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
  /** Quién entrega el dinero; sin dato en devoluciones anteriores y en lo que no es devolución de un pago. */
  cashDeliveredBy?: CashSource | null;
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
  offers: {
    principal: number;
    interestRate: number;
    frequency: Frequency;
    interestMethod: InterestMethod;
    installments?: number;
    termMonths?: number;
    startDate?: string;
  }[];
  scenarios: { name: string; uncollectedPercent: number; operatingCost: number; delayDays: number }[];
  moratory?: { rate: number; ratePeriod: RatePeriod; dayBasis: number | null; rounding: Rounding };
  clientId?: number;
}

export interface SimulationResult {
  nature: "ESTIMACION";
  offers: {
    offer: {
      conditions: {
        principal: number;
        interestRate: number;
        frequency: Frequency;
        method: InterestMethod;
        installments: number;
        termMonths?: number;
      };
      startDate: string;
    };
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
