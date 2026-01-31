"use client"

import type { LoanResponse } from "@/lib/types/api.types"

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"

export default function LoanProgress({ loan }: { loan?: import("@/lib/types/api.types").LoanResponse | null }) {
  const totalAmount = loan?.totalAmount ?? loan?.principalAmount ?? 1
  const paidAmount = (loan?.principalAmount ?? 0) - (loan?.remainingBalance ?? 0)
  const progressPercent = totalAmount > 0 ? (paidAmount / totalAmount) * 100 : 0

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="text-lg">Loan Progress</CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        {/* Progress Bar */}
        <div className="w-full overflow-hidden rounded-full bg-muted">
          <div
            className="h-3 bg-[oklch(0.55_0.15_164)] transition-all duration-300"
            style={{ width: `${progressPercent}%` }}
          />
        </div>

        {/* Progress Text */}
        <p className="text-sm font-medium text-foreground">
          {progressPercent.toFixed(0)}% Paid (${paidAmount.toLocaleString()} / ${totalAmount.toLocaleString()})
        </p>
      </CardContent>
    </Card>
  )
}
