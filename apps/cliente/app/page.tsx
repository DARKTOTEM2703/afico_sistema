"use client"

import { CreditCard, Store, History, CheckCircle2, Clock, AlertCircle } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Card } from "@/components/ui/card"

// Mock client data
const clientData = {
  name: "María García",
  pendingBalance: 450.0,
  nextPaymentDate: "Hoy, 19 Ene",
  totalPayments: 26,
  paidPayments: 12,
  paymentAmount: 150.0,
  payments: [
    { id: 1, status: "paid" },
    { id: 2, status: "paid" },
    { id: 3, status: "paid" },
    { id: 4, status: "paid" },
    { id: 5, status: "paid" },
    { id: 6, status: "paid" },
    { id: 7, status: "paid" },
    { id: 8, status: "paid" },
    { id: 9, status: "paid" },
    { id: 10, status: "paid" },
    { id: 11, status: "paid" },
    { id: 12, status: "paid" },
    { id: 13, status: "current" },
    { id: 14, status: "pending" },
    { id: 15, status: "pending" },
    { id: 16, status: "pending" },
    { id: 17, status: "pending" },
    { id: 18, status: "pending" },
    { id: 19, status: "pending" },
    { id: 20, status: "pending" },
    { id: 21, status: "pending" },
    { id: 22, status: "pending" },
    { id: 23, status: "pending" },
    { id: 24, status: "pending" },
    { id: 25, status: "pending" },
    { id: 26, status: "pending" },
  ],
  recentTransactions: [
    { id: 1, date: "15 Dic 2025", amount: 150.0, status: "paid", method: "Tarjeta" },
    { id: 2, date: "15 Nov 2025", amount: 150.0, status: "paid", method: "OXXO" },
    { id: 3, date: "15 Oct 2025", amount: 150.0, status: "paid", method: "Tarjeta" },
  ],
}

function Header() {
  return (
    <header className="bg-[#0B2B48] px-4 py-4">
      <div className="mx-auto flex max-w-lg items-center justify-center">
        <div className="flex items-center gap-2">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#E6A65D]">
            <span className="text-sm font-bold text-[#0B2B48]">A</span>
          </div>
          <span className="text-xl font-semibold tracking-tight text-white">Afico</span>
        </div>
      </div>
    </header>
  )
}

function HeroSection() {
  return (
    <section className="bg-[#0B2B48] px-4 pb-8 pt-4">
      <div className="mx-auto max-w-lg text-center">
        <p className="mb-2 text-sm font-medium text-[#E6A65D]">Tu Saldo Pendiente</p>
        <h1 className="mb-2 text-5xl font-bold tracking-tight text-white">
          ${clientData.pendingBalance.toFixed(2)}
        </h1>
        <div className="flex items-center justify-center gap-2 text-white/80">
          <AlertCircle className="h-4 w-4 text-[#E6A65D]" />
          <p className="text-sm">
            Próximo pago: <span className="font-semibold text-white">{clientData.nextPaymentDate}</span>
          </p>
        </div>
      </div>
    </section>
  )
}

function PaymentProgress() {
  const progressPercent = (clientData.paidPayments / clientData.totalPayments) * 100

  return (
    <Card className="mx-4 -mt-4 border-0 bg-white p-5 shadow-lg">
      <div className="mb-4 flex items-center justify-between">
        <h2 className="text-sm font-semibold text-[#0B2B48]">Tu Progreso</h2>
        <span className="text-sm font-medium text-[#0B2B48]">
          Llevas{" "}
          <span className="font-bold text-[#22C55E]">{clientData.paidPayments}</span> de{" "}
          <span className="font-bold">{clientData.totalPayments}</span> pagos
        </span>
      </div>

      {/* Progress bar */}
      <div className="mb-5 h-2.5 w-full overflow-hidden rounded-full bg-gray-100">
        <div
          className="h-full rounded-full bg-[#22C55E] transition-all duration-500"
          style={{ width: `${progressPercent}%` }}
        />
      </div>

      {/* Payment dots grid (Semáforo) */}
      <div className="grid grid-cols-13 gap-1.5">
        {clientData.payments.map((payment) => (
          <div
            key={payment.id}
            className={`flex h-6 w-6 items-center justify-center rounded-full text-xs font-medium transition-all ${
              payment.status === "paid"
                ? "bg-[#22C55E] text-white"
                : payment.status === "current"
                  ? "bg-[#3B82F6] text-white ring-2 ring-[#3B82F6]/30"
                  : "bg-gray-200 text-gray-500"
            }`}
          >
            {payment.id}
          </div>
        ))}
      </div>

      {/* Legend */}
      <div className="mt-4 flex items-center justify-center gap-4 text-xs">
        <div className="flex items-center gap-1.5">
          <div className="h-3 w-3 rounded-full bg-[#22C55E]" />
          <span className="text-gray-600">Pagado</span>
        </div>
        <div className="flex items-center gap-1.5">
          <div className="h-3 w-3 rounded-full bg-[#3B82F6]" />
          <span className="text-gray-600">Actual</span>
        </div>
        <div className="flex items-center gap-1.5">
          <div className="h-3 w-3 rounded-full bg-gray-200" />
          <span className="text-gray-600">Pendiente</span>
        </div>
      </div>
    </Card>
  )
}

