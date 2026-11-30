"use client"

import { Card, CardContent } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { CheckCircle2, CreditCard } from "lucide-react"
import type { LoanResponse } from "@/lib/types/api.types"

export default function LoanSummary({ loan }: { loan?: LoanResponse | null }) {
  const balance = loan?.remainingBalance ?? 0
  const isPaid = !!loan && balance <= 0

  return (
    <Card className="border border-border bg-card shadow-sm">
      <CardContent className="p-6 md:p-8">
        <div className="space-y-6">
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className="text-sm font-medium text-muted-foreground">Saldo pendiente</p>
              <p className="mt-1 text-lg font-semibold text-foreground">
                {!loan ? "Sin préstamo activo" : isPaid ? "Préstamo liquidado" : "Resumen de tu crédito"}
              </p>
            </div>
            {loan && (
              <span className="rounded-full bg-[#0B2B48]/10 px-3 py-1 text-xs font-semibold text-[#0B2B48]">
                {loan.frequency === "DAILY" ? "Pago diario" : "Pago semanal"}
              </span>
            )}
          </div>

          <div>
            <p className="text-4xl font-bold tracking-tight text-[#0B2B48] md:text-5xl">
              ${balance.toLocaleString("es-MX", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </p>
            {loan && (
              <p className="mt-2 text-xs text-muted-foreground">
                Total del préstamo: ${loan.totalAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
              </p>
            )}
          </div>

          {isPaid ? (
            <div className="flex items-center gap-2 rounded-lg bg-emerald-50 p-3 text-sm font-medium text-emerald-700">
              <CheckCircle2 className="h-5 w-5" />
              <span>Tu préstamo está completamente liquidado.</span>
            </div>
          ) : (
            <Button
              size="lg"
              disabled={!loan}
              className="w-full bg-[#0B2B48] text-white hover:bg-[#0B2B48]/90"
            >
              <CreditCard className="mr-2 h-5 w-5 text-[#E6A65D]" />
              Pagar ahora
            </Button>
          )}
        </div>
      </CardContent>
    </Card>
  )
}
