"use client"

import { useState } from "react"
import { Card, CardContent } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { CreditCard, Loader2, X } from "lucide-react"
import type { LoanResponse } from "@/lib/types/api.types"
import { useAuth } from "@/lib/hooks/useAuth"
import PaymentForm from "./payment-form"

export default function LoanSummary({ loan }: { loan?: LoanResponse | null }) {
  const [showPaymentForm, setShowPaymentForm] = useState(false)
  const [paymentSuccess, setPaymentSuccess] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const { user } = useAuth()
  
  const balance = loan?.remainingBalance ?? loan?.principalAmount ?? 0
  const nextPaymentAmount = loan?.totalAmount && loan?.numberOfInstallments 
    ? loan.totalAmount / loan.numberOfInstallments 
    : balance

  const handlePaymentSuccess = (paymentId: string) => {
    setPaymentSuccess(true)
    setShowPaymentForm(false)
    // Clear success message after 5 seconds
    setTimeout(() => {
      setPaymentSuccess(false)
    }, 5000)
  }

  const handlePaymentError = (errorMsg: string) => {
    setError(errorMsg)
  }

  return (
    <>
      <Card className="border border-border bg-card">
        <CardContent className="p-8">
          <div className="space-y-6">
            <div>
              <p className="text-sm font-medium text-muted-foreground">Saldo Pendiente</p>
              <p className="mt-1 text-lg font-semibold text-foreground">Próximo pago</p>
            </div>

            <div>
              <p className="text-5xl font-bold text-[oklch(0.55_0.15_164)]">${balance.toLocaleString("es-MX", { minimumFractionDigits: 2 })}</p>
              <p className="text-sm text-muted-foreground mt-2">
                Cuota: ${nextPaymentAmount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
              </p>
            </div>

            {paymentSuccess && (
              <div className="p-3 bg-green-100/50 border border-green-200 text-green-800 text-sm rounded-md">
                ✅ Pago registrado correctamente. Tu saldo será actualizado en breve.
              </div>
            )}

            {error && (
              <div className="p-3 bg-destructive/10 text-destructive text-sm rounded-md">
                {error}
              </div>
            )}

            {!showPaymentForm ? (
              <Button 
                size="lg" 
                className="w-full bg-[#009ee3] text-white hover:bg-[#007eb8]"
                onClick={() => {
                  setShowPaymentForm(true)
                  setError(null)
                }}
                disabled={!loan?.id}
              >
                <CreditCard className="mr-2 h-5 w-5" />
                Pagar ahora
              </Button>
            ) : null}

            <p className="text-xs text-center text-muted-foreground">
              Paga de forma segura sin salir de AFICO
            </p>
          </div>
        </CardContent>
      </Card>

      {/* Payment Form Modal */}
      {showPaymentForm && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <Card className="w-full max-w-md border border-border bg-card relative">
            <button
              onClick={() => setShowPaymentForm(false)}
              className="absolute right-4 top-4 p-2 hover:bg-muted rounded-lg transition"
            >
              <X className="h-4 w-4" />
            </button>
            <CardContent className="pt-6">
              <PaymentForm
                loanId={Number(loan?.id)}
                amount={nextPaymentAmount}
                description={`Pago de cuota préstamo AFICO`}
                cardholderName={user?.fullName}
                cardholderEmail={user?.email}
                onSuccess={handlePaymentSuccess}
                onError={handlePaymentError}
                onClose={() => setShowPaymentForm(false)}
              />
            </CardContent>
          </Card>
        </div>
      )}
    </>
  )
}
