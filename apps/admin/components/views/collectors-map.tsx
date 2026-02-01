"use client"

import { useEffect, useRef, useState } from "react"
import { Users, MapPin, Clock, TrendingUp } from "lucide-react"

// Función helper para calcular estado basado en fresquedad de datos
function calculateStatus(timestamp: number): "active" | "inactive" | "offline" {
    const now = Date.now()
    const diffMs = now - timestamp
    const diffMinutes = diffMs / (1000 * 60)

    if (diffMinutes < 5) return "active"      // Verde: < 5 min
    if (diffMinutes < 15) return "inactive"   // Amarillo: 5-15 min
    return "offline"                           // Rojo: > 15 min
}

interface Collector {
    id: string
    name: string
    zone: string
    latitude: number
    longitude: number
    lastUpdate: number
    clientsToday: number
    collected: number
    status: "active" | "inactive" | "offline"
}

export function CollectorsMap() {
    const mapRef = useRef<HTMLDivElement>(null)
    const [map, setMap] = useState<any>(null)
    const [isMapLoaded, setIsMapLoaded] = useState(false)
    const [collectors, setCollectors] = useState<Collector[]>([
        {
            id: "1",
            name: "Juan Pérez",
            zone: "Zona Centro",
            latitude: 19.4326,
            longitude: -99.1332,
            lastUpdate: Date.now(),
            clientsToday: 8,
            collected: 2400,
            status: "active",
        },
        {
            id: "2",
            name: "María García",
            zone: "Zona Norte",
            latitude: 19.4500,
            longitude: -99.1200,
            lastUpdate: Date.now() - 300000,
            clientsToday: 12,
            collected: 3200,
            status: "active",
        },
        {
            id: "3",
            name: "Carlos López",
            zone: "Zona Sur",
            latitude: 19.4100,
            longitude: -99.1450,
            lastUpdate: Date.now() - 900000,
            clientsToday: 6,
            collected: 1800,
            status: "inactive",
        },
    ])

    // Cargar ubicaciones reales del backend
    useEffect(() => {
        const fetchLocations = async () => {
            try {
                const response = await fetch("/api/collectors/location")
                if (response.ok) {
                    const locations = await response.json()
                    console.log("📍 Ubicaciones del backend:", locations)

                    if (Array.isArray(locations) && locations.length > 0) {
                        // Actualizar collectors con las ubicaciones reales del backend
                        const updatedCollectors = locations.map((location: any) => {
                            // Buscar el collector existente para mantener su info
                            const existing = collectors.find(
                                (c) => c.id === location.collectorId
                            )

                            return {
                                id: location.collectorId,
                                name: existing?.name || `Cobrador ${location.collectorId}`,
                                zone: existing?.zone || "Sin zona asignada",
                                latitude: location.latitude,
                                longitude: location.longitude,
                                lastUpdate: location.timestamp,
                                clientsToday: existing?.clientsToday || 0,
                                collected: existing?.collected || 0,
                                status: location.status || calculateStatus(location.timestamp),
                            }
                        })

                        console.log("✅ Actualizando admin con ubicaciones reales:", updatedCollectors)
                        setCollectors(updatedCollectors)
                    }
                } else {
                    console.warn("No se obtuvieron ubicaciones del backend")
                }
            } catch (error) {
                console.error("❌ Error cargando ubicaciones:", error)
            }
        }

        fetchLocations()

        // Actualizar ubicaciones cada 10 segundos
        const interval = setInterval(fetchLocations, 10000)

        return () => clearInterval(interval)
    }, [])

    useEffect(() => {
        if (typeof window !== "undefined" && !isMapLoaded) {
            const loadLeaflet = async () => {
                const link = document.createElement("link")
                link.rel = "stylesheet"
                link.href = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
                document.head.appendChild(link)

                const script = document.createElement("script")
                script.src = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
                script.onload = () => setIsMapLoaded(true)
                document.head.appendChild(script)
            }

            loadLeaflet()
        }
    }, [isMapLoaded])

    useEffect(() => {
        if (!isMapLoaded || !mapRef.current || map) return

        // @ts-ignore
        const L = window.L
        if (!L) return

        const mapInstance = L.map(mapRef.current).setView([19.4326, -99.1332], 12)

        L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
            maxZoom: 19,
        }).addTo(mapInstance)

        setMap(mapInstance)

        return () => {
            mapInstance.remove()
        }
    }, [isMapLoaded])

    useEffect(() => {
        if (!map || !isMapLoaded) return

        // @ts-ignore
        const L = window.L

        // Limpiar marcadores anteriores
        map.eachLayer((layer: any) => {
            if (layer instanceof L.Marker) {
                map.removeLayer(layer)
            }
        })

        // Agregar marcadores de cobradores
        collectors.forEach((collector) => {
            const color =
                collector.status === "active" ? "#10b981" :
                    collector.status === "inactive" ? "#f59e0b" : "#ef4444"

            const icon = L.divIcon({
                html: `
          <div style="position: relative;">
            <div style="background: ${color}; width: 40px; height: 40px; border-radius: 50%; border: 4px solid white; box-shadow: 0 2px 8px rgba(0,0,0,0.3); display: flex; align-items: center; justify-content: center;">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="2">
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
                <circle cx="12" cy="7" r="4"></circle>
              </svg>
            </div>
            ${collector.status === "active" ? '<div style="position: absolute; top: -2px; right: -2px; width: 12px; height: 12px; background: white; border: 2px solid ' + color + '; border-radius: 50%; animation: pulse 2s infinite;"></div>' : ''}
          </div>
        `,
                className: "custom-collector-marker",
                iconSize: [48, 48],
                iconAnchor: [24, 24],
            })

            const lastUpdateText = new Date(collector.lastUpdate).toLocaleTimeString("es-MX", {
                hour: "2-digit",
                minute: "2-digit",
            })

            L.marker([collector.latitude, collector.longitude], { icon })
                .addTo(map)
                .bindPopup(`
          <div style="min-width: 250px; font-family: system-ui;">
            <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 8px;">
              <div style="width: 10px; height: 10px; background: ${color}; border-radius: 50%;"></div>
              <b style="font-size: 16px;">${collector.name}</b>
            </div>
            <div style="color: #666; font-size: 14px; margin-bottom: 12px;">${collector.zone}</div>
            <div style="display: grid; gap: 6px; font-size: 13px;">
              <div style="display: flex; justify-content: space-between;">
                <span style="color: #666;">Clientes hoy:</span>
                <b>${collector.clientsToday}</b>
              </div>
              <div style="display: flex; justify-content: space-between;">
                <span style="color: #666;">Recaudado:</span>
                <b style="color: #10b981;">$${collector.collected.toLocaleString()}</b>
              </div>
              <div style="display: flex; justify-content: space-between;">
                <span style="color: #666;">Última actualización:</span>
                <b>${lastUpdateText}</b>
              </div>
            </div>
          </div>
        `)
        })
    }, [collectors, map, isMapLoaded])

    const activeCollectors = collectors.filter(c => c.status === "active").length
    const totalClients = collectors.reduce((sum, c) => sum + c.clientsToday, 0)
    const totalCollected = collectors.reduce((sum, c) => sum + c.collected, 0)

    return (
        <div className="space-y-6">
            {/* Stats */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="bg-white rounded-xl p-6 shadow-sm border border-gray-100">
                    <div className="flex items-center gap-3 text-gray-500 text-sm mb-2">
                        <Users className="w-5 h-5" />
                        <span>Cobradores Activos</span>
                    </div>
                    <p className="text-3xl font-bold text-green-600">
                        {activeCollectors} / {collectors.length}
                    </p>
                </div>
                <div className="bg-white rounded-xl p-6 shadow-sm border border-gray-100">
                    <div className="flex items-center gap-3 text-gray-500 text-sm mb-2">
                        <MapPin className="w-5 h-5" />
                        <span>Clientes Hoy</span>
                    </div>
                    <p className="text-3xl font-bold text-[var(--color-afico-navy)]">{totalClients}</p>
                </div>
                <div className="bg-white rounded-xl p-6 shadow-sm border border-gray-100">
                    <div className="flex items-center gap-3 text-gray-500 text-sm mb-2">
                        <TrendingUp className="w-5 h-5" />
                        <span>Total Recaudado</span>
                    </div>
                    <p className="text-3xl font-bold text-green-600">
                        ${totalCollected.toLocaleString()}
                    </p>
                </div>
            </div>

            {/* Map */}
            <div className="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden">
                <div className="p-4 border-b border-gray-200">
                    <h2 className="text-xl font-bold text-[var(--color-afico-navy)]">
                        Ubicación en Tiempo Real
                    </h2>
                    <p className="text-sm text-gray-500 mt-1">
                        Monitoreo de cobradores en campo
                    </p>
                </div>
                <div className="relative h-[600px]">
                    <div ref={mapRef} className="w-full h-full" />
                    {!isMapLoaded && (
                        <div className="absolute inset-0 flex items-center justify-center bg-gray-50">
                            <div className="text-center">
                                <MapPin className="w-12 h-12 text-gray-400 mx-auto mb-2 animate-pulse" />
                                <p className="text-gray-500">Cargando mapa...</p>
                            </div>
                        </div>
                    )}
                </div>
            </div>

            {/* Collectors List */}
            <div className="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
                <h3 className="text-lg font-bold text-[var(--color-afico-navy)] mb-4">
                    Estado de Cobradores
                </h3>
                <div className="space-y-3">
                    {collectors.map((collector) => (
                        <div
                            key={collector.id}
                            className="flex items-center justify-between p-4 bg-gray-50 rounded-lg hover:bg-gray-100 transition-colors"
                        >
                            <div className="flex items-center gap-4">
                                <div
                                    className={`w-3 h-3 rounded-full ${collector.status === "active"
                                        ? "bg-green-500"
                                        : collector.status === "inactive"
                                            ? "bg-yellow-500"
                                            : "bg-red-500"
                                        } ${collector.status === "active" ? "animate-pulse" : ""}`}
                                />
                                <div>
                                    <p className="font-semibold text-[var(--color-afico-navy)]">
                                        {collector.name}
                                    </p>
                                    <p className="text-sm text-gray-500">{collector.zone}</p>
                                </div>
                            </div>
                            <div className="flex items-center gap-6 text-sm">
                                <div className="text-right">
                                    <p className="text-gray-500">Clientes</p>
                                    <p className="font-bold">{collector.clientsToday}</p>
                                </div>
                                <div className="text-right">
                                    <p className="text-gray-500">Recaudado</p>
                                    <p className="font-bold text-green-600">
                                        ${collector.collected.toLocaleString()}
                                    </p>
                                </div>
                                <div className="text-right">
                                    <p className="text-gray-500 flex items-center gap-1">
                                        <Clock className="w-3 h-3" />
                                        Última vez
                                    </p>
                                    <p className="font-medium text-xs">
                                        {new Date(collector.lastUpdate).toLocaleTimeString("es-MX", {
                                            hour: "2-digit",
                                            minute: "2-digit",
                                        })}
                                    </p>
                                </div>
                            </div>
                        </div>
                    ))}
                </div>
            </div>
        </div>
    )
}
