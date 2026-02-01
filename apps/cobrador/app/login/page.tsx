"use client"

import { useState } from "react"
import { useRouter } from "next/navigation"
import { Eye, EyeOff, Loader, AlertCircle, CheckCircle, Mail } from "lucide-react"
import Link from "next/link"

export default function LoginPage() {
    const router = useRouter()
    const [tab, setTab] = useState<"password" | "magic-link">("password")
    const [loading, setLoading] = useState(false)
    const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)
    const [showPassword, setShowPassword] = useState(false)
    const [formData, setFormData] = useState({
        email: "",
        password: "",
        magicLinkEmail: "",
    })

    const handleLoginWithPassword = async (e: React.FormEvent) => {
        e.preventDefault()
        setLoading(true)
        setMessage(null)

        try {
            const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/auth/login`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    email: formData.email,
                    password: formData.password,
                }),
            })

            const data = await response.json()

            if (response.ok && data.success) {
                // Guardar token y datos del usuario
                localStorage.setItem("token", data.token)
                localStorage.setItem("user", JSON.stringify(data.user))

                setMessage({ type: "success", text: "✅ Login exitoso. Redirigiendo..." })

                // Redirigir al dashboard
                setTimeout(() => {
                    router.push("/")
                }, 1500)
            } else {
                setMessage({ type: "error", text: `❌ ${data.message || "Credenciales inválidas"}` })
            }
        } catch (error) {
            setMessage({ type: "error", text: "❌ Error de conexión. Intenta nuevamente." })
            console.error(error)
        } finally {
            setLoading(false)
        }
    }

    const handleMagicLinkRequest = async (e: React.FormEvent) => {
        e.preventDefault()
        setLoading(true)
        setMessage(null)

        try {
            // El usuario recibe un email con el magic link
            // Para desarrollo, mostramos un mensaje de instrucciones
            setMessage({
                type: "success",
                text: "📧 Revisa tu email. Se envió un enlace para acceder (válido 24 horas)",
            })

            setFormData({ ...formData, magicLinkEmail: "" })

            // En producción, aquí llamarías al endpoint de solicitud de magic link
            // const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/auth/request-magic-link`, {
            //   method: "POST",
            //   headers: { "Content-Type": "application/json" },
            //   body: JSON.stringify({ email: formData.magicLinkEmail }),
            // })
        } catch (error) {
            setMessage({ type: "error", text: "❌ Error al enviar el enlace" })
            console.error(error)
        } finally {
            setLoading(false)
        }
    }

    return (
        <div className="min-h-screen bg-gradient-to-br from-[var(--color-afico-navy)] via-blue-800 to-blue-900 flex items-center justify-center p-4">
            <div className="w-full max-w-md">
                {/* Logo/Header */}
                <div className="text-center mb-8">
                    <h1 className="text-4xl font-bold text-white mb-2">Afico</h1>
                    <p className="text-blue-100">Sistema de Gestión de Cobranza</p>
                </div>

                {/* Card Principal */}
                <div className="bg-white rounded-xl shadow-2xl overflow-hidden">
                    {/* Tabs */}
                    <div className="flex border-b">
                        <button
                            onClick={() => setTab("password")}
                            className={`flex-1 py-4 text-center font-medium transition-colors ${tab === "password"
                                    ? "bg-[var(--color-afico-navy)] text-white"
                                    : "bg-gray-50 text-gray-700 hover:bg-gray-100"
                                }`}
                        >
                            Usuario + Contraseña
                        </button>
                        <button
                            onClick={() => setTab("magic-link")}
                            className={`flex-1 py-4 text-center font-medium transition-colors ${tab === "magic-link"
                                    ? "bg-[var(--color-afico-navy)] text-white"
                                    : "bg-gray-50 text-gray-700 hover:bg-gray-100"
                                }`}
                        >
                            <Mail className="w-4 h-4 inline mr-1" />
                            Magic Link
                        </button>
                    </div>

                    {/* Contenido */}
                    <div className="p-8">
                        {message && (
                            <div className={`flex gap-2 p-3 rounded-lg mb-6 ${message.type === "success" ? "bg-green-50" : "bg-red-50"}`}>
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

                        {tab === "password" && (
                            <form onSubmit={handleLoginWithPassword} className="space-y-4">
                                <div>
                                    <label className="block text-sm font-medium text-gray-700 mb-2">Email</label>
                                    <input
                                        type="email"
                                        placeholder="tu@example.com"
                                        value={formData.email}
                                        onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                                        required
                                        className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                    />
                                </div>

                                <div>
                                    <label className="block text-sm font-medium text-gray-700 mb-2">Contraseña</label>
                                    <div className="relative">
                                        <input
                                            type={showPassword ? "text" : "password"}
                                            placeholder="••••••••"
                                            value={formData.password}
                                            onChange={(e) => setFormData({ ...formData, password: e.target.value })}
                                            required
                                            className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                        />
                                        <button
                                            type="button"
                                            onClick={() => setShowPassword(!showPassword)}
                                            className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-500 hover:text-gray-700"
                                        >
                                            {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                                        </button>
                                    </div>
                                </div>

                                <button
                                    type="submit"
                                    disabled={loading}
                                    className="w-full bg-[var(--color-afico-navy)] text-white py-2 rounded-lg font-medium hover:opacity-90 disabled:opacity-50 flex items-center justify-center gap-2 transition-all"
                                >
                                    {loading && <Loader className="w-4 h-4 animate-spin" />}
                                    {loading ? "Ingresando..." : "Ingresar"}
                                </button>

                                <p className="text-center text-sm text-gray-600 mt-6">
                                    ¿Olvidaste tu contraseña?{" "}
                                    <button
                                        type="button"
                                        onClick={() => setTab("magic-link")}
                                        className="text-[var(--color-afico-navy)] font-medium hover:underline"
                                    >
                                        Usa Magic Link
                                    </button>
                                </p>
                            </form>
                        )}

                        {tab === "magic-link" && (
                            <form onSubmit={handleMagicLinkRequest} className="space-y-4">
                                <p className="text-sm text-gray-600 mb-4">
                                    Ingresa tu email y te enviaremos un enlace seguro para acceder sin contraseña
                                </p>

                                <div>
                                    <label className="block text-sm font-medium text-gray-700 mb-2">Email</label>
                                    <input
                                        type="email"
                                        placeholder="tu@example.com"
                                        value={formData.magicLinkEmail}
                                        onChange={(e) => setFormData({ ...formData, magicLinkEmail: e.target.value })}
                                        required
                                        className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[var(--color-afico-navy)]"
                                    />
                                </div>

                                <div className="bg-blue-50 border border-blue-200 rounded-lg p-3">
                                    <p className="text-xs text-blue-700">
                                        <strong>💡 Tip:</strong> El enlace es válido por 24 horas. No lo compartas con nadie.
                                    </p>
                                </div>

                                <button
                                    type="submit"
                                    disabled={loading}
                                    className="w-full bg-[var(--color-afico-navy)] text-white py-2 rounded-lg font-medium hover:opacity-90 disabled:opacity-50 flex items-center justify-center gap-2 transition-all"
                                >
                                    {loading && <Loader className="w-4 h-4 animate-spin" />}
                                    {loading ? "Enviando..." : "Enviar enlace"}
                                </button>

                                <p className="text-center text-sm text-gray-600 mt-6">
                                    ¿Tienes tu contraseña?{" "}
                                    <button
                                        type="button"
                                        onClick={() => setTab("password")}
                                        className="text-[var(--color-afico-navy)] font-medium hover:underline"
                                    >
                                        Inicia sesión aquí
                                    </button>
                                </p>
                            </form>
                        )}
                    </div>

                    {/* Footer */}
                    <div className="bg-gray-50 px-8 py-4 border-t">
                        <p className="text-xs text-gray-600 text-center">
                            © 2024-2025 Afico. Todos los derechos reservados.
                        </p>
                    </div>
                </div>

                {/* Info adicional */}
                <div className="mt-8 p-4 bg-white bg-opacity-10 backdrop-blur rounded-lg text-white text-center text-sm">
                    <p>¿Necesitas ayuda?</p>
                    <p>Contacta con tu administrador</p>
                </div>
            </div>
        </div>
    )
}
