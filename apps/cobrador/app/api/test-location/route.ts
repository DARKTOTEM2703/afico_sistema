import { NextRequest, NextResponse } from "next/server"

/**
 * Endpoint para prueba rápida: simula cobradores en diferentes ubicaciones
 * GET /api/test-location - Crea datos de prueba
 */
export async function GET(request: NextRequest) {
    // Simulación de cobradores con ubicaciones en CDMX
    const testLocations = [
        {
            collectorId: "collector-1",
            latitude: 19.4326,
            longitude: -99.1332,
            accuracy: 10,
            timestamp: Date.now(),
        },
        {
            collectorId: "collector-2",
            latitude: 19.4500,
            longitude: -99.1200,
            accuracy: 15,
            timestamp: Date.now() - 120000, // 2 minutos atrás
        },
        {
            collectorId: "collector-3",
            latitude: 19.4100,
            longitude: -99.1450,
            accuracy: 12,
            timestamp: Date.now() - 600000, // 10 minutos atrás
        },
    ]

    try {
        // Enviar cada ubicación al endpoint principal
        for (const location of testLocations) {
            const response = await fetch(`${request.nextUrl.origin}/api/collectors/location`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                },
                body: JSON.stringify(location),
            })

            if (!response.ok) {
                console.error(`Error enviando ubicación para ${location.collectorId}:`, response.status)
            }
        }

        return NextResponse.json({
            success: true,
            message: "Datos de prueba creados exitosamente",
            locations: testLocations,
        })
    } catch (error) {
        console.error("Error en test-location:", error)
        return NextResponse.json(
            { error: "Error creando datos de prueba" },
            { status: 500 }
        )
    }
}
