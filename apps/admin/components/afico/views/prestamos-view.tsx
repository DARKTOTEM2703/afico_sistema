"use client"

import { useState } from "react"
import { Search, Filter, Plus, Eye, Calendar, DollarSign, Clock, CheckCircle, AlertTriangle, XCircle } from "lucide-react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"

interface Prestamo {
  id: string
  cliente: string
  montoOriginal: number
  saldoPendiente: number
  cuotaDiaria: number
  plazo: number
  diasPagados: number
  fechaInicio: string
  proximoPago: string
  estado: "activo" | "mora" | "liquidado" | "parcial"
}

const prestamos: Prestamo[] = [
  {
    id: "PRE-001",
    cliente: "María González Pérez",
    montoOriginal: 15000,
    saldoPendiente: 8500,
    cuotaDiaria: 250,
    plazo: 60,
    diasPagados: 26,
    fechaInicio: "01 Dic 2025",
    proximoPago: "19 Ene 2026",
    estado: "activo",
  },
  {
    id: "PRE-002",
    cliente: "Roberto Hernández Silva",
    montoOriginal: 8000,
    saldoPendiente: 8000,
    cuotaDiaria: 136,
    plazo: 80,
    diasPagados: 0,
    fechaInicio: "10 Ene 2026",
    proximoPago: "Vencido",
    estado: "mora",
  },
  {
    id: "PRE-003",
    cliente: "Ana Martínez López",
    montoOriginal: 25000,
    saldoPendiente: 15000,
    cuotaDiaria: 416,
    plazo: 60,
    diasPagados: 24,
    fechaInicio: "15 Dic 2025",
    proximoPago: "19 Ene 2026",
    estado: "activo",
  },
  {
    id: "PRE-004",
    cliente: "Luis Ramírez García",
    montoOriginal: 12000,
    saldoPendiente: 0,
    cuotaDiaria: 200,
    plazo: 60,
    diasPagados: 60,
    fechaInicio: "01 Nov 2025",
    proximoPago: "-",
    estado: "liquidado",
  },
  {
    id: "PRE-005",
    cliente: "Carmen Sánchez Ruiz",
    montoOriginal: 10000,
    saldoPendiente: 6800,
    cuotaDiaria: 167,
    plazo: 60,
    diasPagados: 19,
    fechaInicio: "20 Dic 2025",
    proximoPago: "19 Ene 2026",
    estado: "parcial",
  },
]

const getEstadoBadge = (estado: string) => {
  switch (estado) {
    case "activo":
      return (
        <span className="flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-full bg-[#22C55E]/10 text-[#22C55E]">
          <CheckCircle className="w-3 h-3" />
          Activo
        </span>
      )
    case "mora":
      return (
        <span className="flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-full bg-[#EF4444]/10 text-[#EF4444]">
          <XCircle className="w-3 h-3" />
          En Mora
        </span>
      )
    case "liquidado":
      return (
        <span className="flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-full bg-[#3B82F6]/10 text-[#3B82F6]">
          <CheckCircle className="w-3 h-3" />
          Liquidado
        </span>
      )
    case "parcial":
      return (
        <span className="flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308]">
          <AlertTriangle className="w-3 h-3" />
          Pago Parcial
        </span>
      )
    default:
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-muted text-muted-foreground">{estado}</span>
  }
}

