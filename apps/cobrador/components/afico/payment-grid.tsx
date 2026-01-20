"use client"

import { cn } from "@/lib/utils"

export interface PaymentDay {
  day: number
  status: "paid" | "missed" | "today" | "future"
  date: Date
}

interface PaymentGridProps {
  payments: PaymentDay[]
  totalDays: number
  paidDays: number
}

export function PaymentGrid({ payments, totalDays, paidDays }: PaymentGridProps) {
  const getStatusColor = (status: PaymentDay["status"]) => {
    switch (status) {
      case "paid":
        return "bg-[var(--color-afico-green)]"
      case "missed":
        return "bg-[var(--color-afico-red)]"
      case "today":
        return "bg-[var(--color-afico-blue)] ring-2 ring-[var(--color-afico-blue)] ring-offset-2"
      case "future":
        return "bg-gray-200"
    }
  }

  return (
    <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
      <div className="flex items-center justify-between mb-4">
        <h4 className="font-semibold text-[var(--color-afico-navy)]">Tabla de Amortización</h4>
        <span className="text-sm text-gray-500">
          Llevas <span className="font-bold text-[var(--color-afico-green)]">{paidDays}</span> de {totalDays} pagos
        </span>
      </div>
      
      <div className="grid grid-cols-7 gap-2">
        {payments.map((payment) => (
          <div
            key={payment.day}
            className={cn(
              "aspect-square rounded-md flex items-center justify-center text-xs font-medium transition-all",
              getStatusColor(payment.status),
              payment.status === "paid" || payment.status === "missed" || payment.status === "today"
                ? "text-white"
                : "text-gray-500"
            )}
          >
            {payment.day}
          </div>
        ))}
      </div>

      <div className="flex items-center justify-center gap-6 mt-4 pt-4 border-t border-gray-100">
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-sm bg-[var(--color-afico-green)]" />
          <span className="text-xs text-gray-600">Pagado</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-sm bg-[var(--color-afico-red)]" />
          <span className="text-xs text-gray-600">Atrasado</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-sm bg-[var(--color-afico-blue)]" />
          <span className="text-xs text-gray-600">Hoy</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-sm bg-gray-200" />
          <span className="text-xs text-gray-600">Pendiente</span>
        </div>
      </div>
    </div>
  )
}
