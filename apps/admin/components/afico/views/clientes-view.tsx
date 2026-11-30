"use client"

import { useEffect, useState, useCallback } from "react"
import { Search, Filter, Plus, MoreHorizontal, Phone, MapPin, CreditCard, Loader2, RefreshCw, AlertCircle } from "lucide-react"
import { useAdminRole } from "@/lib/contexts/AdminRoleContext"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { Alert, AlertDescription } from "@/components/ui/alert"
import { businessApi } from "@/lib/services/business-api.service"

interface Cliente {
  id: string
  nombre: string
  telefono: string
  email: string
  direccion: string
  prestamosActivos: number
  saldoPendiente: number
  estado: "al_dia" | "mora" | "parcial"
  ultimoPago: string
}

interface ClientStats {
  totalClients: number
  activeClients: number
  inDefault: number
  newThisMonth: number
}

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
  
  const [clientes, setClientes] = useState<Cliente[]>([])
  const [stats, setStats] = useState<ClientStats>({ totalClients: 0, activeClients: 0, inDefault: 0, newThisMonth: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [searchTerm, setSearchTerm] = useState("")

  const fetchClientes = useCallback(async () => {
    setLoading(true)
    setError(null)
    
    try {
      // Obtener clientes de la API
      const clientsData = await businessApi.clients.getAll()
      
      // Transformar datos del backend al formato del frontend
      const transformedClients: Cliente[] = clientsData.map((client: any) => ({
        id: client.id || client.clientCode || `CLT-${Math.random().toString(36).substr(2, 6)}`,
        nombre: client.fullName || client.name || "Sin nombre",
        telefono: client.phoneNumber || client.phone || "Sin teléfono",
        email: client.email || "Sin email",
        direccion: client.address || "Sin dirección",
        prestamosActivos: client.activeLoans || 0,
        saldoPendiente: client.outstandingBalance || client.balance || 0,
        estado: client.status === "OVERDUE" ? "mora" : 
                client.status === "PARTIAL" ? "parcial" : "al_dia",
        ultimoPago: client.lastPaymentDate || "Sin pagos"
      }))
      
      setClientes(transformedClients)
      
      // Obtener estadísticas
      try {
        const statsData = await businessApi.clients.getStats()
        setStats({
          totalClients: statsData.totalClients || transformedClients.length,
          activeClients: statsData.activeClients || transformedClients.filter(c => c.estado === "al_dia").length,
          inDefault: statsData.inDefault || transformedClients.filter(c => c.estado === "mora").length,
          newThisMonth: statsData.newThisMonth || 0
        })
      } catch {
        // Calcular stats localmente si el endpoint falla
        setStats({
          totalClients: transformedClients.length,
          activeClients: transformedClients.filter(c => c.estado === "al_dia").length,
          inDefault: transformedClients.filter(c => c.estado === "mora").length,
          newThisMonth: 0
        })
      }
    } catch (err: any) {
      console.error("Error fetching clients:", err)
      setError(err.message || "Error al cargar los clientes")
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    fetchClientes()
  }, [fetchClientes])

  // Filtrar clientes por término de búsqueda
  const filteredClientes = clientes.filter(cliente => 
    cliente.nombre.toLowerCase().includes(searchTerm.toLowerCase()) ||
    cliente.telefono.includes(searchTerm) ||
    cliente.email.toLowerCase().includes(searchTerm.toLowerCase())
  )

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
        <div className="flex gap-2">
          <Button 
            variant="outline" 
            size="sm" 
            onClick={fetchClientes}
            disabled={loading}
          >
            <RefreshCw className={`w-4 h-4 mr-2 ${loading ? 'animate-spin' : ''}`} />
            Actualizar
          </Button>
          {canCreateClient && (
            <Button className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold">
              <Plus className="w-4 h-4 mr-2" />
              Nuevo Cliente
            </Button>
          )}
        </div>
      </div>

      {/* Error Message */}
      {error && (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" />
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      {/* Stats Cards - Datos reales */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Total Clientes</p>
            <p className="text-2xl font-bold text-[#0B2B48]">
              {loading ? <Loader2 className="w-6 h-6 animate-spin" /> : stats.totalClients.toLocaleString('es-MX')}
            </p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Clientes Activos</p>
            <p className="text-2xl font-bold text-[#22C55E]">
              {loading ? <Loader2 className="w-6 h-6 animate-spin" /> : stats.activeClients.toLocaleString('es-MX')}
            </p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">En Mora</p>
            <p className="text-2xl font-bold text-[#EF4444]">
              {loading ? <Loader2 className="w-6 h-6 animate-spin" /> : stats.inDefault}
            </p>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <p className="text-sm text-muted-foreground">Nuevos este mes</p>
            <p className="text-2xl font-bold text-[#3B82F6]">
              {loading ? <Loader2 className="w-6 h-6 animate-spin" /> : stats.newThisMonth}
            </p>
          </CardContent>
        </Card>
      </div>

      {/* Search and Filters - Funcional */}
      <Card className="bg-white border-0 shadow-sm">
        <CardContent className="p-4">
          <div className="flex flex-col md:flex-row gap-4">
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
              <input
                type="text"
                placeholder="Buscar por nombre, teléfono o email..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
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

      {/* Clients Table - Datos reales */}
      <Card className="bg-white border-0 shadow-sm">
        <CardHeader className="pb-3">
          <div className="flex items-center justify-between">
            <CardTitle className="text-[#0B2B48]">Clientes Registrados</CardTitle>
            <span className="text-sm text-muted-foreground">
              {filteredClientes.length} de {clientes.length} clientes
            </span>
          </div>
        </CardHeader>
        <CardContent>
          {loading ? (
            <div className="flex items-center justify-center py-12">
              <Loader2 className="w-8 h-8 animate-spin text-primary" />
              <span className="ml-2 text-muted-foreground">Cargando clientes...</span>
            </div>
          ) : filteredClientes.length === 0 ? (
            <div className="text-center py-12 text-muted-foreground">
              {searchTerm ? "No se encontraron clientes con ese criterio" : "No hay clientes registrados"}
            </div>
          ) : (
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
                  {filteredClientes.map((cliente) => (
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
          )}
        </CardContent>
      </Card>
    </div>
  )
}
