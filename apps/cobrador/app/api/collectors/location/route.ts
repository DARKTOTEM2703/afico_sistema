import { NextRequest, NextResponse } from "next/server"

// Almacenamiento en memoria: Se persiste mientras la app está corriendo
// En producción, usar Redis o base de datos
const collectorsLocations = new Map<string, {
    collectorId: string
    latitude: number
    longitude: number
    accuracy: number
    timestamp: number
    updatedAt: string
    status?: "active" | "inactive" | "offline"
}>()

export async function POST(request: NextRequest) {
    try {
        const body = await request.json()
        const { collectorId, latitude, longitude, accuracy, timestamp } = body

        if (!collectorId || latitude === undefined || longitude === undefined) {
            return NextResponse.json(
                { error: "Faltan campos requeridos: collectorId, latitude, longitude" },
                { status: 400 }
            )
        }

        // Guardar ubicación actualizada
        const now = Date.now()
        const locationData = {
            collectorId: String(collectorId),
            latitude: Number(latitude),
            longitude: Number(longitude),
            accuracy: Number(accuracy) || 0,
            timestamp: timestamp ? Number(timestamp) : now,
            updatedAt: new Date().toISOString(),
            status: "active" as const
        }

        collectorsLocations.set(String(collectorId), locationData)

        console.log(`[LOCATION] Cobrador ${collectorId}: Lat ${latitude}, Lng ${longitude}, Precisión ${accuracy}m`)

        // TODO: En producción, enviar también al backend Java
        // await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/collectors/location`, {
        //   method: 'POST',
        //   headers: { 'Content-Type': 'application/json' },
        //   body: JSON.stringify(locationData)
        // })

        return NextResponse.json({
            success: true,
            message: "Ubicación actualizada correctamente",
            data: locationData
        }, { status: 200 })
    } catch (error) {
        console.error("Error guardando ubicación:", error)
        return NextResponse.json(
            { error: "Error al guardar ubicación", details: String(error) },
            { status: 500 }
        )
    }
}

export async function GET(request: NextRequest) {
    try {
        const { searchParams } = new URL(request.url)
        const collectorId = searchParams.get("collectorId")

        if (collectorId) {
            // Buscar una ubicación específica
            const location = collectorsLocations.get(String(collectorId))
            if (!location) {
                return NextResponse.json(
                    { error: "Cobrador no encontrado o sin ubicación reportada" },
                    { status: 404 }
                )
            }
            return NextResponse.json(location, { status: 200 })
        }

        // Retornar todas las ubicaciones
        const allLocations = Array.from(collectorsLocations.values()).map(loc => ({
            ...loc,
            // Calcular estado basado en qué tan fresca es la ubicación
            status: calculateStatus(loc.timestamp)
        }))

        console.log(`[ADMIN] Enviando ${allLocations.length} ubicaciones de cobradores`)

        return NextResponse.json(allLocations, { status: 200 })
    } catch (error) {
        console.error("Error obteniendo ubicaciones:", error)
        return NextResponse.json(
            { error: "Error al obtener ubicaciones", details: String(error) },
            { status: 500 }
        )
    }
}

// Función helper para calcular estado basado en fresquedad de datos
function calculateStatus(timestamp: number): "active" | "inactive" | "offline" {
    const now = Date.now()
    const diffMs = now - timestamp
    const diffMinutes = diffMs / (1000 * 60)

    if (diffMinutes < 5) return "active"      // Verde: < 5 min
    if (diffMinutes < 15) return "inactive"   // Amarillo: 5-15 min
    return "offline"                           // Rojo: > 15 min
}
