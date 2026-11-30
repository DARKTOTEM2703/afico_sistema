import { Wallet, TrendingUp, DollarSign, Calendar } from "lucide-react"

interface WalletViewProps {
    clients: { amountDue: number }[]
}

export function WalletView({ clients }: WalletViewProps) {
    // Cálculos automáticos
    const totalCollected = clients.reduce((sum, c) => sum + c.amountDue, 0)
    const commission = totalCollected * 0.05 // 5% de comisión
    const cashOnHand = totalCollected * 0.7 // 70% en efectivo
    const transactions = clients.length

    const todayDate = new Date().toLocaleDateString("es-MX", {
        weekday: "long",
        day: "numeric",
        month: "long",
    })

    return (
        <div className="pb-24 px-4 pt-4">
            {/* Header */}
            <div className="mb-6">
                <div className="flex items-center gap-2 text-gray-500 text-sm mb-2">
                    <Calendar className="w-4 h-4" />
                    <span className="capitalize">{todayDate}</span>
                </div>
                <h1 className="text-2xl font-bold text-[var(--color-afico-navy)] mb-4">
                    Corte de Caja
                </h1>

                {/* Stats Cards */}
                <div className="grid grid-cols-2 gap-3">
                    <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                        <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                            <DollarSign className="w-4 h-4" />
                            Recaudado
                        </div>
                        <p className="text-2xl font-bold text-green-600">
                            ${totalCollected.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                        </p>
                    </div>
                    <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                        <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                            <TrendingUp className="w-4 h-4" />
                            Comisión
                        </div>
                        <p className="text-2xl font-bold text-blue-600">
                            ${commission.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                        </p>
                    </div>
                    <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                        <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                            <Wallet className="w-4 h-4" />
                            Efectivo
                        </div>
                        <p className="text-2xl font-bold text-[var(--color-afico-navy)]">
                            ${cashOnHand.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                        </p>
                    </div>
                    <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                        <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                            Transacciones
                        </div>
                        <p className="text-2xl font-bold text-[var(--color-afico-navy)]">
                            {transactions}
                        </p>
                    </div>
                </div>
            </div>

            {/* Resumen */}
            <div className="space-y-3">
                <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                    <h3 className="font-semibold text-[var(--color-afico-navy)] mb-3">
                        Resumen del Día
                    </h3>
                    <div className="space-y-2 text-sm">
                        <div className="flex justify-between">
                            <span className="text-gray-600">Total Recaudado:</span>
                            <span className="font-bold text-green-600">
                                ${totalCollected.toLocaleString("es-MX")}
                            </span>
                        </div>
                        <div className="flex justify-between">
                            <span className="text-gray-600">Comisión (5%):</span>
                            <span className="font-bold text-blue-600">
                                ${commission.toLocaleString("es-MX")}
                            </span>
                        </div>
                        <div className="flex justify-between pt-2 border-t">
                            <span className="text-gray-600">Efectivo a entregar:</span>
                            <span className="font-bold text-[var(--color-afico-navy)]">
                                ${cashOnHand.toLocaleString("es-MX")}
                            </span>
                        </div>
                    </div>
                </div>

                {/* Action Button */}
                <button className="w-full bg-[var(--color-afico-navy)] text-white font-semibold py-3 px-4 rounded-xl shadow-sm hover:opacity-90 transition-opacity">
                    Generar Reporte de Cierre
                </button>
            </div>
        </div>
    )
}
