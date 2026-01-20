"use client"

import { LoanHeader } from "./loan-header"
import { PaymentGrid } from "./payment-grid"
import { KPICards } from "./kpi-cards"

export function LoanManagement() {
  // Sample data for Fabian Alfredo's loan
  const loanData = {
    clientName: "Fabian Alfredo",
    loanAmount: 8000,
    dailyPayment: 136,
    term: 80,
    startDate: "Nov 21",
    totalPaid: 3400, // 25 days paid × $136
    pendingBalance: 4600,
    nextPaymentDue: "Dec 16",
  }

  return (
    <div className="p-8 bg-background">
      <LoanHeader
        clientName={loanData.clientName}
        loanAmount={loanData.loanAmount}
        dailyPayment={loanData.dailyPayment}
        term={loanData.term}
        startDate={loanData.startDate}
      />

      <PaymentGrid totalPayments={80} paidUntil={25} latePaymentDay={26} />

      <KPICards
        totalPaid={loanData.totalPaid}
        pendingBalance={loanData.pendingBalance}
        nextPaymentDue={loanData.nextPaymentDue}
      />
    </div>
  )
}
