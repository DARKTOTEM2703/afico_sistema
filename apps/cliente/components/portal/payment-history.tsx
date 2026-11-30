"use client"

import { useEffect, useState } from "react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { useClientPortal } from "@/lib/contexts/ClientPortalContext"
import { paymentService, type ClientPaymentView } from "@/lib/services/payment.service"
import type { LoanResponse } from "@/lib/types/api.types"
import { CheckCircle2, Clock, XCircle } from "lucide-react"

export default function PaymentHistory({ loan: _loan }: { loan?: LoanResponse | null }) {
  const { token } = useClientPortal()
  const [payments, setPayments] = useState<ClientPaymentView[]>([])

  useEffect(() => {
    if (!token) return
    paymentService
      .getPaymentsByMagicLink(token)
      .then((rows) => setPayments(rows || []))
      .catch(() => setPayments([]))
  }, [token])

  const completed = payments.filter((p) => p.status === "COMPLETED" || p.status === "PAID")
  const totalPaid = completed.reduce((sum, p) => sum + (p.amount || 0), 0)

  const statusBadge = (status: string) => {
    if (status === "COMPLETED" || status === "PAID") {
      return (
        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
          <CheckCircle2 className="h-3.5 w-3.5" />
          Pagado
        </span>
      )
    }
    if (status === "PENDING") {
      return (
        <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-medium text-amber-700">
          <Clock className="h-3.5 w-3.5" />
          Pendiente
        </span>
      )
    }
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2.5 py-0.5 text-xs font-medium text-rose-700">
        <XCircle className="h-3.5 w-3.5" />
        {status}
      </span>
    )
  }

  return (
    <Card className="border border-border bg-card shadow-sm">
      <CardHeader>
        <CardTitle className="text-lg text-[#0B2B48]">Resumen de pagos</CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="grid grid-cols-2 gap-3 rounded-lg bg-muted/60 p-4">
          <div>
            <p className="text-xs text-muted-foreground">Pagos aplicados</p>
            <p className="text-xl font-bold text-[#0B2B48]">{completed.length}</p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Total abonado</p>
            <p className="text-xl font-bold text-emerald-600">
              ${totalPaid.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
            </p>
          </div>
        </div>

        {payments.length === 0 ? (
          <p className="py-4 text-center text-sm text-muted-foreground">
            Aún no hay pagos registrados.
          </p>
        ) : (
          <div className="space-y-2">
            {payments.slice(0, 6).map((p) => (
              <div
                key={p.id}
                className="flex items-center justify-between rounded-md border border-border px-3 py-2 text-sm"
              >
                <div>
                  <p className="font-medium text-foreground">
                    ${p.amount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {new Date(p.paymentDate).toLocaleDateString("es-MX")}
                  </p>
                </div>
                {statusBadge(p.status)}
              </div>
            ))}
          </div>
        )}
      </CardContent>
    </Card>
  )
}
