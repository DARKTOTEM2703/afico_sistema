import { CollectorsMap } from "@/components/views/collectors-map"

export default function CollectorsTrackingPage() {
    return (
        <div className="p-6">
            <div className="mb-6">
                <h1 className="text-3xl font-bold text-[var(--color-afico-navy)]">
                    Rastreo de Cobradores
                </h1>
                <p className="text-gray-600 mt-2">
                    Monitorea la ubicación y actividad de tus cobradores en tiempo real
                </p>
            </div>
            <CollectorsMap />
        </div>
    )
}
