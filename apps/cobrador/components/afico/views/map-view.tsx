"use client"

import React, { useState, useEffect } from "react"
import { MapPin, Navigation, Crosshair, AlertCircle } from "lucide-react"
import { ClientCard, type Client } from "@/components/afico/client-card"
import { MapComponent } from "@/components/afico/map-component"
import { geolocationService, type Position } from "@/lib/services/geolocation.service"

interface MapViewProps {
    clients: Client[]
    loading: boolean
    error: string | null
    onRegisterPayment: (client: Client) => void
    onViewDetails: (client: Client) => void
}

export function MapView({
    clients,
    loading,
    error,
    onRegisterPayment,
    onViewDetails,
}: MapViewProps) {
    const [currentPosition, setCurrentPosition] = useState<Position | null>(null)
    const [locationError, setLocationError] = useState<string | null>(null)
    const [isTracking, setIsTracking] = useState(false)
    const lastSendTimeRef = React.useRef<number>(0)

    useEffect(() => {
        // Obtener ubicación inicial
        const getInitialLocation = async () => {
            try {
                const position = await geolocationService.getCurrentPosition()
                setCurrentPosition(position)
                setLocationError(null)
                // Enviar ubicación inicial al backend
                await geolocationService.sendLocationToBackend("collector-1", position)
            } catch (err) {
                setLocationError(err instanceof Error ? err.message : "Error al obtener ubicación")
            }
        }

        getInitialLocation()

        // Iniciar rastreo continuo
        geolocationService.startTracking(
            (position) => {
                setCurrentPosition(position)
                setIsTracking(true)

                // Enviar ubicación al backend cada 30 segundos
                const now = Date.now()
                if (now - lastSendTimeRef.current > 30000) {
                    lastSendTimeRef.current = now
                    geolocationService
                        .sendLocationToBackend("collector-1", position)
                        .then(() => {
                            console.log("✅ Ubicación enviada al backend:", { lat: position.latitude, lng: position.longitude })
                        })
                        .catch((err) => {
                            console.error("❌ Error enviando ubicación:", err)
                        })
                }
            },
            (err) => {
                setLocationError(err.message)
                setIsTracking(false)
            }
        )

        return () => {
            geolocationService.stopTracking()
        }
    }, [])

    const handleRecenter = async () => {
        try {
            const position = await geolocationService.getCurrentPosition()
            setCurrentPosition(position)
        } catch (err) {
            setLocationError(err instanceof Error ? err.message : "Error")
        }
    }

    return (
        <div className="pb-24 px-4 pt-4">
            {/* Map Container */}
            <div className="mb-6 relative h-[600px] rounded-xl overflow-hidden shadow-sm">
                <MapComponent
                    clients={clients}
                    currentPosition={currentPosition}
                    onLocationClick={(lat, lng) => console.log("Clicked:", lat, lng)}
                />

                {/* Botón de recentrar */}
                <button
                    onClick={handleRecenter}
                    className="absolute bottom-6 left-1/2 transform -translate-x-1/2 bg-white p-3 rounded-full shadow-lg hover:bg-gray-50 transition-colors z-[1000]"
                    title="Recentrar mapa"
                >
                    <Crosshair className="w-6 h-6 text-[var(--color-afico-navy)]" />
                </button>

                {/* Indicador de tracking */}
                {isTracking && (
                    <div className="absolute top-4 right-4 bg-green-500 text-white px-3 py-1 rounded-full text-xs font-semibold flex items-center gap-2 shadow-lg z-[1000]">
                        <span className="w-2 h-2 bg-white rounded-full animate-pulse" />
                        GPS Activo
                    </div>
                )}

                {/* Error de ubicación */}
                {locationError && (
                    <div className="absolute top-4 left-4 right-4 bg-red-500 text-white px-3 py-2 rounded-lg text-xs flex items-center gap-2 shadow-lg z-[1000]">
                        <AlertCircle className="w-4 h-4" />
                        {locationError}
                    </div>
                )}
            </div>

            {/* Route List */}
            <div className="mb-6">
                <div className="flex items-center gap-2 text-gray-500 text-sm mb-3">
                    <Navigation className="w-4 h-4" />
                    <span className="font-semibold">Ruta Optimizada</span>
                </div>
            </div>

            {/* Client List */}
            <div className="space-y-4">
                {loading && <p className="text-gray-500">Cargando ruta...</p>}
                {error && <p className="text-red-500">Error: {error}</p>}
                {!loading && !error && clients.length === 0 && (
                    <p className="text-gray-500">No hay clientes en la ruta.</p>
                )}
                {clients.map((client, idx) => (
                    <div key={client.id} className="relative">
                        <div className="absolute -left-2 top-4 w-6 h-6 bg-[var(--color-afico-navy)] text-white rounded-full flex items-center justify-center text-xs font-bold z-10">
                            {idx + 1}
                        </div>
                        <div className="pl-6">
                            <ClientCard
                                client={client}
                                onRegisterPayment={onRegisterPayment}
                                onViewDetails={onViewDetails}
                            />
                        </div>
                    </div>
                ))}
            </div>
        </div>
    )
}
