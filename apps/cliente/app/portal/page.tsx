import WelcomeHeader from "@/components/portal/welcome-header"
import LoanSummary from "@/components/portal/loan-summary"
import LoanProgress from "@/components/portal/loan-progress"
import PaymentHistory from "@/components/portal/payment-history"
import RecentTransactions from "@/components/portal/recent-transactions"

export default function ClientPortal() {
  return (
    <div className="min-h-screen bg-background">
      {/* Welcome Header */}
      <WelcomeHeader />

      {/* Main Content */}
      <main className="mx-auto max-w-4xl px-4 py-8 md:px-6 md:py-12">
        {/* Loan Summary Card - Hero Section */}
        <LoanSummary />

        {/* Loan Progress */}
        <div className="mt-8">
          <LoanProgress />
        </div>

        {/* Two Column Layout for Payment History and Recent Transactions */}
        <div className="mt-8 grid gap-8 md:grid-cols-2">
          <PaymentHistory />
          <RecentTransactions />
        </div>
      </main>
    </div>
  )
}
