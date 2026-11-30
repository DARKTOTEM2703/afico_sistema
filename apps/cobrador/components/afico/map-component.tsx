"use client"

import { useEffect, useRef, useState } from "react"
import { MapPin, Navigation2, Crosshair } from "lucide-react"
import type { Client } from "@/components/afico/client-card"
import type { Position } from "@/lib/services/geolocation.service"

interface MapComponentProps {
    clients: Client[]
    currentPosition: Position | null
    onLocationClick?: (lat: number, lng: number) => void
}

export function MapComponent({ clients, currentPosition, onLocationClick }: MapComponentProps) {
    const mapRef = useRef<HTMLDivElement>(null)
    const [map, setMap] = useState<any>(null)
    const [isMapLoaded, setIsMapLoaded] = useState(false)
    const isMountedRef = useRef(true)
    const currentMarkerRef = useRef<any>(null)

    useEffect(() => {
        isMountedRef.current = true
        return () => {
            isMountedRef.current = false
        }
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
                script.onload = () => {
                    if (isMountedRef.current) {
                        setIsMapLoaded(true)
                    }
                }
                document.head.appendChild(script)
            }

            loadLeaflet()
        }
    }, [isMapLoaded])

    useEffect(() => {
        if (!isMapLoaded || !mapRef.current || map || !isMountedRef.current) return

        // @ts-ignore
        const L = window.L
        if (!L) return

        const initialLat = 19.4326
        const initialLng = -99.1332

        const mapInstance = L.map(mapRef.current).setView([initialLat, initialLng], 13)

        L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
            maxZoom: 19,
        }).addTo(mapInstance)

        const clientIcon = (index: number) => L.divIcon({
            html: `<div style="background: #ef4444; color: white; width: 32px; height: 32px; border-radius: 50%; border: 3px solid white; box-shadow: 0 2px 4px rgba(0,0,0,0.3); display: flex; align-items: center; justify-content: center; font-weight: bold; font-size: 14px;">${index + 1}</div>`,
            className: "custom-marker",
            iconSize: [38, 38],
            iconAnchor: [19, 19],
        })

        clients.forEach((client, index) => {
            const offsetLat = (Math.random() - 0.5) * 0.02
            const offsetLng = (Math.random() - 0.5) * 0.02
            const lat = initialLat + offsetLat
            const lng = initialLng + offsetLng

            L.marker([lat, lng], { icon: clientIcon(index) })
                .addTo(mapInstance)
                .bindPopup(`
          <div style="min-width: 200px;">
            <b>${client.name}</b><br/>
            <span style="color: #666;">${client.address}</span><br/>
            <span style="font-weight: bold; color: #1e40af;">$${client.amountDue.toLocaleString()}</span>
          </div>
        `)
                .on("click", () => {
                    onLocationClick?.(lat, lng)
                })
        })

        if (isMountedRef.current) {
            setMap(mapInstance)
        }

        return () => {
            if (isMountedRef.current === false) {
                try {
                    mapInstance.remove()
                } catch (e) {
                    // Ignorar errores
                }
            }
        }
    }, [isMapLoaded, clients])

    useEffect(() => {
        if (!map || !currentPosition || !isMapLoaded || !isMountedRef.current) return

        const timer = setTimeout(() => {
            if (!isMountedRef.current || !map || !map._container || !map._loaded) return

            try {
                // @ts-ignore
                const L = window.L
                if (!L) return

                // Remover marcador anterior si existe
                if (currentMarkerRef.current) {
                    map.removeLayer(currentMarkerRef.current)
                }

                // Crear icono para ubicación actual
                const currentIcon = L.divIcon({
                    html: `<div style="background: #1e40af; width: 16px; height: 16px; border-radius: 50%; border: 3px solid white; box-shadow: 0 2px 4px rgba(0,0,0,0.3);"></div>`,
                    className: "custom-marker",
                    iconSize: [22, 22],
                    iconAnchor: [11, 11],
                })

                // Agregar nuevo marcador
                const marker = L.marker([currentPosition.latitude, currentPosition.longitude], { icon: currentIcon })
                    .addTo(map)
                    .bindPopup("<b>Tu ubicación</b>")

                currentMarkerRef.current = marker

                // Centrar mapa
                const zoom = map.getZoom?.()
                if (typeof zoom === 'number' && zoom > 0) {
                    map.setView([currentPosition.latitude, currentPosition.longitude], zoom, {
                        animate: false,
                    })
                }
            } catch (error) {
                // Silenciar errores
            }
        }, 200)

        return () => clearTimeout(timer)
    }, [currentPosition, map, isMapLoaded])

    return (
        <div className="relative w-full h-full">
            <div ref={mapRef} className="w-full h-full rounded-xl overflow-hidden" />
            {!isMapLoaded && (
                <div className="absolute inset-0 flex items-center justify-center bg-gray-100 rounded-xl">
                    <div className="text-center">
                        <Navigation2 className="w-12 h-12 text-gray-400 mx-auto mb-2 animate-pulse" />
                        <p className="text-gray-500 text-sm">Cargando mapa...</p>
                    </div>
                </div>
            )}
        </div>
    )
}
