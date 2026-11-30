"use client"

import { useEffect, useState } from "react"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { CreditCard, Loader2 } from "lucide-react"
import { businessApi } from "@/lib/services/business-api.service"

interface Loan {
  id: string
  clientId: string
  clientName?: string
  principalAmount: number
  totalAmount: number
  remainingBalance: number
  frequency: string
  numberOfInstallments: number
  paidInstallments: number
  startDate: string
  endDate: string
  status: string
  totalPaid?: number
}

export function LoansView() {
  const [loans, setLoans] = useState<Loan[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchLoans = async () => {
      try {
        const data = await businessApi.loans.getAll()
        setLoans(data)
      } catch (error) {
        console.error("Error fetching loans:", error)
      } finally {
        setLoading(false)
      }
    }

    fetchLoans()
  }, [])

  const getInstallmentAmount = (loan: Loan) => {
    return loan.totalAmount / loan.numberOfInstallments
  }

  if (loading) {
    return (
      <div className="p-8 flex items-center justify-center">
        <Loader2 className="w-8 h-8 animate-spin text-primary" />
        <span className="ml-2">Cargando préstamos...</span>
      </div>
    )
  }

  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <CreditCard className="w-8 h-8 text-primary" />
          Loans Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Loans: {loans.length}</p>
      </div>

      {/* Loans Table */}
      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="bg-muted border-b border-border">
              <tr>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Client</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Loan Amount</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Payment</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Term</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Total Paid</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Pending</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loans.map((loan) => (
                <tr key={loan.id} className="hover:bg-muted/30 transition-colors">
                  <td className="px-6 py-4">
                    <div>
                      <p className="font-medium text-foreground">{loan.clientName || "Cliente"}</p>
                      <p className="text-xs text-foreground/60">{loan.id.slice(0, 8)}...</p>
                    </div>
                  </td>
                  <td className="px-6 py-4 text-foreground font-semibold">
                    ${loan.principalAmount?.toLocaleString('es-MX') || '0'}
                  </td>
                  <td className="px-6 py-4 text-foreground">
                    ${getInstallmentAmount(loan).toFixed(2)} / {loan.frequency?.toLowerCase()}
                  </td>
                  <td className="px-6 py-4 text-foreground">{loan.numberOfInstallments} cuotas</td>
                  <td className="px-6 py-4 text-primary font-semibold">
                    ${(loan.totalPaid || (loan.totalAmount - loan.remainingBalance))?.toLocaleString('es-MX') || '0'}
                  </td>
                  <td className="px-6 py-4 text-destructive font-semibold">
                    ${loan.remainingBalance?.toLocaleString('es-MX') || '0'}
                  </td>
                  <td className="px-6 py-4">
                    <Badge
                      variant={
                        loan.status === "ACTIVE" ? "default" : 
                        loan.status === "PAID_OFF" ? "secondary" : 
                        loan.status === "DEFAULTED" ? "destructive" : "outline"
                      }
                    >
                      {loan.status}
                    </Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  )
}
