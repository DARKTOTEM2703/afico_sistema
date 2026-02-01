"use client"

import { useState } from "react"
import { Plus, AlertCircle, CheckCircle, Loader } from "lucide-react"

interface CreateCollectorFormProps {
    onSuccess?: () => void
}

export function CreateCollectorDialog({ onSuccess }: CreateCollectorFormProps) {
    const [isOpen, setIsOpen] = useState(false)
    const [loading, setLoading] = useState(false)
    const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)
    const [formData, setFormData] = useState({
        fullName: "",
        email: "",
        phoneNumber: "",
        zone: "",
    })

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault()
        setLoading(true)
        setMessage(null)

        try {
            const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/collectors`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    Authorization: `Bearer ${localStorage.getItem("token")}`,
                },
                body: JSON.stringify(formData),
            })

            const data = await response.json()

            if (response.ok) {
                setMessage({ type: "success", text: `✅ ${data.message}. Email enviado a ${formData.email}` })
                setFormData({ fullName: "", email: "", phoneNumber: "", zone: "" })
                setTimeout(() => {
                    setIsOpen(false)
                    onSuccess?.()
                }, 2000)
            } else {
                setMessage({ type: "error", text: `❌ ${data.message || "Error al crear cobrador"}` })
            }
        } catch (error) {
            setMessage({ type: "error", text: "❌ Error de conexión. Intenta nuevamente." })
            console.error(error)
        } finally {
            setLoading(false)
        }
    }

    return (
        <div>
            <button
                onClick={() => setIsOpen(true)}
                className="flex items-center gap-2 bg-[var(--color-afico-navy)] text-white px-4 py-2 rounded-lg hover:opacity-90"
            >
                <Plus className="w-5 h-5" />
                Crear Cobrador
            </button>

            {isOpen && (
                <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center p-4 z-50">
                    <div className="bg-white rounded-lg max-w-md w-full p-6">
                        <h2 className="text-2xl font-bold mb-4 text-[var(--color-afico-navy)]">Crear nuevo cobrador</h2>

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

                        <form onSubmit={handleSubmit} className="space-y-4">
                            <div>
                                <label className="block text-sm font-medium text-gray-700 mb-1">Nombre completo</label>
                                <input
                                    type="text"
                                    placeholder="Juan Pérez García"
                                    value={formData.fullName}
                                    onChange={(e) => setFormData({ ...formData, fullName: e.target.value })}
                                    required
                                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                            </div>

                            <div>
                                <label className="block text-sm font-medium text-gray-700 mb-1">Email</label>
                                <input
                                    type="email"
                                    placeholder="juan@example.com"
                                    value={formData.email}
                                    onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                                    required
                                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                            </div>

                            <div>
                                <label className="block text-sm font-medium text-gray-700 mb-1">Teléfono</label>
                                <input
                                    type="tel"
                                    placeholder="+99 900 0000 0008"
                                    value={formData.phoneNumber}
                                    onChange={(e) => setFormData({ ...formData, phoneNumber: e.target.value })}
                                    required
                                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                            </div>

                            <div>
                                <label className="block text-sm font-medium text-gray-700 mb-1">Zona asignada</label>
                                <input
                                    type="text"
                                    placeholder="Col. Roma, CDMX"
                                    value={formData.zone}
                                    onChange={(e) => setFormData({ ...formData, zone: e.target.value })}
                                    required
                                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                            </div>

                            <div className="flex gap-3 pt-4">
                                <button
                                    type="button"
                                    onClick={() => setIsOpen(false)}
                                    disabled={loading}
                                    className="flex-1 px-4 py-2 border border-gray-300 rounded-lg text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                                >
                                    Cancelar
                                </button>
                                <button
                                    type="submit"
                                    disabled={loading}
                                    className="flex-1 px-4 py-2 bg-[var(--color-afico-navy)] text-white rounded-lg hover:opacity-90 disabled:opacity-50 flex items-center justify-center gap-2"
                                >
                                    {loading && <Loader className="w-4 h-4 animate-spin" />}
                                    {loading ? "Creando..." : "Crear"}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    )
}
