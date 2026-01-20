"use client"

import { Download, Calendar, TrendingUp, TrendingDown, DollarSign, Users, FileText, PieChart, BarChart3 } from "lucide-react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"

const reportesDisponibles = [
  {
    id: 1,
    nombre: "Reporte de Cobranza Diaria",
    descripcion: "Resumen de cobros realizados y pendientes del día",
    icono: DollarSign,
    ultimaActualizacion: "Hoy, 14:30",
    tipo: "diario",
  },
  {
    id: 2,
    nombre: "Cartera por Vencer",
    descripcion: "Préstamos próximos a vencer en los siguientes 7 días",
    icono: Calendar,
    ultimaActualizacion: "Hoy, 10:00",
    tipo: "semanal",
  },
  {
    id: 3,
    nombre: "Análisis de Morosidad",
    descripcion: "Detalle de clientes en mora y antigüedad de deuda",
    icono: TrendingDown,
    ultimaActualizacion: "17 Ene 2026",
    tipo: "mensual",
  },
  {
    id: 4,
    nombre: "Rendimiento de Cobradores",
    descripcion: "Métricas de eficiencia por cobrador",
    icono: Users,
    ultimaActualizacion: "17 Ene 2026",
    tipo: "semanal",
  },
  {
    id: 5,
    nombre: "Estado de Cartera",
    descripcion: "Distribución de préstamos por estado y monto",
    icono: PieChart,
    ultimaActualizacion: "17 Ene 2026",
    tipo: "mensual",
  },
  {
    id: 6,
    nombre: "Comparativo Mensual",
    descripcion: "Comparación de métricas vs mes anterior",
    icono: BarChart3,
    ultimaActualizacion: "01 Ene 2026",
    tipo: "mensual",
  },
]

const metricas = [
  { label: "Recuperación del Mes", valor: "$485,200", cambio: "+12.5%", positivo: true },
  { label: "Tasa de Morosidad", valor: "5.2%", cambio: "-0.8%", positivo: true },
  { label: "Nuevos Préstamos", valor: "156", cambio: "+23", positivo: true },
  { label: "Clientes Perdidos", valor: "8", cambio: "+3", positivo: false },
]

