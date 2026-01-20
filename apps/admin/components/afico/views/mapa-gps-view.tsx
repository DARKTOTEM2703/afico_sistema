"use client"

import { MapPin, Phone, Clock, Navigation, User, CheckCircle, AlertTriangle, RefreshCw, Maximize2 } from "lucide-react"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Button } from "@/components/ui/button"

const cobradores = [
  {
    id: "COB-001",
    nombre: "Juan Rodríguez",
    iniciales: "JR",
    telefono: "99 9000 0000",
    zona: "Col. Roma Norte",
    estado: "activo",
    cobrosHoy: 12,
    cobrosPendientes: 5,
    ultimaUbicacion: "Hace 2 min",
    montoRecaudado: 18500,
  },
  {
    id: "COB-002",
    nombre: "Miguel Pérez",
    iniciales: "MP",
    telefono: "99 9000 0000",
    zona: "Col. Condesa",
    estado: "activo",
    cobrosHoy: 8,
    cobrosPendientes: 9,
    ultimaUbicacion: "Hace 5 min",
    montoRecaudado: 12300,
  },
  {
    id: "COB-003",
    nombre: "Laura Sánchez",
    iniciales: "LS",
    telefono: "99 9000 0000",
    zona: "Col. Del Valle",
    estado: "pausa",
    cobrosHoy: 15,
    cobrosPendientes: 2,
    ultimaUbicacion: "Hace 15 min",
    montoRecaudado: 22100,
  },
  {
    id: "COB-004",
    nombre: "Alejandro García",
    iniciales: "AG",
    telefono: "99 9000 0000",
    zona: "Col. Polanco",
    estado: "atrasado",
    cobrosHoy: 5,
    cobrosPendientes: 12,
    ultimaUbicacion: "Hace 30 min",
    montoRecaudado: 7500,
  },
  {
    id: "COB-005",
    nombre: "Patricia López",
    iniciales: "PL",
    telefono: "99 9000 0000",
    zona: "Col. Narvarte",
    estado: "activo",
    cobrosHoy: 10,
    cobrosPendientes: 7,
    ultimaUbicacion: "Hace 1 min",
    montoRecaudado: 15800,
  },
]

const getEstadoBadge = (estado: string) => {
  switch (estado) {
    case "activo":
      return (
        <span className="flex items-center gap-1 px-2 py-0.5 text-xs font-medium rounded-full bg-[#22C55E]/10 text-[#22C55E]">
          <span className="w-1.5 h-1.5 bg-[#22C55E] rounded-full animate-pulse" />
          Activo
        </span>
      )
    case "pausa":
      return (
        <span className="flex items-center gap-1 px-2 py-0.5 text-xs font-medium rounded-full bg-[#EAB308]/10 text-[#EAB308]">
          <span className="w-1.5 h-1.5 bg-[#EAB308] rounded-full" />
          En Pausa
        </span>
      )
    case "atrasado":
      return (
        <span className="flex items-center gap-1 px-2 py-0.5 text-xs font-medium rounded-full bg-[#EF4444]/10 text-[#EF4444]">
          <span className="w-1.5 h-1.5 bg-[#EF4444] rounded-full" />
          Atrasado
        </span>
      )
    default:
      return null
  }
}

