"use client"

import { Search, Filter, Plus, MoreHorizontal, Phone, MapPin, CreditCard } from "lucide-react"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"

const clientes = [
  {
    id: "CLT-001",
    nombre: "María González Pérez",
    telefono: "99 9000 0000",
    email: "maria.gonzalez@example.com",
    direccion: "Col. Roma Norte, CDMX",
    prestamosActivos: 2,
    saldoPendiente: 18500,
    estado: "al_dia",
    ultimoPago: "17 Ene 2026",
  },
  {
    id: "CLT-002",
    nombre: "Roberto Hernández Silva",
    telefono: "99 9000 0000",
    email: "roberto.h@example.com",
    direccion: "Col. Condesa, CDMX",
    prestamosActivos: 1,
    saldoPendiente: 8500,
    estado: "mora",
    ultimoPago: "05 Ene 2026",
  },
  {
    id: "CLT-003",
    nombre: "Ana Martínez López",
    telefono: "99 9000 0000",
    email: "ana.martinez@example.com",
    direccion: "Col. Del Valle, CDMX",
    prestamosActivos: 3,
    saldoPendiente: 45000,
    estado: "al_dia",
    ultimoPago: "18 Ene 2026",
  },
  {
    id: "CLT-004",
    nombre: "Luis Ramírez García",
    telefono: "99 9000 0000",
    email: "luis.ramirez@example.com",
    direccion: "Col. Polanco, CDMX",
    prestamosActivos: 1,
    saldoPendiente: 12000,
    estado: "parcial",
    ultimoPago: "15 Ene 2026",
  },
  {
    id: "CLT-005",
    nombre: "Carmen Sánchez Ruiz",
    telefono: "99 9000 0000",
    email: "carmen.sanchez@example.com",
    direccion: "Col. Narvarte, CDMX",
    prestamosActivos: 2,
    saldoPendiente: 22000,
    estado: "al_dia",
    ultimoPago: "17 Ene 2026",
  },
  {
    id: "CLT-006",
    nombre: "Jorge López Castro",
    telefono: "99 9000 0000",
    email: "jorge.lopez@example.com",
    direccion: "Col. Coyoacán, CDMX",
    prestamosActivos: 1,
    saldoPendiente: 5500,
    estado: "al_dia",
    ultimoPago: "16 Ene 2026",
  },
]

const getEstadoBadge = (estado: string) => {
  switch (estado) {
    case "al_dia":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#22C55E]/10 text-[#22C55E]">Al Día</span>
    case "mora":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#EF4444]/10 text-[#EF4444]">En Mora</span>
    case "parcial":
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308]">Pago Parcial</span>
    default:
      return <span className="px-2.5 py-1 text-xs font-medium rounded-full bg-muted text-muted-foreground">{estado}</span>
  }
}

export function ClientesView() {
  const { role } = useAdminRole()
  const canCreateClient = role === "ADMIN"

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-semibold text-[#0B2B48]">Listado de Clientes</h3>
          <p className="text-sm text-muted-foreground">
            {canCreateClient ? "Gestiona y visualiza todos los clientes registrados" : "Visualiza el listado de clientes"}
          </p>
        </div>
        {canCreateClient && (
          <Button className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold">
            <Plus className="w-4 h-4 mr-2" />
            Nuevo Cliente
          </Button>
        )}
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Total Clientes</p>
            <p className="text-2xl font-bold text-[#0B2B48]">1,234</p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Clientes Activos</p>
            <p className="text-2xl font-bold text-[#22C55E]">1,089</p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">En Mora</p>
            <p className="text-2xl font-bold text-[#EF4444]">78</p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Nuevos este mes</p>
            <p className="text-2xl font-bold text-[#3B82F6]">67</p>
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
                placeholder="Buscar por nombre, teléfono o email..."
                className="w-full pl-10 pr-4 py-2.5 text-sm bg-muted/50 border border-border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#E6A65D]/50 focus:border-[#E6A65D]"
              />
            </div>
            <Button variant="outline" className="shrink-0 bg-transparent">
              <Filter className="w-4 h-4 mr-2" />
              Filtros
            </Button>
          </div>
        </CardContent>
      </Card>

      {/* Clients Table */}
      <Card className="bg-white border-0 shadow-sm">
        <CardHeader className="pb-3">
          <CardTitle className="text-[#0B2B48]">Clientes Registrados</CardTitle>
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
                    Contacto
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Préstamos
                  </th>
                  <th className="text-left py-3 px-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
                    Saldo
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
                {clientes.map((cliente) => (
                  <tr key={cliente.id} className="border-b border-border last:border-0 hover:bg-muted/30 transition-colors">
                    <td className="py-4 px-4">
                      <div className="flex items-center gap-3">
                        <div className="w-10 h-10 bg-[#0B2B48]/10 rounded-full flex items-center justify-center">
                          <span className="text-sm font-semibold text-[#0B2B48]">
                            {cliente.nombre.split(" ").map(n => n[0]).slice(0, 2).join("")}
                          </span>
                        </div>
                        <div>
                          <p className="text-sm font-medium text-foreground">{cliente.nombre}</p>
                          <p className="text-xs text-muted-foreground">{cliente.id}</p>
                        </div>
                      </div>
                    </td>
                    <td className="py-4 px-4">
                      <div className="space-y-1">
                        <div className="flex items-center gap-1.5">
                          <Phone className="w-3.5 h-3.5 text-muted-foreground" />
                          <span className="text-sm text-muted-foreground">{cliente.telefono}</span>
                        </div>
                        <div className="flex items-center gap-1.5">
                          <MapPin className="w-3.5 h-3.5 text-muted-foreground" />
                          <span className="text-xs text-muted-foreground">{cliente.direccion}</span>
                        </div>
                      </div>
                    </td>
                    <td className="py-4 px-4">
                      <div className="flex items-center gap-1.5">
                        <CreditCard className="w-4 h-4 text-[#3B82F6]" />
                        <span className="text-sm font-medium text-[#0B2B48]">{cliente.prestamosActivos}</span>
                        <span className="text-xs text-muted-foreground">activos</span>
                      </div>
                    </td>
                    <td className="py-4 px-4">
                      <p className="text-sm font-semibold text-[#0B2B48]">
                        ${cliente.saldoPendiente.toLocaleString("es-MX")}
                      </p>
                      <p className="text-xs text-muted-foreground">Último pago: {cliente.ultimoPago}</p>
                    </td>
                    <td className="py-4 px-4">{getEstadoBadge(cliente.estado)}</td>
                    <td className="py-4 px-4 text-right">
                      <div className="flex items-center justify-end gap-2">
                        <Button size="sm" variant="outline" className="text-[#0B2B48] bg-transparent">
                          Ver Detalle
                        </Button>
                        {canCreateClient && (
                          <Button size="sm" variant="ghost" className="p-2">
                            <MoreHorizontal className="w-4 h-4" />
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
