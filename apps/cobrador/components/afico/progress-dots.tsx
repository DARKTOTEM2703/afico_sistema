"use client"

import { cn } from "@/lib/utils"

interface ProgressDotsProps {
  total: number
  paid: number
}

export function ProgressDots({ total, paid }: ProgressDotsProps) {
  const dots = Array.from({ length: total }, (_, i) => i < paid)

  return (
    <div className="bg-white rounded-xl p-5 shadow-sm border border-gray-100">
      <div className="flex items-center justify-between mb-4">
        <h4 className="font-semibold text-[var(--color-afico-navy)]">Tu progreso</h4>
        <span className="text-sm text-gray-600">
          Llevas <span className="font-bold text-[var(--color-afico-green)]">{paid}</span> de {total} pagos
        </span>
      </div>
      
      <div className="flex flex-wrap gap-2 justify-center">
        {dots.map((isPaid, index) => (
          <div
            key={index}
            className={cn(
              "w-4 h-4 rounded-full transition-colors",
              isPaid ? "bg-[var(--color-afico-green)]" : "bg-gray-200"
            )}
            title={isPaid ? `Pago ${index + 1} completado` : `Pago ${index + 1} pendiente`}
          />
        ))}
      </div>

      <div className="flex items-center justify-center gap-6 mt-4 pt-4 border-t border-gray-100">
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-full bg-[var(--color-afico-green)]" />
          <span className="text-xs text-gray-600">Pagado</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 rounded-full bg-gray-200" />
          <span className="text-xs text-gray-600">Pendiente</span>
        </div>
      </div>
    </div>
  )
}
