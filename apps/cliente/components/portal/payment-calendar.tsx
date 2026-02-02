"use client"

import { useEffect, useState } from "react"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { AlertCircle, Calendar } from "lucide-react"
import type { LoanResponse } from "@/lib/types/api.types"
import { businessApi } from "@/lib/services/business-api.service"

interface AmortizationItem {
  installmentNumber: number
  dueDate: string
  amount: number
  status: "PENDING" | "PAID" | "OVERDUE"
  paymentDate?: string
  paidAmount?: number
  isSunday?: boolean
  dayOfMonth?: number
  dayOfWeek?: string
}

interface PaymentCalendarProps {
  loan: LoanResponse | null
  loading?: boolean
}

export default function PaymentCalendar({ loan, loading = false }: PaymentCalendarProps) {
  const [schedule, setSchedule] = useState<AmortizationItem[]>([])
  const [error, setError] = useState<string | null>(null)
  const [loadingSchedule, setLoadingSchedule] = useState(false)

  useEffect(() => {
    if (loan?.id) {
      loadAmortizationSchedule(String(loan.id))
    }
  }, [loan?.id])

  const loadAmortizationSchedule = async (loanId: string) => {
    setLoadingSchedule(true)
    setError(null)

    try {
      // Llamar al endpoint que devuelve el amortization schedule
      const response = await businessApi.loans.getAmortizationSchedule(loanId)

      if (response && Array.isArray(response)) {
        // Enriquecer con información de UI (día del mes, día de semana, si es domingo)
        const enriched = response.map((item: any) => ({
          ...item,
          dueDate: item.dueDate || item.due_date,
          dayOfMonth: new Date(item.dueDate || item.due_date).getDate(),
          dayOfWeek: new Date(item.dueDate || item.due_date).toLocaleDateString("es-MX", { weekday: "short" }),
          isSunday: new Date(item.dueDate || item.due_date).getDay() === 0,
        }))
        setSchedule(enriched)
      }
    } catch (err) {
      console.error("Error loading amortization schedule:", err)
      setError("No se pudo cargar el calendario de pagos")
    } finally {
      setLoadingSchedule(false)
    }
  }

  if (loading || loadingSchedule) {
    return (
      <Card className="border border-border bg-card">
        <CardContent className="p-8 flex justify-center items-center">
          <div className="text-muted-foreground">Cargando calendario de pagos...</div>
        </CardContent>
      </Card>
    )
  }

  if (!loan) {
    return (
      <Card className="border border-border bg-card">
        <CardContent className="p-8 text-center text-muted-foreground">
          No hay préstamo seleccionado
        </CardContent>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="border border-border bg-card">
        <CardContent className="p-8">
          <div className="flex items-center gap-3 text-destructive">
            <AlertCircle className="h-5 w-5" />
            <span>{error}</span>
          </div>
        </CardContent>
      </Card>
    )
  }

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Calendar className="h-5 w-5" />
          Calendario de Pagos
        </CardTitle>
        <CardDescription>
          {loan?.numberOfInstallments} cuotas de ${(loan?.totalAmount ?? 0) / (loan?.numberOfInstallments ?? 1)}
        </CardDescription>
      </CardHeader>
      <CardContent>
        <div className="space-y-4">
          {/* Leyenda de colores */}
          <div className="flex flex-wrap gap-4 mb-6 p-3 bg-muted/50 rounded-lg">
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 bg-green-500 rounded"></div>
              <span className="text-xs text-muted-foreground">Pagado</span>
            </div>
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 bg-red-500 rounded"></div>
              <span className="text-xs text-muted-foreground">Atrasado</span>
            </div>
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 bg-yellow-500 rounded"></div>
              <span className="text-xs text-muted-foreground">Por pagar</span>
            </div>
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 bg-gray-300 rounded"></div>
              <span className="text-xs text-muted-foreground">Domingo (sin cobro)</span>
            </div>
          </div>

          {/* Calendario en grid */}
          <div className="grid grid-cols-7 gap-2">
            {schedule.map((item) => {
              let bgColor = "bg-yellow-100 border-yellow-300" // Por defecto: por pagar
              let textColor = "text-gray-800"

              if (item.isSunday) {
                bgColor = "bg-gray-200 border-gray-300 opacity-50"
                textColor = "text-gray-400"
              } else if (item.status === "PAID") {
                bgColor = "bg-green-100 border-green-400"
                textColor = "text-green-800 font-bold"
              } else if (item.status === "OVERDUE") {
                bgColor = "bg-red-100 border-red-400"
                textColor = "text-red-800 font-bold"
              }

              return (
                <div
                  key={item.installmentNumber}
                  className={`
                    p-2 border rounded text-center text-sm cursor-pointer
                    transition-all hover:shadow-md ${bgColor}
                  `}
                  title={`Cuota #${item.installmentNumber} - ${item.dueDate}`}
                >
                  <div className={textColor}>{item.dayOfMonth}</div>
                  <div className={`text-xs ${textColor}`}>{item.dayOfWeek}</div>
                  {item.status === "PAID" && <div className="text-xs text-green-600 font-bold">✓</div>}
                </div>
              )
            })}
          </div>

          {/* Tabla detallada (opcional) */}
          <div className="mt-6 pt-6 border-t">
            <h4 className="font-semibold mb-3 text-sm">Detalle de Cuotas</h4>
            <div className="max-h-64 overflow-y-auto">
              <table className="w-full text-xs">
                <thead className="sticky top-0 bg-muted">
                  <tr>
                    <th className="text-left p-2">#</th>
                    <th className="text-left p-2">Fecha</th>
                    <th className="text-right p-2">Monto</th>
                    <th className="text-left p-2">Estado</th>
                  </tr>
                </thead>
                <tbody>
                  {schedule.map((item) => (
                    <tr key={item.installmentNumber} className="border-t hover:bg-muted/50">
                      <td className="p-2">{item.installmentNumber}</td>
                      <td className="p-2">{item.dueDate}</td>
                      <td className="text-right p-2">${item.amount.toFixed(2)}</td>
                      <td className="p-2">
                        <span
                          className={`px-2 py-1 rounded text-xs font-medium ${
                            item.status === "PAID"
                              ? "bg-green-100 text-green-800"
                              : item.status === "OVERDUE"
                                ? "bg-red-100 text-red-800"
                                : "bg-yellow-100 text-yellow-800"
                          }`}
                        >
                          {item.status === "PAID"
                            ? "✓ Pagado"
                            : item.status === "OVERDUE"
                              ? "⚠ Atrasado"
                              : "○ Por pagar"}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Resumen */}
          <div className="mt-4 p-3 bg-muted/50 rounded">
            <div className="grid grid-cols-3 gap-2 text-sm">
              <div>
                <span className="text-muted-foreground">Pagadas:</span>
                <p className="font-bold text-green-600">
                  {schedule.filter((s) => s.status === "PAID").length}
                </p>
              </div>
              <div>
                <span className="text-muted-foreground">Atrasadas:</span>
                <p className="font-bold text-red-600">
                  {schedule.filter((s) => s.status === "OVERDUE").length}
                </p>
              </div>
              <div>
                <span className="text-muted-foreground">Por pagar:</span>
                <p className="font-bold text-yellow-600">
                  {schedule.filter((s) => s.status === "PENDING").length}
                </p>
              </div>
            </div>
          </div>
        </div>
      </CardContent>
    </Card>
  )
}
