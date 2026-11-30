"use client"

import type { LoanResponse } from "@/lib/types/api.types"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"

export default function LoanProgress({ loan }: { loan?: LoanResponse | null }) {
  const totalAmount = loan?.totalAmount ?? loan?.principalAmount ?? 0
  const remaining = loan?.remainingBalance ?? 0
  const paidAmount = loan?.paidAmount ?? Math.max(0, totalAmount - remaining)
  const progressPercent =
    totalAmount > 0 ? Math.min(100, Math.max(0, (paidAmount / totalAmount) * 100)) : 0

  return (
    <Card className="border border-border bg-card shadow-sm">
      <CardHeader>
        <CardTitle className="text-lg text-[#0B2B48]">Progreso del préstamo</CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="h-3 w-full overflow-hidden rounded-full bg-muted">
          <div
            className="h-full bg-emerald-500 transition-all duration-300"
            style={{ width: `${progressPercent}%` }}
          />
        </div>

        <div className="flex items-center justify-between text-sm font-medium text-foreground">
          <span>{progressPercent.toFixed(0)}% pagado</span>
          <span className="text-muted-foreground">
            ${paidAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })} / $
            {totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
          </span>
        </div>
      </CardContent>
    </Card>
  )
}
