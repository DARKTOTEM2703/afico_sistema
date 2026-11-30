"use client"

import { useEffect, useState } from "react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { paymentService } from "@/lib/services/payment.service"
import { useClientPortal } from "@/lib/contexts/ClientPortalContext"
import { Loader2 } from "lucide-react"

interface Transaction {
  id: string | number
  paymentDate: string
  paymentMethod: string
  amount: number
  status: string
}

export default function RecentTransactions() {
  const { token } = useClientPortal()
  const [transactions, setTransactions] = useState<Transaction[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchTransactions = async () => {
      if (!token) {
        setLoading(false)
        return
      }

      try {
        const payments = await paymentService.getPaymentsByMagicLink(token)
        if (payments && Array.isArray(payments)) {
          setTransactions(payments.slice(0, 5)) // Last 5 transactions
        }
      } catch (error) {
        console.error("Error fetching transactions:", error)
      } finally {
        setLoading(false)
      }
    }

    fetchTransactions()
  }, [token])

  const formatDate = (dateString: string) => {
    if (!dateString) return "N/A"
    const date = new Date(dateString)
    return date.toLocaleDateString('es-MX', { month: 'short', day: '2-digit' })
  }

  const formatPaymentMethod = (method: string) => {
    switch (method?.toUpperCase()) {
      case "CASH":
        return "Cash Payment"
      case "TRANSFER":
        return "Transfer"
      case "MERCADOPAGO":
        return "Mercado Pago"
      case "STRIPE":
        return "Stripe Payment"
      case "CHECK":
        return "Check"
      default:
        return method || "Payment"
    }
  }

  const getStatusColor = (status: string) => {
    switch (status?.toUpperCase()) {
      case "COMPLETED":
        return "text-[oklch(0.55_0.15_164)]"
      case "PENDING":
        return "text-amber-500"
      case "FAILED":
        return "text-rose-500"
      default:
        return "text-[oklch(0.55_0.15_164)]"
    }
  }

  if (loading) {
    return (
      <Card className="border border-border bg-card">
        <CardHeader>
          <CardTitle className="text-lg">Recent Transactions</CardTitle>
        </CardHeader>
        <CardContent className="flex items-center justify-center py-8">
          <Loader2 className="w-6 h-6 animate-spin text-muted-foreground" />
        </CardContent>
      </Card>
    )
  }

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="text-lg">Recent Transactions</CardTitle>
      </CardHeader>
      <CardContent>
        <div className="space-y-3">
          {transactions.length > 0 ? transactions.map((transaction) => (
            <div
              key={transaction.id}
              className="flex items-center justify-between border-b border-border py-3 last:border-0"
            >
              <div className="flex-1">
                <p className="text-sm font-medium text-foreground">
                  {formatDate(transaction.paymentDate)} - {formatPaymentMethod(transaction.paymentMethod)}
                </p>
                <p className="text-xs text-muted-foreground capitalize">{transaction.status?.toLowerCase()}</p>
              </div>
              <p className={`font-semibold ${getStatusColor(transaction.status)}`}>
                ${transaction.amount?.toLocaleString('es-MX') || '0'}
              </p>
            </div>
          )) : (
            <div className="text-center py-4 text-muted-foreground">
              No hay transacciones recientes
            </div>
          )}
        </div>
      </CardContent>
    </Card>
  )
}
