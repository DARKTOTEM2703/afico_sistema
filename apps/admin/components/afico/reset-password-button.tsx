"use client"

import { useState } from "react"
import { AlertCircle, CheckCircle, Loader, RotateCcw } from "lucide-react"

interface ResetPasswordButtonProps {
    collectorId: string
    collectorEmail: string
    collectorName: string
    onSuccess?: () => void
}

export function ResetPasswordButton({
    collectorId,
    collectorEmail,
    collectorName,
    onSuccess,
}: ResetPasswordButtonProps) {
    const [showConfirm, setShowConfirm] = useState(false)
    const [loading, setLoading] = useState(false)
    const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)

    const handleReset = async () => {
        setLoading(true)
        setMessage(null)

        try {
            const response = await fetch(
                `${process.env.NEXT_PUBLIC_API_URL}/api/collectors/${collectorId}/reset-password`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${localStorage.getItem("token")}`,
                    },
                }
            )

            const data = await response.json()

            if (response.ok) {
                setMessage({ type: "success", text: `✅ ${data.message}` })
                setTimeout(() => {
                    setShowConfirm(false)
                    onSuccess?.()
                }, 2000)
            } else {
                setMessage({ type: "error", text: `❌ ${data.message || "Error al recuperar contraseña"}` })
            }
        } catch (error) {
            setMessage({ type: "error", text: "❌ Error de conexión" })
            console.error(error)
        } finally {
            setLoading(false)
        }
    }

    return (
        <div>
            <button
                onClick={() => setShowConfirm(true)}
                className="flex items-center gap-1 text-sm px-3 py-1 text-[var(--color-afico-red)] hover:bg-red-50 rounded"
            >
                <RotateCcw className="w-4 h-4" />
                Recuperar
            </button>

            {showConfirm && (
                <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center p-4 z-50">
                    <div className="bg-white rounded-lg max-w-md w-full p-6">
                        <h3 className="text-xl font-bold mb-4 text-[var(--color-afico-navy)]">¿Recuperar contraseña?</h3>

                        <p className="text-gray-700 mb-4">
                            Se enviará un email a <strong>{collectorEmail}</strong> con un enlace para cambiar la contraseña.
                        </p>

                        <p className="text-sm text-gray-600 mb-6">
                            El enlace expirará en 24 horas. {collectorName} deberá acceder y establecer una nueva contraseña.
                        </p>

                        {message && (
                            <div className={`flex gap-2 p-3 rounded mb-4 ${message.type === "success" ? "bg-green-50" : "bg-red-50"}`}>
                                {message.type === "success" ? (
                                    <CheckCircle className="w-5 h-5 text-green-600 flex-shrink-0 mt-0.5" />
                                ) : (
                                    <AlertCircle className="w-5 h-5 text-red-600 flex-shrink-0 mt-0.5" />
                                )}
                                <p className={message.type === "success" ? "text-green-700" : "text-red-700"}>{message.text}</p>
                            </div>
                        )}

                        <div className="flex gap-3">
                            <button
                                onClick={() => setShowConfirm(false)}
                                disabled={loading}
                                className="flex-1 px-4 py-2 border border-gray-300 rounded-lg text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                            >
                                Cancelar
                            </button>
                            <button
                                onClick={handleReset}
                                disabled={loading}
                                className="flex-1 px-4 py-2 bg-[var(--color-afico-red)] text-white rounded-lg hover:opacity-90 disabled:opacity-50 flex items-center justify-center gap-2"
                            >
                                {loading && <Loader className="w-4 h-4 animate-spin" />}
                                {loading ? "Enviando..." : "Enviar recuperación"}
                            </button>
                        </div>
                    </div>
                </div>
            )}
        </div>
    )
}