export function ReportesView() {
  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-semibold text-[#0B2B48]">Centro de Reportes</h3>
          <p className="text-sm text-muted-foreground">Genera y descarga reportes detallados del sistema</p>
        </div>
        <div className="flex items-center gap-2">
          <select className="px-4 py-2 text-sm bg-white border border-border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#E6A65D]/50">
            <option value="enero">Enero 2026</option>
            <option value="diciembre">Diciembre 2025</option>
            <option value="noviembre">Noviembre 2025</option>
          </select>
          <Button className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold">
            <FileText className="w-4 h-4 mr-2" />
            Generar Reporte
          </Button>
        </div>
      </div>

      {/* Quick Stats */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        {metricas.map((metrica, index) => (
          <Card key={index} className="bg-white border-0 shadow-sm">
            <CardContent className="p-4">
              <p className="text-sm text-muted-foreground">{metrica.label}</p>
              <div className="flex items-end justify-between mt-2">
                <p className="text-2xl font-bold text-[#0B2B48]">{metrica.valor}</p>
                <div className={`flex items-center gap-1 ${metrica.positivo ? "text-[#22C55E]" : "text-[#EF4444]"}`}>
                  {metrica.positivo ? (
                    <TrendingUp className="w-4 h-4" />
                  ) : (
                    <TrendingDown className="w-4 h-4" />
                  )}
                  <span className="text-sm font-medium">{metrica.cambio}</span>
                </div>
              </div>
            </CardContent>
          </Card>
        ))}
      </div>

      {/* Chart Placeholder */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader>
            <CardTitle className="text-[#0B2B48]">Cobranza Semanal</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="h-64 bg-gradient-to-br from-[#0B2B48]/5 to-[#E6A65D]/5 rounded-xl flex items-center justify-center border border-border">
              <div className="text-center">
                <BarChart3 className="w-12 h-12 text-[#0B2B48]/30 mx-auto mb-2" />
                <p className="text-sm text-muted-foreground">Gráfico de barras</p>
                <p className="text-xs text-muted-foreground">Cobranza por día de la semana</p>
              </div>
            </div>
            {/* Mock Bar Chart */}
            <div className="flex items-end justify-between gap-2 mt-4 h-32 px-4">
              {["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"].map((dia, i) => {
                const heights = [60, 80, 75, 90, 85, 40, 20]
                return (
                  <div key={dia} className="flex-1 flex flex-col items-center gap-2">
                    <div
                      className="w-full bg-[#E6A65D] rounded-t-sm transition-all hover:bg-[#d4954d]"
                      style={{ height: `${heights[i]}%` }}
                    />
                    <span className="text-xs text-muted-foreground">{dia}</span>
                  </div>
                )
              })}
            </div>
          </CardContent>
        </Card>

        <Card className="bg-white border-0 shadow-sm">
          <CardHeader>
            <CardTitle className="text-[#0B2B48]">Distribución de Cartera</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="h-64 bg-gradient-to-br from-[#0B2B48]/5 to-[#22C55E]/5 rounded-xl flex items-center justify-center border border-border">
              <div className="text-center">
                <PieChart className="w-12 h-12 text-[#0B2B48]/30 mx-auto mb-2" />
                <p className="text-sm text-muted-foreground">Gráfico circular</p>
                <p className="text-xs text-muted-foreground">Estado de los préstamos</p>
              </div>
            </div>
            {/* Mock Legend */}
            <div className="grid grid-cols-2 gap-4 mt-4">
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#22C55E] rounded-full" />
                <span className="text-sm text-muted-foreground">Al día (72%)</span>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#EAB308] rounded-full" />
                <span className="text-sm text-muted-foreground">Parcial (15%)</span>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#EF4444] rounded-full" />
                <span className="text-sm text-muted-foreground">En mora (8%)</span>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#3B82F6] rounded-full" />
                <span className="text-sm text-muted-foreground">Liquidado (5%)</span>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Available Reports */}
      <Card className="bg-white border-0 shadow-sm">
        <CardHeader>
          <CardTitle className="text-[#0B2B48]">Reportes Disponibles</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {reportesDisponibles.map((reporte) => (
              <div
                key={reporte.id}
                className="p-4 border border-border rounded-xl hover:border-[#E6A65D]/50 hover:shadow-md transition-all cursor-pointer group"
              >
                <div className="flex items-start gap-4">
                  <div className="w-12 h-12 bg-[#0B2B48]/5 rounded-xl flex items-center justify-center group-hover:bg-[#E6A65D]/10 transition-colors">
                    <reporte.icono className="w-6 h-6 text-[#0B2B48] group-hover:text-[#E6A65D] transition-colors" />
                  </div>
                  <div className="flex-1 min-w-0">
                    <h4 className="text-sm font-semibold text-[#0B2B48] truncate">{reporte.nombre}</h4>
                    <p className="text-xs text-muted-foreground mt-1 line-clamp-2">{reporte.descripcion}</p>
                    <div className="flex items-center justify-between mt-3">
                      <span className={`px-2 py-0.5 text-xs font-medium rounded-full ${
                        reporte.tipo === "diario" ? "bg-[#22C55E]/10 text-[#22C55E]" :
                        reporte.tipo === "semanal" ? "bg-[#3B82F6]/10 text-[#3B82F6]" :
                        "bg-[#E6A65D]/10 text-[#E6A65D]"
                      }`}>
                        {reporte.tipo.charAt(0).toUpperCase() + reporte.tipo.slice(1)}
                      </span>
                      <span className="text-xs text-muted-foreground">{reporte.ultimaActualizacion}</span>
                    </div>
                  </div>
                </div>
                <Button
                  variant="outline"
                  size="sm"
                  className="w-full mt-4 text-[#0B2B48] border-[#0B2B48]/20 hover:bg-[#0B2B48] hover:text-white bg-transparent"
                >
                  <Download className="w-4 h-4 mr-2" />
                  Descargar PDF
                </Button>
              </div>
            ))}
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
