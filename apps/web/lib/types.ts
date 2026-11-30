export interface Client {
  id: string
  name: string
  email: string
  phone: string
  address: string
  city: string
  createdAt: string
  status: "active" | "inactive" | "suspended"
  totalLoans: number
  totalBorrowed: number
}

export interface Loan {
  id: string
  clientId: string
  clientName: string
  loanAmount: number
  dailyPayment: number
  term: number // days
  startDate: string
  endDate: string
  status: "active" | "completed" | "defaulted"
  totalPaid: number
  pendingBalance: number
  nextPaymentDue: string
}

export interface Payment {
  id: number
  date: string
  amount: number
  status: "paid" | "late" | "skipped" | "pending"
  isRestDay: boolean
}

export interface User {
  id: string
  name: string
  email: string
  role: "super_admin" | "admin" | "collector" | "support"
  phone: string
  department: string
  createdAt: string
  lastLogin: string
  status: "active" | "inactive"
}

export interface Settings {
  id: string
  companyName: string
  companyEmail: string
  companyPhone: string
  address: string
  dailyInterestRate: number
  loanProcessingFee: number
  maxLoanAmount: number
  minLoanAmount: number
  defaultLoanTerm: number
  currencySymbol: string
  timeZone: string
}

export interface Collection {
  id: string
  paymentMethod: "cash" | "stripe"
  amount: number
  collectorId: string
}

export interface Collector {
  id: string
  name: string
  email: string
  phone: string
  status: "en_ruta" | "cierre_pendiente" | "inactivo"
  totalCashCollected: number
  totalStripeCollected: number
  collectionsToday: Collection[]
  currentLocation: {
    latitude: number
    longitude: number
  }
  registeredAddress: {
    latitude: number
    longitude: number
  }
  lastUpdated: string
}

export interface MapPin {
  id: string
  type: "registered" | "payment" | "fraud_alert"
  latitude: number
  longitude: number
  clientName: string
  collectorName: string
  amount?: number
}
