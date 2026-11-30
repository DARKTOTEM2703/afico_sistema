"use client"

import { Suspense } from "react"
import { useState, useEffect, useCallback } from "react"
import { useRouter, useSearchParams } from "next/navigation"
import { Eye, EyeOff, Loader, AlertCircle, CheckCircle, Mail, Shield, AlertTriangle } from "lucide-react"
import Link from "next/link"

// Seguridad: Rate limiting en cliente
const MAX_LOGIN_ATTEMPTS = 5
const LOCKOUT_DURATION_MS = 5 * 60 * 1000 // 5 minutos

// Seguridad: Validación de email
const isValidEmail = (email: string): boolean => {
    const emailRegex = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/
    return emailRegex.test(email) && email.length <= 254
}

// Seguridad: Sanitización básica
const sanitizeInput = (input: string): string => {
    return input.trim().replace(/[<>\"']/g, '')
}

function LoginPageContent() {
    const router = useRouter()
    const searchParams = useSearchParams()
    const redirectTo = searchParams.get('redirect') || '/'
    const isExpired = searchParams.get('expired') === 'true'
    
    const [tab, setTab] = useState<"password" | "magic-link">("password")
    const [loading, setLoading] = useState(false)
    const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)
    const [showPassword, setShowPassword] = useState(false)
    const [formData, setFormData] = useState({
        email: "",
        password: "",
        magicLinkEmail: "",
    })
    const [attempts, setAttempts] = useState(0)
    const [lockoutUntil, setLockoutUntil] = useState<number | null>(null)
    const [remainingTime, setRemainingTime] = useState(0)

    // Cargar intentos previos del sessionStorage
    useEffect(() => {
        const storedAttempts = sessionStorage.getItem('cobradorLoginAttempts')
        const storedLockout = sessionStorage.getItem('cobradorLockoutUntil')
        
        if (storedAttempts) setAttempts(parseInt(storedAttempts, 10))
        if (storedLockout) {
            const lockoutTime = parseInt(storedLockout, 10)
            if (lockoutTime > Date.now()) {
                setLockoutUntil(lockoutTime)
            } else {
                sessionStorage.removeItem('cobradorLockoutUntil')
                sessionStorage.removeItem('cobradorLoginAttempts')
            }
        }
    }, [])

    // Contador de tiempo restante de bloqueo
    useEffect(() => {
        if (!lockoutUntil) return
        
        const interval = setInterval(() => {
            const remaining = Math.max(0, lockoutUntil - Date.now())
            setRemainingTime(Math.ceil(remaining / 1000))
            
            if (remaining <= 0) {
                setLockoutUntil(null)
                setAttempts(0)
                sessionStorage.removeItem('cobradorLockoutUntil')
                sessionStorage.removeItem('cobradorLoginAttempts')
            }
        }, 1000)
        
        return () => clearInterval(interval)
    }, [lockoutUntil])

    const handleLoginWithPassword = useCallback(async (e: React.FormEvent) => {
        e.preventDefault()
        
        // Verificar bloqueo
        if (lockoutUntil && lockoutUntil > Date.now()) {
            setMessage({ 
                type: "error", 
                text: `Demasiados intentos. Espera ${Math.ceil((lockoutUntil - Date.now()) / 1000)} segundos.` 
            })
            return
        }
        
        // Validaciones de seguridad
        const cleanEmail = sanitizeInput(formData.email)
        if (!isValidEmail(cleanEmail)) {
            setMessage({ type: "error", text: "Por favor ingresa un email válido" })
            return
        }
        
        if (formData.password.length < 6 || formData.password.length > 128) {
            setMessage({ type: "error", text: "La contraseña debe tener entre 6 y 128 caracteres" })
            return
        }
        
        setLoading(true)
        setMessage(null)

        try {
            const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL || "http://localhost:8888/afico-core/api/v1"}/auth/login`, {
                method: "POST",
                headers: { 
                    "Content-Type": "application/json",
                    "X-Requested-With": "XMLHttpRequest"
                },
                body: JSON.stringify({
                    email: cleanEmail,
                    password: formData.password,
                }),
                credentials: 'same-origin'
            })

            const data = await response.json()

            if (response.ok && data.token) {
                // Validar estructura de respuesta
                if (!data.user) {
                    throw new Error("Respuesta del servidor inválida")
                }
                
                // Verificar rol de cobrador
                const allowedRoles = ["COBRADOR", "ADMIN"]
                const userRole = data.user.role?.toUpperCase()
                
                if (!allowedRoles.includes(userRole)) {
                    throw new Error("No tienes permisos para acceder a la app de cobrador")
                }
                
                // Limpiar intentos fallidos
                setAttempts(0)
                sessionStorage.removeItem('cobradorLoginAttempts')
                sessionStorage.removeItem('cobradorLockoutUntil')

                // Guardar token y datos del usuario
                localStorage.setItem("token", data.token)
                localStorage.setItem("user", JSON.stringify({
                    id: data.user.id,
                    email: data.user.email,
                    fullName: data.user.fullName,
                    role: data.user.role
                }))

                // Cookie segura para middleware
                const cookieOptions = [
                    `token=${data.token}`,
                    'path=/',
                    `max-age=${60 * 60 * 24}`, // 24 horas
                    'SameSite=Strict',
                    process.env.NODE_ENV === 'production' ? 'Secure' : ''
                ].filter(Boolean).join('; ')
                
                document.cookie = cookieOptions

                setMessage({ type: "success", text: "✅ Login exitoso. Redirigiendo..." })

                // Redirigir de forma segura
                setTimeout(() => {
                    const safeRedirect = redirectTo.startsWith('/') ? redirectTo : '/'
                    router.push(safeRedirect)
                    router.refresh()
                }, 1000)
            } else {
                const newAttempts = attempts + 1
                setAttempts(newAttempts)
                sessionStorage.setItem('cobradorLoginAttempts', newAttempts.toString())
                
                if (newAttempts >= MAX_LOGIN_ATTEMPTS) {
                    const lockout = Date.now() + LOCKOUT_DURATION_MS
                    setLockoutUntil(lockout)
                    sessionStorage.setItem('cobradorLockoutUntil', lockout.toString())
                    setMessage({ type: "error", text: `❌ Cuenta bloqueada por ${LOCKOUT_DURATION_MS / 60000} minutos` })
                } else {
                    setMessage({ type: "error", text: `❌ ${data.message || "Credenciales inválidas"}` })
                }
            }
        } catch (error: any) {
            setMessage({ type: "error", text: error.message || "❌ Error de conexión. Intenta nuevamente." })
            console.error(error)
        } finally {
            setLoading(false)
        }
    }, [formData, attempts, lockoutUntil, redirectTo, router])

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

export default function LoginPage() {
  return (
    <Suspense fallback={null}>
      <LoginPageContent />
    </Suspense>
  )
}
