"use client"

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import type { LoanResponse } from "@/lib/types/api.types"

export default function PaymentHistory({ loan }: { loan?: LoanResponse | null }) {
  // Payment grid data - 12 months
  const months = 12
  const payments = Array.from({ length: months }).map((_, i) => {
    const status = i < 8 ? "paid" : i === 8 ? "missed" : "future"
    return { id: i + 1, status, month: i + 1 }
  })

  const getStatusColor = (status: string) => {
    switch (status) {
      case "paid":
        return "bg-emerald-500"
      case "missed":
        return "bg-rose-500"
      case "future":
        return "bg-neutral-200"
      default:
        return "bg-neutral-200"
    }
  }

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="text-lg">Your Payment Calendar</CardTitle>
      </CardHeader>
      <CardContent className="space-y-6">
        {/* Payment Grid */}
        <div className="grid grid-cols-6 gap-3 md:gap-4">
          {payments.map((payment) => (
            <div
              key={payment.id}
              className={`aspect-square rounded-md ${getStatusColor(payment.status)} transition-all hover:shadow-md`}
              title={`Month ${payment.month} - ${payment.status}`}
            />
          ))}
        </div>

        {/* Legend */}
        <div className="space-y-2 border-t border-border pt-4">
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-emerald-500" />
            <span className="text-sm text-muted-foreground">Paid</span>
          </div>
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-rose-500" />
            <span className="text-sm text-muted-foreground">Missed</span>
          </div>
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-neutral-200" />
            <span className="text-sm text-muted-foreground">Future</span>
          </div>
        </div>
      </CardContent>
    </Card>
  )
}
