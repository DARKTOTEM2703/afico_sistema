"use client"

import { useEffect, useState } from "react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import type { LoanResponse } from "@/lib/types/api.types"
import { loanService } from "@/lib/services/loan.service"

interface AmortizationItem {
  installmentNumber: number
  dueDate: string
  status: string
  amountPaid: number
  installmentAmount: number
}

export default function PaymentHistory({ loan }: { loan?: LoanResponse | null }) {
  const [payments, setPayments] = useState<AmortizationItem[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchAmortization = async () => {
      if (!loan?.id) {
        setLoading(false)
        return
      }

      try {
        const amortization = await loanService.getAmortizationSchedule(Number(loan.id))
        if (amortization && Array.isArray(amortization)) {
          setPayments(amortization.slice(0, 12)) // First 12 payments
        } else if (amortization?.installments) {
          setPayments(amortization.installments.slice(0, 12) as any)
        }
      } catch (error) {
        console.error("Error fetching amortization:", error)
        // Fallback to calculated payments based on loan data
        if (loan) {
          const fallbackPayments = Array.from({ length: Math.min(12, loan.numberOfInstallments || 12) }).map((_, i) => ({
            installmentNumber: i + 1,
            dueDate: "",
            status: i < (loan.paidInstallments || 0) ? "PAID" : "PENDING",
            amountPaid: 0,
            installmentAmount: 0
          }))
          setPayments(fallbackPayments)
        }
      } finally {
        setLoading(false)
      }
    }

    fetchAmortization()
  }, [loan?.id])

  const getStatusColor = (status: string) => {
    switch (status?.toUpperCase()) {
      case "PAID":
        return "bg-emerald-500"
      case "PARTIALLY_PAID":
        return "bg-amber-500"
      case "OVERDUE":
        return "bg-rose-500"
      case "PENDING":
      default:
        return "bg-neutral-200"
    }
  }

  const getStatusFromData = (item: AmortizationItem) => {
    if (item.status) return item.status
    if (item.amountPaid >= item.installmentAmount) return "PAID"
    if (item.amountPaid > 0) return "PARTIALLY_PAID"
    const dueDate = new Date(item.dueDate)
    if (dueDate < new Date()) return "OVERDUE"
    return "PENDING"
  }

  if (loading) {
    return (
      <Card className="border border-border bg-card">
        <CardHeader>
          <CardTitle className="text-lg">Your Payment Calendar</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-6 gap-3 md:gap-4">
            {Array.from({ length: 12 }).map((_, i) => (
              <div key={i} className="aspect-square rounded-md bg-neutral-100 animate-pulse" />
            ))}
          </div>
        </CardContent>
      </Card>
    )
  }

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="text-lg">Your Payment Calendar</CardTitle>
      </CardHeader>
      <CardContent className="space-y-6">
        {/* Payment Grid */}
        <div className="grid grid-cols-6 gap-3 md:gap-4">
          {payments.map((payment, index) => {
            const status = getStatusFromData(payment)
            return (
              <div
                key={payment.installmentNumber || index}
                className={`aspect-square rounded-md ${getStatusColor(status)} transition-all hover:shadow-md cursor-pointer`}
                title={`Cuota ${payment.installmentNumber} - ${status}${payment.dueDate ? ` - Vence: ${new Date(payment.dueDate).toLocaleDateString('es-MX')}` : ''}`}
              />
            )
          })}
        </div>

        {/* Legend */}
        <div className="space-y-2 border-t border-border pt-4">
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-emerald-500" />
            <span className="text-sm text-muted-foreground">Paid</span>
          </div>
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-amber-500" />
            <span className="text-sm text-muted-foreground">Partially Paid</span>
          </div>
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-rose-500" />
            <span className="text-sm text-muted-foreground">Overdue</span>
          </div>
          <div className="flex items-center gap-3">
            <div className="h-4 w-4 rounded-sm bg-neutral-200" />
            <span className="text-sm text-muted-foreground">Pending</span>
          </div>
        </div>
      </CardContent>
    </Card>
  )
}
