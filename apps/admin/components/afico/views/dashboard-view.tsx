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
    <div className="w-full min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 p-4 sm:p-6 space-y-6">
      {/* Resumen Financiero - KPI Cards */}
      <section className="space-y-3">
        <h3 className="text-xs sm:text-sm font-semibold text-muted-foreground uppercase tracking-wider">Resumen Financiero</h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
          {/* Capital Colocado */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow h-full">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start justify-between gap-3">
                <div className="flex-1 min-w-0">
                  <p className="text-xs sm:text-sm text-muted-foreground font-medium">Capital Colocado</p>
                  <p className="text-xl sm:text-2xl font-bold text-[#0B2B48] mt-2 truncate">
                    ${dashboardData?.capitalColocado?.toLocaleString('es-MX') || '0'}
                  </p>
                  <div className="flex items-center gap-1 mt-3 flex-wrap">
                    <TrendingUp className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#22C55E] flex-shrink-0" />
                    <span className="text-xs text-[#22C55E] font-medium">{dashboardData?.prestamosActivos || 0}</span>
                    <span className="text-xs text-muted-foreground hidden sm:inline">préstamos activos</span>
                  </div>
                </div>
                <div className="w-10 h-10 sm:w-12 sm:h-12 bg-[#3B82F6]/10 rounded-lg sm:rounded-xl flex items-center justify-center flex-shrink-0">
                  <DollarSign className="w-5 h-5 sm:w-6 sm:h-6 text-[#3B82F6]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Recuperado Hoy */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow h-full">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start justify-between gap-3">
                <div className="flex-1 min-w-0">
                  <p className="text-xs sm:text-sm text-muted-foreground font-medium">Recuperado Hoy</p>
                  <p className="text-xl sm:text-2xl font-bold text-[#22C55E] mt-2 truncate">
                    ${dashboardData?.montoRecuperadoHoy?.toLocaleString('es-MX') || '0'}
                  </p>
                  <div className="flex items-center gap-1 mt-3 flex-wrap">
                    <CheckCircle className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#22C55E] flex-shrink-0" />
                    <span className="text-xs text-[#22C55E] font-medium">{dashboardData?.pagosHoy || 0} pagos</span>
                    <span className="text-xs text-muted-foreground hidden sm:inline">completados</span>
                  </div>
                </div>
                <div className="w-10 h-10 sm:w-12 sm:h-12 bg-[#22C55E]/10 rounded-lg sm:rounded-xl flex items-center justify-center flex-shrink-0">
                  <TrendingUp className="w-5 h-5 sm:w-6 sm:h-6 text-[#22C55E]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Cartera Vencida */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow h-full">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start justify-between gap-3">
                <div className="flex-1 min-w-0">
                  <p className="text-xs sm:text-sm text-muted-foreground font-medium">Cartera Vencida</p>
                  <p className="text-xl sm:text-2xl font-bold text-[#EF4444] mt-2 truncate">${dashboardData?.saldoPendiente?.toLocaleString('es-MX') || '0'}</p>
                  <div className="flex items-center gap-1 mt-3 flex-wrap">
                    <AlertTriangle className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#EF4444] flex-shrink-0" />
                    <span className="text-xs text-[#EF4444] font-medium">{dashboardData?.morosos || 0} clientes</span>
                    <span className="text-xs text-muted-foreground hidden sm:inline">con mora</span>
                  </div>
                </div>
                <div className="w-10 h-10 sm:w-12 sm:h-12 bg-[#EF4444]/10 rounded-lg sm:rounded-xl flex items-center justify-center flex-shrink-0">
                  <TrendingDown className="w-5 h-5 sm:w-6 sm:h-6 text-[#EF4444]" />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Cobradores Activos */}
          <Card className="bg-white border-0 shadow-sm hover:shadow-md transition-shadow h-full">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start justify-between gap-3">
                <div className="flex-1 min-w-0">
                  <p className="text-xs sm:text-sm text-muted-foreground font-medium">Cobradores Activos</p>
                  <p className="text-xl sm:text-2xl font-bold text-[#0B2B48] mt-2">{collectorStats.active}</p>
                  <div className="flex items-center gap-1 mt-3 flex-wrap">
                    <Users className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#3B82F6] flex-shrink-0" />
                    <span className="text-xs text-[#3B82F6] font-medium">{collectorStats.total} total</span>
                    <span className="text-xs text-muted-foreground hidden sm:inline">registrados</span>
                  </div>
                </div>
                <div className="w-10 h-10 sm:w-12 sm:h-12 bg-[#E6A65D]/10 rounded-lg sm:rounded-xl flex items-center justify-center flex-shrink-0">
                  <MapPin className="w-5 h-5 sm:w-6 sm:h-6 text-[#E6A65D]" />
                </div>
              </div>
            </CardContent>
          </Card>
        </div>
      </section>

      {/* Mapa de Rutas - Quick Access */}
      <section>
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader className="pb-3 px-4 sm:px-6 pt-4 sm:pt-6">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
              <div>
                <CardTitle className="text-lg sm:text-xl text-[#0B2B48]">Acceso Rápido</CardTitle>
                <p className="text-xs sm:text-sm text-muted-foreground mt-1">Herramientas disponibles del sistema</p>
              </div>
            </div>
          </CardHeader>
          <CardContent className="px-4 sm:px-6 pb-4 sm:pb-6">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Button className="bg-[#3B82F6] hover:bg-[#3B82F6]/90 text-white font-semibold py-4 sm:py-6 h-auto flex flex-col items-center gap-2 transition-all hover:shadow-lg">
                <MapPin className="w-5 h-5 sm:w-6 sm:h-6" />
                <span className="text-sm sm:text-base">Ver Mapa GPS</span>
                <span className="text-xs font-normal">Ubicación de cobradores</span>
              </Button>
              <Button variant="outline" className="border-2 border-[#E6A65D] text-[#E6A65D] hover:bg-[#E6A65D]/10 font-semibold py-4 sm:py-6 h-auto flex flex-col items-center gap-2 transition-all hover:shadow-lg">
                <Clock className="w-5 h-5 sm:w-6 sm:h-6" />
                <span className="text-sm sm:text-base">Auditoría</span>
                <span className="text-xs font-normal">Historial de actividades</span>
              </Button>
            </div>
          </CardContent>
        </Card>
      </section>

      {/* Solicitudes Recientes */}
      <section>
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader className="pb-3 px-4 sm:px-6 pt-4 sm:pt-6">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
              <div>
                <CardTitle className="text-lg sm:text-xl text-[#0B2B48]">Solicitudes Recientes</CardTitle>
                <p className="text-xs sm:text-sm text-muted-foreground mt-1">Nuevas solicitudes de crédito</p>
              </div>
              <div className="flex items-center gap-2">
                <span className="px-3 py-1 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308] whitespace-nowrap">
                  5 pendientes
                </span>
              </div>
            </div>
          </CardHeader>
          <CardContent className="px-4 sm:px-6 pb-4 sm:pb-6">
            <div className="overflow-x-auto -mx-4 sm:mx-0 sm:overflow-visible">
              <table className="w-full min-w-max sm:min-w-full">
                <thead>
                  <tr className="border-b border-border">
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider whitespace-nowrap">
                      Cliente
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider whitespace-nowrap">
                      Monto
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider whitespace-nowrap">
                      Fecha
                    </th>
                    <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider whitespace-nowrap">
                      Estado
                    </th>
                    <th className="text-right py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider whitespace-nowrap">
                      Acción
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {solicitudes.length > 0 ? solicitudes.map((solicitud) => (
                    <tr key={solicitud.id} className="border-b border-border last:border-0 hover:bg-muted/30 transition-colors">
                      <td className="py-3 sm:py-4 px-4">
                        <div className="min-w-0">
                          <p className="text-xs sm:text-sm font-medium text-foreground truncate">{solicitud.fullName}</p>
                          <p className="text-xs text-muted-foreground truncate">{solicitud.phone || 'Sin teléfono'}</p>
                        </div>
                      </td>
                      <td className="py-3 sm:py-4 px-4 whitespace-nowrap">
                        <p className="text-xs sm:text-sm font-semibold text-[#0B2B48]">
                          ${solicitud.requestedAmount?.toLocaleString("es-MX") || '0'}
                        </p>
                      </td>
                      <td className="py-3 sm:py-4 px-4 whitespace-nowrap">
                        <div className="flex items-center gap-1">
                          <Clock className="w-3 h-3 sm:w-3.5 sm:h-3.5 text-muted-foreground flex-shrink-0" />
                          <span className="text-xs sm:text-sm text-muted-foreground">
                            {solicitud.createdAt ? new Date(solicitud.createdAt).toLocaleDateString('es-MX', { month: 'short', day: 'numeric' }) : 'N/A'}
                          </span>
                        </div>
                      </td>
                      <td className="py-3 sm:py-4 px-4 whitespace-nowrap">{getEstadoBadge(solicitud.status)}</td>
                      <td className="py-3 sm:py-4 px-4 text-right whitespace-nowrap">
                        <Button
                          size="sm"
                          className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold shadow-sm text-xs sm:text-sm px-2 sm:px-3"
                        >
                          Aprobar
                        </Button>
                      </td>
                    </tr>
                  )) : (
                    <tr>
                      <td colSpan={5} className="py-8 px-4 text-center text-muted-foreground text-sm">
                        No hay solicitudes pendientes
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Table Footer */}
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mt-4 pt-4 border-t border-border">
              <p className="text-xs sm:text-sm text-muted-foreground text-center sm:text-left">
                Mostrando <span className="font-medium">5</span> de <span className="font-medium">12</span> solicitudes
              </p>
              <Button variant="outline" size="sm" className="text-[#0B2B48] bg-transparent text-xs sm:text-sm w-full sm:w-auto">
                Ver todas
                <ArrowRight className="w-3 h-3 sm:w-4 sm:h-4 ml-2" />
              </Button>
            </div>
          </CardContent>
        </Card>
      </section>
    </div>
  )
}
