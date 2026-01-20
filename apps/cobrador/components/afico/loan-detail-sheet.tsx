"use client"

import { X, CheckCircle2, AlertCircle, MinusCircle } from "lucide-react"
import { PaymentGrid, type PaymentDay } from "./payment-grid"
import type { Client } from "./client-card"

interface LoanDetailSheetProps {
  client: Client | null
  isOpen: boolean
  onClose: () => void
  onFullPayment: () => void
  onPartialPayment: () => void
  onNoPayment: () => void
}

// Generate mock payment data
function generatePayments(): PaymentDay[] {
  const payments: PaymentDay[] = []
  const today = 15
  
  for (let i = 1; i <= 26; i++) {
    let status: PaymentDay["status"]
    if (i < today - 2) {
      status = "paid"
    } else if (i === today - 2 || i === today - 1) {
      status = Math.random() > 0.5 ? "paid" : "missed"
    } else if (i === today) {
      status = "today"
    } else {
      status = "future"
    }
    
    payments.push({
      day: i,
      status,
      date: new Date(),
    })
  }
  
  return payments
}

export function LoanDetailSheet({
  client,
  isOpen,
  onClose,
  onFullPayment,
  onPartialPayment,
  onNoPayment,
}: LoanDetailSheetProps) {
  if (!isOpen || !client) return null

  const payments = generatePayments()
  const paidDays = payments.filter((p) => p.status === "paid").length
  const totalDays = 26
  const outstandingBalance = 1500.0

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-end justify-center">
      <div className="bg-gray-50 w-full max-w-[430px] rounded-t-3xl max-h-[90vh] overflow-hidden flex flex-col animate-in slide-in-from-bottom duration-300">
        {/* Header */}
        <div className="bg-[var(--color-afico-navy)] text-white p-4 flex items-center justify-between">
          <div>
            <h2 className="font-bold text-lg">{client.name}</h2>
            <p className="text-white/70 text-sm">{client.address}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-2 hover:bg-white/10 rounded-lg transition-colors"
          >
            <X className="w-6 h-6" />
          </button>
        </div>

        {/* Content */}
        <div className="flex-1 overflow-y-auto p-4">
          {/* Outstanding Balance */}
          <div className="bg-white rounded-xl p-6 text-center shadow-sm border border-gray-100 mb-4">
            <p className="text-sm text-gray-500 uppercase tracking-wide mb-1">Saldo Pendiente</p>
            <p className="text-4xl font-bold text-[var(--color-afico-navy)]">
              ${outstandingBalance.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
            </p>
            <p className="text-sm text-gray-500 mt-2">
              Pago de hoy: <span className="font-semibold text-[var(--color-afico-navy)]">${client.amountDue.toLocaleString("es-MX", { minimumFractionDigits: 2 })}</span>
            </p>
          </div>

          {/* Payment Grid */}
          <PaymentGrid payments={payments} totalDays={totalDays} paidDays={paidDays} />
        </div>

        {/* Action Buttons */}
        <div className="p-4 bg-white border-t border-gray-200 space-y-3">
          <button
            type="button"
            onClick={onFullPayment}
            className="w-full bg-[var(--color-afico-green)] hover:bg-[var(--color-afico-green)]/90 text-white font-bold py-4 rounded-xl transition-colors flex items-center justify-center gap-2 min-h-[56px] shadow-sm"
          >
            <CheckCircle2 className="w-5 h-5" />
            Pago Completo
          </button>
          
          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={onPartialPayment}
              className="bg-[var(--color-afico-yellow)] hover:bg-[var(--color-afico-yellow)]/90 text-[var(--color-afico-navy)] font-bold py-3 rounded-xl transition-colors flex items-center justify-center gap-2 min-h-[48px]"
            >
              <MinusCircle className="w-5 h-5" />
              Pago Parcial
            </button>
            
            <button
              type="button"
              onClick={onNoPayment}
              className="bg-transparent border-2 border-[var(--color-afico-red)] text-[var(--color-afico-red)] hover:bg-[var(--color-afico-red)]/10 font-bold py-3 rounded-xl transition-colors flex items-center justify-center gap-2 min-h-[48px]"
            >
              <AlertCircle className="w-5 h-5" />
              No Pagó
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