export function PrestamosView() {
  const [selectedPrestamo, setSelectedPrestamo] = useState<Prestamo | null>(null)

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-semibold text-[#0B2B48]">Gestión de Préstamos</h3>
          <p className="text-sm text-muted-foreground">Administra todos los créditos activos y su historial</p>
        </div>
        <Button className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold">
          <Plus className="w-4 h-4 mr-2" />
          Nuevo Préstamo
        </Button>
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 md:grid-cols-5 gap-4">
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#0B2B48]/10 rounded-lg flex items-center justify-center">
                <DollarSign className="w-5 h-5 text-[#0B2B48]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Total Activo</p>
                <p className="text-lg font-bold text-[#0B2B48]">$2.4M</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#22C55E]/10 rounded-lg flex items-center justify-center">
                <CheckCircle className="w-5 h-5 text-[#22C55E]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Al Día</p>
                <p className="text-lg font-bold text-[#22C55E]">847</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#EF4444]/10 rounded-lg flex items-center justify-center">
                <AlertTriangle className="w-5 h-5 text-[#EF4444]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">En Mora</p>
                <p className="text-lg font-bold text-[#EF4444]">56</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#EAB308]/10 rounded-lg flex items-center justify-center">
                <Clock className="w-5 h-5 text-[#EAB308]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Pago Parcial</p>
                <p className="text-lg font-bold text-[#EAB308]">23</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#3B82F6]/10 rounded-lg flex items-center justify-center">
                <CheckCircle className="w-5 h-5 text-[#3B82F6]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Liquidados</p>
                <p className="text-lg font-bold text-[#3B82F6]">312</p>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Search and Filters */}
      <Card className="bg-white border-0 shadow-sm">
        <CardContent className="p-4">
          <div className="flex flex-col md:flex-row gap-4">
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
              <input
                type="text"
                placeholder="Buscar por ID, cliente o monto..."
                className="w-full pl-10 pr-4 py-2.5 text-sm bg-muted/50 border border-border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#E6A65D]/50 focus:border-[#E6A65D]"
              />
            </div>
            <div className="flex gap-2">
              <select className="px-4 py-2.5 text-sm bg-muted/50 border border-border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#E6A65D]/50">
                <option value="">Todos los estados</option>
                <option value="activo">Activo</option>
                <option value="mora">En Mora</option>
                <option value="parcial">Pago Parcial</option>
                <option value="liquidado">Liquidado</option>
              </select>
              <Button variant="outline" className="shrink-0 bg-transparent">
                <Filter className="w-4 h-4 mr-2" />
                Más Filtros
              </Button>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Loans Table */}
      <Card className="bg-white border-0 shadow-sm">
        <CardHeader className="pb-3">
          <CardTitle className="text-[#0B2B48]">Préstamos Registrados</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr className="border-b border-border">
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    ID / Cliente
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Monto Original
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Saldo Pendiente
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Progreso
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Próximo Pago
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Estado
                  </th>
                  <th className="text-right py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Acciones
                  </th>
                </tr>
              </thead>
              <tbody>
                {prestamos.map((prestamo) => {
                  const progreso = Math.round((prestamo.diasPagados / prestamo.plazo) * 100)
                  return (
                    <tr key={prestamo.id} className="border-b border-border last:border-0 hover:bg-muted/30 transition-colors">
                      <td className="py-4 px-4">
                        <div>
                          <p className="text-sm font-semibold text-[#0B2B48]">{prestamo.id}</p>
                          <p className="text-sm text-foreground">{prestamo.cliente}</p>
                        </div>
                      </td>
                      <td className="py-4 px-4">
                        <p className="text-sm font-semibold text-[#0B2B48]">
                          ${prestamo.montoOriginal.toLocaleString("es-MX")}
                        </p>
                        <p className="text-xs text-muted-foreground">
                          Cuota: ${prestamo.cuotaDiaria}/día
                        </p>
                      </td>
                      <td className="py-4 px-4">
                        <p className={`text-sm font-semibold ${prestamo.saldoPendiente === 0 ? "text-[#22C55E]" : "text-[#0B2B48]"}`}>
                          ${prestamo.saldoPendiente.toLocaleString("es-MX")}
                        </p>
                      </td>
                      <td className="py-4 px-4">
                        <div className="w-32">
                          <div className="flex items-center justify-between mb-1">
                            <span className="text-xs text-muted-foreground">
                              {prestamo.diasPagados}/{prestamo.plazo} días
                            </span>
                            <span className="text-xs font-semibold text-[#0B2B48]">{progreso}%</span>
                          </div>
                          <div className="h-2 bg-muted rounded-full overflow-hidden">
                            <div
                              className={`h-full rounded-full ${
                                prestamo.estado === "liquidado"
                                  ? "bg-[#3B82F6]"
                                  : prestamo.estado === "mora"
                                    ? "bg-[#EF4444]"
                                    : prestamo.estado === "parcial"
                                      ? "bg-[#EAB308]"
                                      : "bg-[#22C55E]"
                              }`}
                              style={{ width: `${progreso}%` }}
                            />
                          </div>
                        </div>
                      </td>
                      <td className="py-4 px-4">
                        <div className="flex items-center gap-1.5">
                          <Calendar className="w-3.5 h-3.5 text-muted-foreground" />
                          <span className={`text-sm ${prestamo.proximoPago === "Vencido" ? "text-[#EF4444] font-semibold" : "text-muted-foreground"}`}>
                            {prestamo.proximoPago}
                          </span>
                        </div>
                      </td>
                      <td className="py-4 px-4">{getEstadoBadge(prestamo.estado)}</td>
                      <td className="py-4 px-4 text-right">
                        <Button
                          size="sm"
                          variant="outline"
                          className="text-[#0B2B48] bg-transparent"
                          onClick={() => setSelectedPrestamo(prestamo)}
                        >
                          <Eye className="w-4 h-4 mr-1" />
                          Ver
                        </Button>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
