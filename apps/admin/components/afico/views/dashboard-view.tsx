"use client"

import { useEffect, useState } from "react"
import { TrendingUp, TrendingDown, DollarSign, AlertTriangle, CheckCircle, MapPin, Clock, ArrowRight, Loader2, Users } from "lucide-react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { businessApi } from "@/lib/services/business-api.service"

interface DashboardData {
  capitalColocado: number
  prestamosActivos: number
  saldoPendiente: number
  morosos: number
  tasaRecuperacion: number
  cobradoresActivos?: number
  pagosHoy?: number
  montoRecuperadoHoy?: number
}

interface LoanApplication {
  id: string
  fullName: string
  requestedAmount: number
  createdAt: string
  status: string
  phone?: string
}

interface CollectorStats {
  total: number
  active: number
}

const getEstadoBadge = (estado: string) => {
  switch (estado?.toLowerCase()) {
    case "pending":
    case "pendiente":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308]">Pendiente</span>
    case "in_review":
    case "revision":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#3B82F6]/10 text-[#3B82F6]">En Revisión</span>
    case "documents_required":
    case "documentos":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#EF4444]/10 text-[#EF4444]">Faltan Docs</span>
    case "approved":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#22C55E]/10 text-[#22C55E]">Aprobado</span>
    default:
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-muted text-muted-foreground">{estado}</span>
  }
}

