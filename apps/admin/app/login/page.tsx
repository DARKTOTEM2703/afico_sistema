"use client"

import { Suspense } from "react"
import { useState, useEffect, useCallback } from "react"
import { useRouter, useSearchParams } from "next/navigation"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Input } from "@/components/ui/input"
import { Button } from "@/components/ui/button"
import { Label } from "@/components/ui/label"
import { Alert, AlertDescription } from "@/components/ui/alert"
import { Loader2, Shield, Lock, Eye, EyeOff, AlertTriangle } from "lucide-react"

const API_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8888/afico-core/api/v1"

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
    const redirectTo = searchParams.get('redirect') || '/dashboard'
    const isExpired = searchParams.get('expired') === 'true'
    
    const [email, setEmail] = useState("")
    const [password, setPassword] = useState("")
    const [showPassword, setShowPassword] = useState(false)
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState("")
    const [attempts, setAttempts] = useState(0)
    const [lockoutUntil, setLockoutUntil] = useState<number | null>(null)
    const [remainingTime, setRemainingTime] = useState(0)

    // Cargar intentos previos del sessionStorage
    useEffect(() => {
        const storedAttempts = sessionStorage.getItem('loginAttempts')
        const storedLockout = sessionStorage.getItem('lockoutUntil')
        
        if (storedAttempts) setAttempts(parseInt(storedAttempts, 10))
        if (storedLockout) {
            const lockoutTime = parseInt(storedLockout, 10)
            if (lockoutTime > Date.now()) {
                setLockoutUntil(lockoutTime)
            } else {
                sessionStorage.removeItem('lockoutUntil')
                sessionStorage.removeItem('loginAttempts')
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
                sessionStorage.removeItem('lockoutUntil')
                sessionStorage.removeItem('loginAttempts')
            }
        }, 1000)
        
        return () => clearInterval(interval)
    }, [lockoutUntil])

    const handleLogin = useCallback(async (e: React.FormEvent) => {
        e.preventDefault()
        
        // Verificar bloqueo
        if (lockoutUntil && lockoutUntil > Date.now()) {
            setError(`Demasiados intentos. Espera ${Math.ceil((lockoutUntil - Date.now()) / 1000)} segundos.`)
            return
        }
        
        // Validaciones de seguridad
        const cleanEmail = sanitizeInput(email)
        if (!isValidEmail(cleanEmail)) {
            setError("Por favor ingresa un email válido")
            return
        }
        
        if (password.length < 6 || password.length > 128) {
            setError("La contraseña debe tener entre 6 y 128 caracteres")
            return
        }
        
        setError("")
        setLoading(true)

        try {
            const response = await fetch(`${API_URL}/auth/login`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "X-Requested-With": "XMLHttpRequest", // CSRF protection
                },
                body: JSON.stringify({ 
                    email: cleanEmail, 
                    password 
                }),
                credentials: 'same-origin'
            })

            if (!response.ok) {
                const newAttempts = attempts + 1
                setAttempts(newAttempts)
                sessionStorage.setItem('loginAttempts', newAttempts.toString())
                
                if (newAttempts >= MAX_LOGIN_ATTEMPTS) {
                    const lockout = Date.now() + LOCKOUT_DURATION_MS
                    setLockoutUntil(lockout)
                    sessionStorage.setItem('lockoutUntil', lockout.toString())
                    throw new Error(`Cuenta bloqueada por ${LOCKOUT_DURATION_MS / 60000} minutos. Demasiados intentos fallidos.`)
                }
                
                const errorData = await response.json().catch(() => ({}))
                throw new Error(errorData.error || errorData.message || "Credenciales inválidas")
            }

            const data = await response.json()
            
            // Validar estructura de respuesta
            if (!data.token || !data.user) {
                throw new Error("Respuesta del servidor inválida")
            }

            // Limpiar intentos fallidos
            setAttempts(0)
            sessionStorage.removeItem('loginAttempts')
            sessionStorage.removeItem('lockoutUntil')

            // Guardar token y datos del usuario (con seguridad)
            localStorage.setItem("token", data.token)
            localStorage.setItem("user", JSON.stringify({
                id: data.user.id,
                email: data.user.email,
                fullName: data.user.fullName,
                role: data.user.role
            }))

            // Cookie segura para middleware (HttpOnly no se puede desde JS, pero SameSite=Strict ayuda)
            const cookieOptions = [
                `token=${data.token}`,
                'path=/',
                `max-age=${60 * 60 * 24}`, // 24 horas (más seguro que 7 días)
                'SameSite=Strict',
                process.env.NODE_ENV === 'production' ? 'Secure' : ''
            ].filter(Boolean).join('; ')
            
            document.cookie = cookieOptions

            // Verificar rol con lista blanca
            const allowedRoles = ["ADMIN", "GERENTE", "OPERADOR"]
            const userRole = data.user.role?.toUpperCase()
            
            if (!allowedRoles.includes(userRole)) {
                // Limpiar tokens si no tiene permiso
                localStorage.removeItem("token")
                localStorage.removeItem("user")
                document.cookie = "token=; path=/; max-age=0"
                throw new Error("No tienes permisos para acceder al panel de administración")
            }
            
            // Redirigir de forma segura
            const safeRedirect = redirectTo.startsWith('/') ? redirectTo : '/dashboard'
            router.push(safeRedirect)
            router.refresh()
            
        } catch (err: any) {
            setError(err.message || "Error al iniciar sesión")
        } finally {
            setLoading(false)
        }
    }, [email, password, attempts, lockoutUntil, redirectTo, router])

    return (
        <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-slate-900 via-slate-800 to-blue-900 p-4">
            <Card className="w-full max-w-md shadow-2xl">
                <CardHeader className="space-y-1 text-center">
                    <div className="w-16 h-16 bg-blue-600 rounded-2xl flex items-center justify-center mx-auto mb-4">
                        <Shield className="h-8 w-8 text-white" />
                    </div>
                    <CardTitle className="text-3xl font-bold">AFICO Admin</CardTitle>
                    <CardDescription>
                        Ingresa tus credenciales para acceder al sistema
                    </CardDescription>
                </CardHeader>
                <CardContent>
                    <form onSubmit={handleLogin} className="space-y-4">
                        {isExpired && (
                            <Alert variant="destructive" className="bg-amber-50 border-amber-200">
                                <AlertTriangle className="h-4 w-4 text-amber-600" />
                                <AlertDescription className="text-amber-800">
                                    Tu sesión ha expirado. Por favor inicia sesión nuevamente.
                                </AlertDescription>
                            </Alert>
                        )}
                        
                        {error && (
                            <Alert variant="destructive">
                                <AlertDescription>{error}</AlertDescription>
                            </Alert>
                        )}
                        
                        {lockoutUntil && lockoutUntil > Date.now() && (
                            <Alert variant="destructive" className="bg-red-50 border-red-300">
                                <AlertTriangle className="h-4 w-4" />
                                <AlertDescription>
                                    Cuenta bloqueada temporalmente. Tiempo restante: {Math.floor(remainingTime / 60)}:{(remainingTime % 60).toString().padStart(2, '0')}
                                </AlertDescription>
                            </Alert>
                        )}

                        <div className="space-y-2">
                            <Label htmlFor="email">Email</Label>
                            <Input
                                id="email"
                                type="email"
                                placeholder="admin@example.com"
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                required
                                disabled={loading || (lockoutUntil !== null && lockoutUntil > Date.now())}
                                autoComplete="email"
                                maxLength={254}
                            />
                        </div>

                        <div className="space-y-2">
                            <Label htmlFor="password">Contraseña</Label>
                            <div className="relative">
                                <Input
                                    id="password"
                                    type={showPassword ? "text" : "password"}
                                    placeholder="••••••••"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                    required
                                    disabled={loading || (lockoutUntil !== null && lockoutUntil > Date.now())}
                                    autoComplete="current-password"
                                    maxLength={128}
                                    className="pr-10"
                                />
                                <button
                                    type="button"
                                    onClick={() => setShowPassword(!showPassword)}
                                    className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                                    tabIndex={-1}
                                >
                                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                                </button>
                            </div>
                        </div>

                        <Button
                            type="submit"
                            className="w-full"
                            disabled={loading || (lockoutUntil !== null && lockoutUntil > Date.now())}
                        >
                            {loading ? (
                                <>
                                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                                    Verificando credenciales...
                                </>
                            ) : (
                                <>
                                    <Lock className="mr-2 h-4 w-4" />
                                    Iniciar Sesión
                                </>
                            )}
                        </Button>
                        
                        {attempts > 0 && attempts < MAX_LOGIN_ATTEMPTS && (
                            <p className="text-xs text-center text-muted-foreground">
                                Intentos restantes: {MAX_LOGIN_ATTEMPTS - attempts}
                            </p>
                        )}
                    </form>

                    <div className="mt-6 text-center text-sm text-muted-foreground">
                        <p>Sistema de administración AFICO</p>
                        <p className="mt-1 flex items-center justify-center gap-1">
                            <Shield className="h-3 w-3" />
                            Conexión segura con cifrado BCrypt
                        </p>
                    </div>
                </CardContent>
            </Card>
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