function PaymentActions() {
  return (
    <section className="mx-4 mt-6">
      <div className="mx-auto max-w-lg space-y-3">
        {/* Primary CTA - Card Payment */}
        <Button
          className="h-14 w-full gap-3 bg-[#E6A65D] text-base font-semibold text-[#0B2B48] shadow-md hover:bg-[#d4954c] active:scale-[0.98]"
          size="lg"
        >
          <CreditCard className="h-5 w-5" />
          Pagar ahora con Tarjeta
        </Button>

        {/* Secondary CTA - OXXO Reference */}
        <Button
          variant="outline"
          className="h-14 w-full gap-3 border-2 border-[#0B2B48] bg-transparent text-base font-semibold text-[#0B2B48] hover:bg-[#0B2B48]/5 active:scale-[0.98]"
          size="lg"
        >
          <Store className="h-5 w-5" />
          Generar Referencia OXXO
        </Button>

        {/* Tertiary Link - History */}
        <button
          type="button"
          className="flex w-full items-center justify-center gap-2 py-3 text-sm font-medium text-[#0B2B48]/70 transition-colors hover:text-[#0B2B48]"
        >
          <History className="h-4 w-4" />
          Ver historial completo
        </button>
      </div>
    </section>
  )
}

function RecentTransactions() {
  return (
    <section className="mx-4 mt-8 pb-8">
      <div className="mx-auto max-w-lg">
        <h2 className="mb-4 text-sm font-semibold text-[#0B2B48]">Últimas Transacciones</h2>
        <div className="space-y-3">
          {clientData.recentTransactions.map((transaction) => (
            <div
              key={transaction.id}
              className="flex items-center justify-between rounded-xl bg-white p-4 shadow-sm"
            >
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-full bg-[#22C55E]/10">
                  <CheckCircle2 className="h-5 w-5 text-[#22C55E]" />
                </div>
                <div>
                  <p className="text-sm font-medium text-[#0B2B48]">{transaction.date}</p>
                  <p className="text-xs text-gray-500">{transaction.method}</p>
                </div>
              </div>
              <div className="text-right">
                <p className="text-sm font-semibold text-[#0B2B48]">
                  ${transaction.amount.toFixed(2)}
                </p>
                <p className="text-xs font-medium text-[#22C55E]">Pagado</p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  )
}

function EncouragingMessage() {
  return (
    <div className="mx-4 mt-4">
      <div className="mx-auto max-w-lg rounded-xl bg-[#22C55E]/10 p-4 text-center">
        <p className="text-sm font-medium text-[#0B2B48]">
          <span className="mr-1">Vas muy bien, {clientData.name.split(" ")[0]}!</span>
          <span className="text-gray-600">Solo te faltan {clientData.totalPayments - clientData.paidPayments} pagos para liquidar.</span>
        </p>
      </div>
    </div>
  )
}

export default function ClientPortal() {
  return (
    <div className="min-h-screen bg-[#F8FAFC]">
      <Header />
      <HeroSection />
      <PaymentProgress />
      <EncouragingMessage />
      <PaymentActions />
      <RecentTransactions />
    </div>
  )
}