export function DashboardView() {
  const [dashboardData, setDashboardData] = useState<DashboardData | null>(null)
  const [solicitudes, setSolicitudes] = useState<LoanApplication[]>([])
  const [collectorStats, setCollectorStats] = useState<CollectorStats>({ total: 0, active: 0 })
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchData = async () => {
      try {
        // Obtener datos del dashboard
        const dashboard = await businessApi.loans.getDashboard()
        setDashboardData(dashboard)

        // Obtener solicitudes recientes
        try {
          const applications = await businessApi.loanApplications.getAll()
          setSolicitudes(applications?.slice(0, 5) || [])
        } catch {
          console.log("No loan applications available")
        }

        // Obtener estadísticas de cobradores
        try {
          const users = await businessApi.users.getByRole("COBRADOR")
          setCollectorStats({
            total: users?.length || 0,
            active: users?.filter((u: any) => u.status === "ACTIVE")?.length || 0
          })
        } catch {
          console.log("No collector stats available")
        }
      } catch (error) {
        console.error("Error fetching dashboard data:", error)
      } finally {
        setLoading(false)
      }
    }

    fetchData()
  }, [])

  if (loading) {
    return (
      <div className="p-6 flex items-center justify-center h-64">
        <Loader2 className="w-8 h-8 animate-spin text-primary" />
        <span className="ml-2">Cargando datos...</span>
      </div>
    )
  }

  return (
    <div className="p-6 space-y-6">
      {/* Resumen Financiero - KPI Cards */}
      <section>
        <h3 className="text-sm font-semibold text-muted-foreground uppercase tracking-wider mb-4">Resumen Financiero</h3>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {/* Capital Colocado */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow">
            <CardContent className="p-5">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Capital Colocado</p>
                  <p className="text-2xl font-bold text-[#0B2B48] mt-1">
                    ${dashboardData?.capitalColocado?.toLocaleString('es-MX') || '0'}
                  </p>
                  <div className="flex items-center gap-1 mt-2">
                    <TrendingUp className="w-4 h-4 text-[#22C55E]" />
                    <span className="text-xs text-[#22C55E] font-medium">{dashboardData?.prestamosActivos || 0}</span>
                    <span className="text-xs text-muted-foreground">préstamos activos</span>
                  </div>
                </div>
                <div className="w-12 h-12 bg-[#3B82F6]/10 rounded-xl flex items-center justify-center">
                  <DollarSign className="w-6 h-6 text-[#3B82F6]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Recuperado Hoy */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow">
            <CardContent className="p-5">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Recuperado Hoy</p>
                  <p className="text-2xl font-bold text-[#22C55E] mt-1">
                    ${dashboardData?.montoRecuperadoHoy?.toLocaleString('es-MX') || '0'}
                  </p>
                  <div className="flex items-center gap-1 mt-2">
                    <CheckCircle className="w-4 h-4 text-[#22C55E]" />
                    <span className="text-xs text-[#22C55E] font-medium">{dashboardData?.pagosHoy || 0} pagos</span>
                    <span className="text-xs text-muted-foreground">completados</span>
                  </div>
                </div>
                <div className="w-12 h-12 bg-[#22C55E]/10 rounded-xl flex items-center justify-center">
                  <TrendingUp className="w-6 h-6 text-[#22C55E]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Cartera Vencida */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow">
            <CardContent className="p-5">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Cartera Vencida</p>
                  <p className="text-2xl font-bold text-[#EF4444] mt-1">${dashboardData?.saldoPendiente?.toLocaleString('es-MX') || '0'}</p>
                  <div className="flex items-center gap-1 mt-2">
                    <AlertTriangle className="w-4 h-4 text-[#EF4444]" />
                    <span className="text-xs text-[#EF4444] font-medium">{dashboardData?.morosos || 0} clientes</span>
                    <span className="text-xs text-muted-foreground">con mora</span>
                  </div>
                </div>
                <div className="w-12 h-12 bg-[#EF4444]/10 rounded-xl flex items-center justify-center">
                  <TrendingDown className="w-6 h-6 text-[#EF4444]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Cobradores Activos */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow">
            <CardContent className="p-5">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Cobradores Activos</p>
                  <p className="text-2xl font-bold text-[#0B2B48] mt-1">{collectorStats.active}</p>
                  <div className="flex items-center gap-1 mt-2">
                    <Users className="w-4 h-4 text-[#3B82F6]" />
                    <span className="text-xs text-[#3B82F6] font-medium">{collectorStats.total} total</span>
                    <span className="text-xs text-muted-foreground">registrados</span>
                  </div>
                </div>
                <div className="w-12 h-12 bg-[#E6A65D]/10 rounded-xl flex items-center justify-center">
                  <MapPin className="w-6 h-6 text-[#E6A65D]" />
                </div>
              </div>
            </CardContent>
          </Card>
        </div>
      </section>

      {/* Mapa de Rutas */}
      <section>
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader className="pb-3">
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="text-[#0B2B48]">Mapa de Rutas</CardTitle>
                <p className="text-sm text-muted-foreground mt-1">Ubicación de cobradores en tiempo real</p>
              </div>
              <Button variant="outline" size="sm" className="border-[#E6A65D] text-[#E6A65D] hover:bg-[#E6A65D]/10 bg-transparent">
                Ver pantalla completa
                <ArrowRight className="w-4 h-4 ml-2" />
              </Button>
            </div>
          </CardHeader>
          <CardContent>
            <div className="relative w-full h-72 bg-gradient-to-br from-[#0B2B48]/5 to-[#3B82F6]/5 rounded-xl overflow-hidden border border-border">
              {/* Map Placeholder */}
              <div className="absolute inset-0 flex items-center justify-center">
                <div className="text-center">
                  <div className="w-16 h-16 bg-[#0B2B48]/10 rounded-full flex items-center justify-center mx-auto mb-3">
                    <MapPin className="w-8 h-8 text-[#0B2B48]" />
                  </div>
                  <p className="text-sm font-medium text-[#0B2B48]">Mapa de Google Maps</p>
                  <p className="text-xs text-muted-foreground mt-1">Integración con API de Google Maps</p>
                </div>
              </div>

              {/* Sample Markers */}
              <div className="absolute top-1/4 left-1/4 w-8 h-8 bg-[#22C55E] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg animate-pulse">
                JR
              </div>
              <div className="absolute top-1/3 right-1/3 w-8 h-8 bg-[#3B82F6] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg animate-pulse">
                MP
              </div>
              <div className="absolute bottom-1/4 left-1/2 w-8 h-8 bg-[#E6A65D] rounded-full flex items-center justify-center text-[#0B2B48] text-xs font-bold shadow-lg animate-pulse">
                LS
              </div>
              <div className="absolute top-1/2 right-1/4 w-8 h-8 bg-[#EF4444] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg">
                AG
              </div>

              {/* Legend */}
              <div className="absolute bottom-4 left-4 bg-white/95 backdrop-blur-sm rounded-lg p-3 shadow-md">
                <p className="text-xs font-semibold text-[#0B2B48] mb-2">Estado de Cobradores</p>
                <div className="space-y-1.5">
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 bg-[#22C55E] rounded-full" />
                    <span className="text-xs text-muted-foreground">Al día</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 bg-[#3B82F6] rounded-full" />
                    <span className="text-xs text-muted-foreground">En progreso</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 bg-[#EF4444] rounded-full" />
                    <span className="text-xs text-muted-foreground">Atrasado</span>
                  </div>
                </div>
              </div>
            </div>
          </CardContent>
        </Card>
      </section>

      {/* Solicitudes Recientes */}
      <section>
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader className="pb-3">
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="text-[#0B2B48]">Solicitudes Recientes</CardTitle>
                <p className="text-sm text-muted-foreground mt-1">Nuevas solicitudes de crédito pendientes de aprobación</p>
              </div>
              <div className="flex items-center gap-2">
                <span className="px-3 py-1 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308]">
                  5 pendientes
                </span>
              </div>
            </div>
          </CardHeader>
          <CardContent>
            <div className="overflow-x-auto">
              <table className="w-full">
                <thead>
                  <tr className="border-b border-border">
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                      Cliente
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                      Monto
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                      Fecha
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                      Estado
                    </th>
                    <th className="text-right py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                      Acción
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {solicitudes.length > 0 ? solicitudes.map((solicitud) => (
                    <tr key={solicitud.id} className="border-b border-border last:border-0 hover:bg-muted/30 transition-colors">
                      <td className="py-4 px-4">
                        <div>
                          <p className="text-sm font-medium text-foreground">{solicitud.fullName}</p>
                          <p className="text-xs text-muted-foreground">{solicitud.phone || 'Sin teléfono'}</p>
                        </div>
                      </td>
                      <td className="py-4 px-4">
                        <p className="text-sm font-semibold text-[#0B2B48]">
                          ${solicitud.requestedAmount?.toLocaleString("es-MX") || '0'}
                        </p>
                      </td>
                      <td className="py-4 px-4">
                        <div className="flex items-center gap-1.5">
                          <Clock className="w-3.5 h-3.5 text-muted-foreground" />
                          <span className="text-sm text-muted-foreground">
                            {solicitud.createdAt ? new Date(solicitud.createdAt).toLocaleDateString('es-MX') : 'N/A'}
                          </span>
                        </div>
                      </td>
                      <td className="py-4 px-4">{getEstadoBadge(solicitud.status)}</td>
                      <td className="py-4 px-4 text-right">
                        <Button
                          size="sm"
                          className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold shadow-sm"
                        >
                          Aprobar Crédito
                        </Button>
                      </td>
                    </tr>
                  )) : (
                    <tr>
                      <td colSpan={5} className="py-8 text-center text-muted-foreground">
                        No hay solicitudes pendientes
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Table Footer */}
            <div className="flex items-center justify-between mt-4 pt-4 border-t border-border">
              <p className="text-sm text-muted-foreground">
                Mostrando <span className="font-medium">5</span> de <span className="font-medium">12</span> solicitudes
              </p>
              <Button variant="outline" size="sm" className="text-[#0B2B48] bg-transparent">
                Ver todas las solicitudes
                <ArrowRight className="w-4 h-4 ml-2" />
              </Button>
            </div>
          </CardContent>
        </Card>
      </section>
    </div>
  )
}
