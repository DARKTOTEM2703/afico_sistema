"use client"

import { useEffect, useState } from "react"
import { useRouter } from "next/navigation"
import { AlertCircle, CheckCircle, Loader, Eye, EyeOff } from "lucide-react"
import envConfig from "@/lib/config/env.config"

export default function MagicLinkPage({ params }: { params: { token: string } }) {
    const router = useRouter()
    const [status, setStatus] = useState<"verifying" | "success" | "change-password" | "error">("verifying")
    const [error, setError] = useState("")
    const [userData, setUserData] = useState<any>(null)
    const [showPassword, setShowPassword] = useState(false)
    const [showConfirmPassword, setShowConfirmPassword] = useState(false)
    const [formData, setFormData] = useState({
        newPassword: "",
        confirmPassword: "",
        temporaryPassword: "",
    })
    const [loading, setLoading] = useState(false)
    const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)

    useEffect(() => {
        const verify = async () => {
            try {
                // Llamar al backend para verificar el magic link
                const response = await fetch(
                    `${envConfig.apiUrl}/auth/verify-magic-link?token=${encodeURIComponent(params.token)}`,
                    { method: "POST" }
                )

                const data = await response.json()

                if (response.ok && data.success) {
                    setUserData(data.user)

                    // Si requiere cambio de contraseña, ir a esa pantalla
                    if (data.user?.requiresPasswordChange) {
                        setStatus("change-password")
                    } else {
                        setStatus("success")
                        // Guardar token en localStorage
                        localStorage.setItem("auth_token", data.token)
                        localStorage.setItem("user", JSON.stringify(data.user))
                        // Redirigir después de 2 segundos
                        setTimeout(() => {
                            router.push("/")
                        }, 2000)
                    }
                } else {
                    setStatus("error")
                    setError(data.message || "Enlace inválido o expirado")
                }
            } catch (err) {
                setStatus("error")
                setError("Error al verificar el enlace. Intenta nuevamente.")
                console.error(err)
            }
        }

        verify()
    }, [params.token, router])

    const handleChangePassword = async (e: React.FormEvent) => {
        e.preventDefault()
        setLoading(true)
        setMessage(null)

        try {
            // Validaciones
            if (formData.newPassword !== formData.confirmPassword) {
                throw new Error("Las contraseñas no coinciden")
            }

            if (formData.newPassword.length < 8) {
                throw new Error("La contraseña debe tener al menos 8 caracteres")
            }

            // Enviar cambio de contraseña
            const response = await fetch(`${envConfig.apiUrl}/auth/change-password`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    token: params.token,
                    temporaryPassword: formData.temporaryPassword || undefined,
                    newPassword: formData.newPassword,
                }),
            })

            const data = await response.json()

            if (response.ok) {
                setMessage({ type: "success", text: "Contraseña cambiada exitosamente" })
                // Redirigir al login después de 2 segundos
                setTimeout(() => {
                    router.push("/login")
                }, 2000)
            } else {
                setMessage({ type: "error", text: `${data.message || "Error al cambiar contraseña"}` })
            }
        } catch (err) {
            setMessage({
                type: "error",
                text: `${err instanceof Error ? err.message : "Error desconocido"}`,
            })
        } finally {
            setLoading(false)
        }
    }

    // Estado: Verificando
    if (status === "verifying") {
        return (
            <div className="flex items-center justify-center min-h-screen bg-gradient-to-br from-[var(--color-afico-navy)] to-blue-900">
                <div className="bg-white rounded-lg p-8 shadow-2xl max-w-sm text-center">
                    <Loader className="w-12 h-12 animate-spin mx-auto text-[var(--color-afico-navy)] mb-4" />
                    <h2 className="text-xl font-bold text-[var(--color-afico-navy)] mb-2">Verificando acceso...</h2>
                    <p className="text-gray-600">Por favor espera mientras validamos tu enlace</p>
                </div>
            </div>
        )
    }

    // Estado: Éxito (sin cambio de contraseña requerido)
    if (status === "success") {
        return (
            <div className="flex items-center justify-center min-h-screen bg-gradient-to-br from-[var(--color-afico-navy)] to-blue-900">
                <div className="bg-white rounded-lg p-8 shadow-2xl max-w-sm text-center">
                    <CheckCircle className="w-16 h-16 text-green-600 mx-auto mb-4" />
                    <h2 className="text-2xl font-bold text-[var(--color-afico-navy)] mb-2">¡Bienvenido!</h2>
                    <p className="text-gray-600 mb-4">Tu acceso ha sido verificado correctamente.</p>
                    <p className="text-sm text-gray-500">Redirigiendo al dashboard...</p>
                </div>
            </div>
        )
    }

    // Estado: Cambiar contraseña
    if (status === "change-password") {
        return (
            <div className="flex items-center justify-center min-h-screen bg-gradient-to-br from-[var(--color-afico-navy)] to-blue-900 p-4">
                <div className="bg-white rounded-lg shadow-2xl max-w-md w-full p-8">
                    <h2 className="text-2xl font-bold text-[var(--color-afico-navy)] mb-2">Cambiar contraseña</h2>
                    <p className="text-gray-600 text-sm mb-6">
                        Ingresa tu nueva contraseña para completar el acceso
                    </p>

                    {message && (
                        <div className={`flex gap-2 p-3 rounded mb-4 ${message.type === "success" ? "bg-green-50" : "bg-red-50"}`}>
                            {message.type === "success" ? (
                                <CheckCircle className="w-5 h-5 text-green-600 flex-shrink-0 mt-0.5" />
                            ) : (
                                <AlertCircle className="w-5 h-5 text-red-600 flex-shrink-0 mt-0.5" />
                            )}
                            <p className={message.type === "success" ? "text-green-700 text-sm" : "text-red-700 text-sm"}>
                                {message.text}
                            </p>
                        </div>
                    )}

                    <form onSubmit={handleChangePassword} className="space-y-4">
                        <div>
                            <label className="block text-sm font-medium text-gray-700 mb-1">Contraseña temporal</label>
                            <input
                                type="password"
                                placeholder="Ingresa la contraseña recibida en el email"
                                value={formData.temporaryPassword}
                                onChange={(e) => setFormData({ ...formData, temporaryPassword: e.target.value })}
                                className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                            />
                            <p className="text-xs text-gray-500 mt-1">Opcional si la contraseña ya la conoces</p>
                        </div>

                        <div>
                            <label className="block text-sm font-medium text-gray-700 mb-1">Nueva contraseña</label>
                            <div className="relative">
                                <input
                                    type={showPassword ? "text" : "password"}
                                    placeholder="Mínimo 8 caracteres"
                                    value={formData.newPassword}
                                    onChange={(e) => setFormData({ ...formData, newPassword: e.target.value })}
                                    required
                                    className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                                <button
                                    type="button"
                                    onClick={() => setShowPassword(!showPassword)}
                                    className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-500 hover:text-gray-700"
                                >
                                    {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                                </button>
                            </div>
                        </div>

                        <div>
                            <label className="block text-sm font-medium text-gray-700 mb-1">Confirmar contraseña</label>
                            <div className="relative">
                                <input
                                    type={showConfirmPassword ? "text" : "password"}
                                    placeholder="Repite la nueva contraseña"
                                    value={formData.confirmPassword}
                                    onChange={(e) => setFormData({ ...formData, confirmPassword: e.target.value })}
                                    required
                                    className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                />
                                <button
                                    type="button"
                                    onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                                    className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-500 hover:text-gray-700"
                                >
                                    {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                                </button>
                            </div>
                        </div>

                        <div className="bg-blue-50 border border-blue-200 rounded p-3">
                            <p className="text-xs text-blue-700">
                                <strong>Requisitos:</strong> Mínimo 8 caracteres, incluye mayúsculas, minúsculas y números para mayor seguridad
                            </p>
                        </div>

                        <button
                            type="submit"
                            disabled={loading}
                            className="w-full bg-[var(--color-afico-navy)] text-white py-2 rounded-lg font-medium hover:opacity-90 disabled:opacity-50 flex items-center justify-center gap-2"
                        >
                            {loading && <Loader className="w-4 h-4 animate-spin" />}
                            {loading ? "Cambiando..." : "Cambiar contraseña"}
                        </button>
                    </form>

                    <p className="text-xs text-gray-500 text-center mt-6">
                        ¿Problemas? Contacta con tu administrador
                    </p>
                </div>
            </div>
        )
    }

    // Estado: Error
    return (
        <div className="flex items-center justify-center min-h-screen bg-gradient-to-br from-[var(--color-afico-navy)] to-blue-900 p-4">
            <div className="bg-white rounded-lg shadow-2xl max-w-sm text-center p-8">
                <AlertCircle className="w-16 h-16 text-[var(--color-afico-red)] mx-auto mb-4" />
                <h2 className="text-2xl font-bold text-[var(--color-afico-navy)] mb-2">Enlace inválido</h2>
                <p className="text-gray-600 mb-6">{error}</p>

                <div className="space-y-3">
                    <p className="text-sm text-gray-500">
                        <strong>Posibles causas:</strong>
                    </p>
                    <ul className="text-sm text-gray-600 space-y-1">
                        <li>El enlace ha expirado (válido por 24 horas)</li>
                        <li>El enlace ya fue utilizado</li>
                        <li>Hubo un error al generar el enlace</li>
                    </ul>
                </div>

                <button
                    onClick={() => router.push("/login")}
                    className="mt-6 w-full bg-[var(--color-afico-navy)] text-white py-2 rounded-lg font-medium hover:opacity-90"
                >
                    Ir al login
                </button>

                <p className="text-xs text-gray-500 mt-6">
                    Contacta con tu administrador si necesitas que te reenvíe el enlace
                </p>
            </div>
        </div>
    )
}
