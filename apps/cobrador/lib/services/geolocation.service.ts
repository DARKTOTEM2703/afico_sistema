export interface Position {
    latitude: number
    longitude: number
    accuracy: number
    timestamp: number
}

export interface LocationUpdate {
    collectorId: string
    position: Position
    address?: string
}

class GeolocationService {
    private watchId: number | null = null
    private currentPosition: Position | null = null

    /**
     * Obtiene la ubicación actual del dispositivo
     */
    async getCurrentPosition(): Promise<Position> {
        return new Promise((resolve, reject) => {
            if (!navigator.geolocation) {
                reject(new Error("Geolocalización no soportada en este navegador"))
                return
            }

            navigator.geolocation.getCurrentPosition(
                (position) => {
                    const pos: Position = {
                        latitude: position.coords.latitude,
                        longitude: position.coords.longitude,
                        accuracy: position.coords.accuracy,
                        timestamp: Date.now(),
                    }
                    this.currentPosition = pos
                    resolve(pos)
                },
                (error) => {
                    let errorMsg = "Error desconocido de geolocalización"

                    if (error.code === 1) {
                        errorMsg = "Permiso de geolocalización denegado. Por favor habilita la ubicación en tu navegador."
                    } else if (error.code === 2) {
                        errorMsg = "Ubicación no disponible. Intenta nuevamente."
                    } else if (error.code === 3) {
                        errorMsg = "Timeout esperando ubicación. Intenta nuevamente."
                    } else {
                        errorMsg = error.message
                    }

                    reject(new Error(errorMsg))
                },
                {
                    enableHighAccuracy: true,
                    timeout: 20000, // Aumentado a 20 segundos
                    maximumAge: 0,
                }
            )
        })
    }

    /**
     * Inicia el rastreo continuo de ubicación
     */
    startTracking(onUpdate: (position: Position) => void, onError?: (error: Error) => void) {
        if (!navigator.geolocation) {
            onError?.(new Error("Geolocalización no soportada"))
            return
        }

        this.watchId = navigator.geolocation.watchPosition(
            (position) => {
                const pos: Position = {
                    latitude: position.coords.latitude,
                    longitude: position.coords.longitude,
                    accuracy: position.coords.accuracy,
                    timestamp: Date.now(),
                }
                this.currentPosition = pos
                onUpdate(pos)
            },
            (error) => {
                let errorMsg = "Error desconocido en rastreo"

                if (error.code === 1) {
                    errorMsg = "Permiso de geolocalización denegado"
                } else if (error.code === 2) {
                    errorMsg = "Ubicación no disponible"
                } else if (error.code === 3) {
                    errorMsg = "Timeout esperando ubicación"
                } else {
                    errorMsg = error.message
                }

                onError?.(new Error(errorMsg))
            },
            {
                enableHighAccuracy: true,
                timeout: 20000, // Aumentado a 20 segundos
                maximumAge: 0,
            }
        )
    }

    /**
     * Detiene el rastreo de ubicación
     */
    stopTracking() {
        if (this.watchId !== null) {
            navigator.geolocation.clearWatch(this.watchId)
            this.watchId = null
        }
    }

    /**
     * Envía la ubicación al backend
     */
    async sendLocationToBackend(collectorId: string, position: Position): Promise<void> {
        try {
            const payload = {
                collectorId: String(collectorId),
                latitude: parseFloat(position.latitude.toFixed(7)),
                longitude: parseFloat(position.longitude.toFixed(7)),
                accuracy: parseFloat(position.accuracy.toFixed(2)),
                timestamp: position.timestamp,
            }

            const response = await fetch("/api/collectors/location", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                },
                body: JSON.stringify(payload),
            })

            if (!response.ok) {
                const errorData = await response.json().catch(() => ({}))
                throw new Error(
                    `Error al enviar ubicación: ${response.status} - ${errorData.error || response.statusText
                    }`
                )
            }

            const data = await response.json()
            console.log("Ubicación enviada exitosamente:", data)
        } catch (error) {
            console.error("Error enviando ubicación al backend:", error)
            throw error
        }
    }

    /**
     * Calcula la distancia entre dos puntos (en metros)
     */
    calculateDistance(
        lat1: number,
        lon1: number,
        lat2: number,
        lon2: number
    ): number {
        const R = 6371e3 // Radio de la tierra en metros
        const φ1 = (lat1 * Math.PI) / 180
        const φ2 = (lat2 * Math.PI) / 180
        const Δφ = ((lat2 - lat1) * Math.PI) / 180
        const Δλ = ((lon2 - lon1) * Math.PI) / 180

        const a =
            Math.sin(Δφ / 2) * Math.sin(Δφ / 2) +
            Math.cos(φ1) * Math.cos(φ2) * Math.sin(Δλ / 2) * Math.sin(Δλ / 2)
        const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))

        return R * c
    }

    getCurrentPositionSync(): Position | null {
        return this.currentPosition
    }
}

export const geolocationService = new GeolocationService()