export function MapaGPSView() {
  const totalRecaudado = cobradores.reduce((sum, c) => sum + c.montoRecaudado, 0)
  const totalCobros = cobradores.reduce((sum, c) => sum + c.cobrosHoy, 0)
  const totalPendientes = cobradores.reduce((sum, c) => sum + c.cobrosPendientes, 0)

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-semibold text-[#0B2B48]">Mapa GPS en Tiempo Real</h3>
          <p className="text-sm text-muted-foreground">Seguimiento de cobradores y rutas de cobranza</p>
        </div>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm">
            <RefreshCw className="w-4 h-4 mr-2" />
            Actualizar
          </Button>
          <Button className="bg-[#E6A65D] hover:bg-[#d4954d] text-[#0B2B48] font-semibold" size="sm">
            <Maximize2 className="w-4 h-4 mr-2" />
            Pantalla Completa
          </Button>
        </div>
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#22C55E]/10 rounded-lg flex items-center justify-center">
                <User className="w-5 h-5 text-[#22C55E]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Cobradores Activos</p>
                <p className="text-lg font-bold text-[#0B2B48]">{cobradores.filter(c => c.estado === "activo").length} / {cobradores.length}</p>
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
                <p className="text-xs text-muted-foreground">Cobros Realizados</p>
                <p className="text-lg font-bold text-[#3B82F6]">{totalCobros}</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#EAB308]/10 rounded-lg flex items-center justify-center">
                <AlertTriangle className="w-5 h-5 text-[#EAB308]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Pendientes</p>
                <p className="text-lg font-bold text-[#EAB308]">{totalPendientes}</p>
              </div>
            </div>
          </CardContent>
        </Card>
        <Card className="bg-white border-0 shadow-sm">
          <CardContent className="p-4">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 bg-[#22C55E]/10 rounded-lg flex items-center justify-center">
                <Navigation className="w-5 h-5 text-[#22C55E]" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Recaudado Hoy</p>
                <p className="text-lg font-bold text-[#22C55E]">${totalRecaudado.toLocaleString("es-MX")}</p>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Main Content */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Map */}
        <Card className="lg:col-span-2 bg-white border-0 shadow-sm">
          <CardHeader className="pb-3">
            <CardTitle className="text-[#0B2B48]">Mapa de Ubicaciones</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="relative w-full h-[500px] bg-gradient-to-br from-[#0B2B48]/5 to-[#3B82F6]/5 rounded-xl overflow-hidden border border-border">
              {/* Map Placeholder */}
              <div className="absolute inset-0 flex items-center justify-center">
                <div className="text-center">
                  <div className="w-20 h-20 bg-[#0B2B48]/10 rounded-full flex items-center justify-center mx-auto mb-4">
                    <MapPin className="w-10 h-10 text-[#0B2B48]" />
                  </div>
                  <p className="text-base font-medium text-[#0B2B48]">Google Maps API</p>
                  <p className="text-sm text-muted-foreground mt-1">Integración con seguimiento GPS</p>
                </div>
              </div>

              {/* Sample Markers */}
              <div className="absolute top-[20%] left-[25%] w-10 h-10 bg-[#22C55E] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg cursor-pointer hover:scale-110 transition-transform">
                JR
              </div>
              <div className="absolute top-[35%] right-[35%] w-10 h-10 bg-[#3B82F6] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg cursor-pointer hover:scale-110 transition-transform">
                MP
              </div>
              <div className="absolute bottom-[30%] left-[45%] w-10 h-10 bg-[#EAB308] rounded-full flex items-center justify-center text-[#0B2B48] text-xs font-bold shadow-lg cursor-pointer hover:scale-110 transition-transform">
                LS
              </div>
              <div className="absolute top-[50%] right-[20%] w-10 h-10 bg-[#EF4444] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg cursor-pointer hover:scale-110 transition-transform">
                AG
              </div>
              <div className="absolute bottom-[25%] left-[20%] w-10 h-10 bg-[#22C55E] rounded-full flex items-center justify-center text-white text-xs font-bold shadow-lg cursor-pointer hover:scale-110 transition-transform animate-pulse">
                PL
              </div>

              {/* Legend */}
              <div className="absolute bottom-4 left-4 bg-white/95 backdrop-blur-sm rounded-lg p-4 shadow-md">
                <p className="text-xs font-semibold text-[#0B2B48] mb-3">Estado de Cobradores</p>
                <div className="space-y-2">
                  <div className="flex items-center gap-2">
                    <div className="w-4 h-4 bg-[#22C55E] rounded-full" />
                    <span className="text-xs text-foreground">En ruta - Al día</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-4 h-4 bg-[#3B82F6] rounded-full" />
                    <span className="text-xs text-foreground">En progreso</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-4 h-4 bg-[#EAB308] rounded-full" />
                    <span className="text-xs text-foreground">En pausa</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-4 h-4 bg-[#EF4444] rounded-full" />
                    <span className="text-xs text-foreground">Atrasado</span>
                  </div>
                </div>
              </div>

              {/* Zoom Controls */}
              <div className="absolute top-4 right-4 bg-white/95 backdrop-blur-sm rounded-lg shadow-md overflow-hidden">
                <button className="w-10 h-10 flex items-center justify-center text-[#0B2B48] hover:bg-muted/50 border-b border-border">
                  +
                </button>
                <button className="w-10 h-10 flex items-center justify-center text-[#0B2B48] hover:bg-muted/50">
                  -
                </button>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* Collectors List */}
        <Card className="bg-white border-0 shadow-sm">
          <CardHeader className="pb-3">
            <CardTitle className="text-[#0B2B48]">Cobradores en Ruta</CardTitle>
          </CardHeader>
          <CardContent className="p-0">
            <div className="divide-y divide-border max-h-[500px] overflow-y-auto">
              {cobradores.map((cobrador) => (
                <div key={cobrador.id} className="p-4 hover:bg-muted/30 transition-colors cursor-pointer">
                  <div className="flex items-start gap-3">
                    <div className={`w-10 h-10 rounded-full flex items-center justify-center text-white text-xs font-bold ${
                      cobrador.estado === "activo" ? "bg-[#22C55E]" :
                      cobrador.estado === "pausa" ? "bg-[#EAB308] text-[#0B2B48]" : "bg-[#EF4444]"
                    }`}>
                      {cobrador.iniciales}
                    </div>
                    <div className="flex-1 min-w-0">
                      <div className="flex items-center justify-between gap-2">
                        <p className="text-sm font-semibold text-[#0B2B48] truncate">{cobrador.nombre}</p>
                        {getEstadoBadge(cobrador.estado)}
                      </div>
                      <div className="flex items-center gap-1.5 mt-1">
                        <MapPin className="w-3 h-3 text-muted-foreground" />
                        <span className="text-xs text-muted-foreground">{cobrador.zona}</span>
                      </div>
                      <div className="flex items-center gap-4 mt-2">
                        <div className="flex items-center gap-1">
                          <CheckCircle className="w-3 h-3 text-[#22C55E]" />
                          <span className="text-xs text-muted-foreground">{cobrador.cobrosHoy} cobros</span>
                        </div>
                        <div className="flex items-center gap-1">
                          <Clock className="w-3 h-3 text-[#EAB308]" />
                          <span className="text-xs text-muted-foreground">{cobrador.cobrosPendientes} pend.</span>
                        </div>
                      </div>
                      <div className="flex items-center justify-between mt-2">
                        <span className="text-xs text-[#22C55E] font-semibold">
                          ${cobrador.montoRecaudado.toLocaleString("es-MX")}
                        </span>
                        <span className="text-xs text-muted-foreground">{cobrador.ultimaUbicacion}</span>
                      </div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  )
}
