"use client"

import { useState } from "react"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { AlertCircle, CheckCircle, CreditCard, Loader2 } from "lucide-react"
import { mercadoPagoService } from "@/lib/services/mercadopago.service"

interface PaymentFormProps {
  loanId: number
  amount: number
  description: string
  cardholderName?: string
  cardholderEmail?: string
  onSuccess?: (paymentId: string) => void
  onError?: (error: string) => void
  onClose?: () => void
}

interface FormData {
  cardNumber: string
  cardholderName: string
  cardholderEmail: string
  expirationMonth: string
  expirationYear: string
  cvv: string
}

export default function PaymentForm({
  loanId,
  amount,
  description,
  cardholderName = "",
  cardholderEmail = "",
  onSuccess,
  onError,
  onClose
}: PaymentFormProps) {
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState(false)
  const [formData, setFormData] = useState<FormData>({
    cardNumber: "",
    cardholderName,
    cardholderEmail,
    expirationMonth: "",
    expirationYear: "",
    cvv: ""
  })

  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const { name, value } = e.target

    // Format card number with spaces
    if (name === "cardNumber") {
      const cleaned = value.replace(/\s/g, "")
      if (cleaned.length <= 16) {
        const formatted = cleaned.replace(/(\d{4})/g, "$1 ").trim()
        setFormData(prev => ({ ...prev, [name]: formatted }))
      }
      return
    }

    // Limit expiration month
    if (name === "expirationMonth") {
      if (value.length <= 2) {
        const numValue = parseInt(value, 10)
        if (value === "" || (numValue >= 1 && numValue <= 12)) {
          setFormData(prev => ({ ...prev, [name]: value }))
        }
      }
      return
    }

    // Limit expiration year
    if (name === "expirationYear") {
      if (value.length <= 4) {
        setFormData(prev => ({ ...prev, [name]: value }))
      }
      return
    }

    // Limit CVV
    if (name === "cvv") {
      if (value.length <= 4) {
        setFormData(prev => ({ ...prev, [name]: value }))
      }
      return
    }

    setFormData(prev => ({ ...prev, [name]: value }))
  }

  const validateForm = (): boolean => {
    if (!formData.cardNumber.replace(/\s/g, "") || formData.cardNumber.length < 19) {
      setError("Número de tarjeta inválido")
      return false
    }

    if (!formData.cardholderName) {
      setError("Nombre del titular es requerido")
      return false
    }

    if (!formData.cardholderEmail || !formData.cardholderEmail.includes("@")) {
      setError("Email inválido")
      return false
    }

    if (!formData.expirationMonth || !formData.expirationYear) {
      setError("Fecha de vencimiento inválida")
      return false
    }

    if (formData.expirationYear.length !== 4) {
      setError("Año debe tener 4 dígitos")
      return false
    }

    if (!formData.cvv || formData.cvv.length < 3) {
      setError("CVV inválido (3-4 dígitos)")
      return false
    }

    return true
  }

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    setError(null)

    if (!validateForm()) {
      return
    }

    setLoading(true)

    try {
      const response = await mercadoPagoService.createPayment(
        loanId,
        amount,
        description,
        {
          cardNumber: formData.cardNumber.replace(/\s/g, ""),
          cardholderName: formData.cardholderName,
          cardholderEmail: formData.cardholderEmail,
          expirationMonth: formData.expirationMonth.padStart(2, "0"),
          expirationYear: formData.expirationYear,
          cvv: formData.cvv
        },
        1
      )

      if (!response.success) {
        setError(response.message || "Error al procesar el pago")
        onError?.(response.message || "Error al procesar el pago")
      } else {
        setSuccess(true)
        onSuccess?.(response.paymentId || "")
        
        // Auto close after 3 seconds if success
        setTimeout(() => {
          onClose?.()
        }, 3000)
      }
    } catch (err) {
      const errorMessage = err instanceof Error ? err.message : "Error al procesar el pago"
      setError(errorMessage)
      onError?.(errorMessage)
    } finally {
      setLoading(false)
    }
  }

  if (success) {
    return (
      <Card className="border border-border bg-card">
        <CardContent className="pt-8">
          <div className="flex flex-col items-center justify-center space-y-4">
            <CheckCircle className="h-12 w-12 text-green-500" />
            <div className="text-center">
              <h3 className="text-lg font-semibold text-foreground">¡Pago exitoso!</h3>
              <p className="text-sm text-muted-foreground mt-2">
                Tu pago ha sido procesado correctamente
              </p>
            </div>
          </div>
        </CardContent>
      </Card>
    )
  }

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <CreditCard className="h-5 w-5" />
          Pagar con tarjeta
        </CardTitle>
        <CardDescription>
          Monto a pagar: ${amount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4">
          {error && (
            <div className="p-3 bg-destructive/10 border border-destructive/20 rounded-md flex gap-2">
              <AlertCircle className="h-5 w-5 text-destructive flex-shrink-0 mt-0.5" />
              <p className="text-sm text-destructive">{error}</p>
            </div>
          )}

          {/* Cardholder Name */}
          <div className="space-y-2">
            <Label htmlFor="cardholderName">Nombre del titular</Label>
            <Input
              id="cardholderName"
              name="cardholderName"
              placeholder="Juan Pérez"
              value={formData.cardholderName}
              onChange={handleInputChange}
              disabled={loading}
              required
            />
          </div>

          {/* Card Number */}
          <div className="space-y-2">
            <Label htmlFor="cardNumber">Número de tarjeta</Label>
            <Input
              id="cardNumber"
              name="cardNumber"
              placeholder="1234 5678 9012 3456"
              value={formData.cardNumber}
              onChange={handleInputChange}
              disabled={loading}
              maxLength={19}
              required
            />
            <p className="text-xs text-muted-foreground">Se requiere 16 dígitos</p>
          </div>

          {/* Cardholder Email */}
          <div className="space-y-2">
            <Label htmlFor="cardholderEmail">Email</Label>
            <Input
              id="cardholderEmail"
              name="cardholderEmail"
              type="email"
              placeholder="juan@example.com"
              value={formData.cardholderEmail}
              onChange={handleInputChange}
              disabled={loading}
              required
            />
          </div>

          {/* Expiration and CVV */}
          <div className="grid grid-cols-2 gap-4">
            <div className="space-y-2">
              <Label htmlFor="expirationMonth">Mes</Label>
              <Input
                id="expirationMonth"
                name="expirationMonth"
                placeholder="MM"
                value={formData.expirationMonth}
                onChange={handleInputChange}
                disabled={loading}
                maxLength={2}
                required
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="expirationYear">Año</Label>
              <Input
                id="expirationYear"
                name="expirationYear"
                placeholder="YYYY"
                value={formData.expirationYear}
                onChange={handleInputChange}
                disabled={loading}
                maxLength={4}
                required
              />
            </div>
          </div>

          {/* CVV */}
          <div className="space-y-2">
            <Label htmlFor="cvv">CVV</Label>
            <Input
              id="cvv"
              name="cvv"
              placeholder="123"
              value={formData.cvv}
              onChange={handleInputChange}
              disabled={loading}
              maxLength={4}
              required
            />
            <p className="text-xs text-muted-foreground">3-4 dígitos en el reverso</p>
          </div>

          {/* Action Buttons */}
          <div className="flex gap-3 pt-4">
            <Button
              type="submit"
              disabled={loading}
              className="flex-1 bg-[#009ee3] text-white hover:bg-[#007eb8]"
            >
              {loading ? (
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              ) : (
                <CreditCard className="mr-2 h-4 w-4" />
              )}
              {loading ? "Procesando..." : `Pagar $${amount.toLocaleString("es-MX", { minimumFractionDigits: 2 })}`}
            </Button>
            <Button
              type="button"
              variant="outline"
              disabled={loading}
              onClick={onClose}
            >
              Cancelar
            </Button>
          </div>

          <p className="text-xs text-center text-muted-foreground">
            Tu información de tarjeta es procesada de forma segura por Mercado Pago
          </p>
        </form>
      </CardContent>
    </Card>
  )
}
