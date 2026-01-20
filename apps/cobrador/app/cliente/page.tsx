"use client"

import { ClientHeader } from "@/components/afico/client-header"
import { ProgressDots } from "@/components/afico/progress-dots"
import { CreditCard, Store, Clock, ChevronRight, CheckCircle } from "lucide-react"

export default function ClientPortal() {
  const balance = 450.0
  const nextPaymentDate = "Hoy, 19 Ene"
  const totalPayments = 26
  const paidPayments = 12

  const handlePayWithCard = () => {
    alert("Redirigiendo a Stripe...")
  }

  const handleGenerateOxxoRef = () => {
    alert("Generando referencia OXXO...")
  }

  return (
    <div className="min-h-screen bg-gray-50 max-w-[430px] mx-auto">
      {/* Header */}
      <ClientHeader />

      {/* Main Content */}
      <main className="px-4 pt-6 pb-8">
        {/* Hero Section - Balance */}
        <div className="bg-gradient-to-br from-[var(--color-afico-navy)] to-[#153d5e] rounded-2xl p-6 text-white mb-6 shadow-lg">
          <div className="flex items-center gap-2 mb-2">
            <CheckCircle className="w-5 h-5 text-[var(--color-afico-gold)]" />
            <p className="text-white/80 text-sm">Tu Saldo Pendiente</p>
          </div>
          <p className="text-5xl font-bold mb-3">
            ${balance.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </p>
          <div className="flex items-center gap-2 text-[var(--color-afico-gold)]">
            <Clock className="w-4 h-4" />
            <span className="text-sm font-medium">
              Próximo pago: {nextPaymentDate}
            </span>
          </div>
        </div>

        {/* Progress Dots / Semáforo */}
        <div className="mb-6">
          <ProgressDots total={totalPayments} paid={paidPayments} />
        </div>

        {/* Payment Actions */}
        <div className="space-y-4">
          <h3 className="text-lg font-semibold text-[var(--color-afico-navy)]">
            Opciones de pago
          </h3>

          {/* Primary: Pay with Card */}
          <button
            type="button"
            onClick={handlePayWithCard}
            className="w-full bg-[var(--color-afico-gold)] hover:bg-[var(--color-afico-gold-dark)] text-[var(--color-afico-navy)] font-bold py-4 px-5 rounded-xl transition-colors flex items-center justify-between min-h-[64px] shadow-md"
          >
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[var(--color-afico-navy)]/10 rounded-lg flex items-center justify-center">
                <CreditCard className="w-6 h-6" />
              </div>
              <div className="text-left">
                <span className="block text-base">Pagar ahora con Tarjeta</span>
                <span className="block text-xs font-normal opacity-70">Débito o crédito</span>
              </div>
            </div>
            <ChevronRight className="w-6 h-6" />
          </button>

          {/* Secondary: OXXO Reference */}
          <button
            type="button"
            onClick={handleGenerateOxxoRef}
            className="w-full bg-white hover:bg-gray-50 text-[var(--color-afico-navy)] font-bold py-4 px-5 rounded-xl transition-colors flex items-center justify-between min-h-[64px] border border-gray-200 shadow-sm"
          >
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#FFF1E0] rounded-lg flex items-center justify-center">
                <Store className="w-6 h-6 text-[#FF6600]" />
              </div>
              <div className="text-left">
                <span className="block text-base">Generar Referencia OXXO</span>
                <span className="block text-xs font-normal text-gray-500">Paga en efectivo</span>
              </div>
            </div>
            <ChevronRight className="w-6 h-6 text-gray-400" />
          </button>
        </div>

        {/* Tertiary: View History */}
        <div className="mt-6 text-center">
          <button
            type="button"
            className="text-[var(--color-afico-navy)] font-medium text-sm hover:underline inline-flex items-center gap-1"
          >
            Ver historial completo
            <ChevronRight className="w-4 h-4" />
          </button>
        </div>

        {/* Friendly Message */}
        <div className="mt-8 bg-[var(--color-afico-green)]/10 rounded-xl p-4 text-center">
          <p className="text-[var(--color-afico-green)] font-medium text-sm">
            ¡Vas muy bien! Solo te faltan {totalPayments - paidPayments} pagos para liquidar tu préstamo.
          </p>
        </div>
      </main>
    </div>
  )
}
