"use client"

import { useState, useEffect } from "react"
import { useRouter } from "next/navigation"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { MapPin, Upload, CheckCircle2, AlertCircle, Loader2, Camera } from "lucide-react"
import { Alert, AlertDescription } from "@/components/ui/alert"

type FormStep = "personal" | "ubicacion" | "documentos" | "prestamo" | "confirmacion"
type PaymentPlan = "26_DAYS" | "52_DAYS" | "80_DAYS"

export default function SolicitarPrestamo() {
    const router = useRouter()
    const [step, setStep] = useState<FormStep>("personal")
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState("")
    const [success, setSuccess] = useState(false)

    // Datos del formulario
    const [formData, setFormData] = useState({
        fullName: "",
        firstName: "",
        lastName: "",
        phone: "",
        rfc: "",
        address: "",
        geoLat: null as number | null,
        geoLng: null as number | null,
        requestedAmount: "",
        paymentPlan: "",
        ineFrontFile: null as File | null,
        ineBackFile: null as File | null,
        shopPhotoFile: null as File | null,
        proofOfAddressFile: null as File | null,
    })

    // Captura ubicación GPS automáticamente
    useEffect(() => {
        if (step === "ubicacion" && !formData.geoLat) {
            if ("geolocation" in navigator) {
                navigator.geolocation.getCurrentPosition(
                    (position) => {
                        setFormData(prev => ({
                            ...prev,
                            geoLat: position.coords.latitude,
                            geoLng: position.coords.longitude,
                        }))
                    },
                    (error) => {
                        console.error("Error obteniendo ubicación:", error)
                        setError("No pudimos obtener tu ubicación. Por favor activa el GPS.")
                    }
                )
            }
        }
    }, [step])

    const handleFileChange = (field: string) => (e: React.ChangeEvent<HTMLInputElement>) => {
        if (e.target.files && e.target.files[0]) {
            setFormData(prev => ({ ...prev, [field]: e.target.files![0] }))
        }
    }

    const uploadFile = async (file: File): Promise<string> => {
        const formData = new FormData()
        formData.append("file", file)

        const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/v1/files/upload`, {
            method: "POST",
            body: formData,
        })

        if (!response.ok) throw new Error("Error subiendo archivo")
        const data = await response.json()
        return data.url
    }

    const handleSubmit = async () => {
        setLoading(true)
        setError("")

        try {
            // Subir archivos
            const [ineFrontUrl, ineBackUrl, shopPhotoUrl, proofOfAddressUrl] = await Promise.all([
                formData.ineFrontFile ? uploadFile(formData.ineFrontFile) : Promise.resolve(""),
                formData.ineBackFile ? uploadFile(formData.ineBackFile) : Promise.resolve(""),
                formData.shopPhotoFile ? uploadFile(formData.shopPhotoFile) : Promise.resolve(""),
                formData.proofOfAddressFile ? uploadFile(formData.proofOfAddressFile) : Promise.resolve(""),
            ])

            // Enviar solicitud
            const response = await fetch(`${process.env.NEXT_PUBLIC_API_URL}/api/v1/loans/applications`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    fullName: formData.fullName,
                    firstName: formData.firstName,
                    lastName: formData.lastName,
                    phone: formData.phone,
                    rfc: formData.rfc,
                    address: formData.address,
                    geoLat: formData.geoLat,
                    geoLng: formData.geoLng,
                    requestedAmount: parseFloat(formData.requestedAmount),
                    paymentPlan: formData.paymentPlan,
                    ineFrontUrl,
                    ineBackUrl,
                    shopPhotoUrl,
                    proofOfAddressUrl,
                }),
            })

            if (!response.ok) throw new Error("Error enviando solicitud")

            setSuccess(true)
            setStep("confirmacion")
        } catch (err) {
            setError(err instanceof Error ? err.message : "Error desconocido")
        } finally {
            setLoading(false)
        }
    }

    const canContinue = () => {
        switch (step) {
            case "personal":
                return formData.fullName && formData.phone && formData.address
            case "ubicacion":
                return formData.geoLat !== null && formData.geoLng !== null
            case "documentos":
                return formData.ineFrontFile && formData.ineBackFile
            case "prestamo":
                return formData.requestedAmount && formData.paymentPlan
            default:
                return true
        }
    }

    if (success) {
        return (
            <div className="min-h-screen bg-gradient-to-br from-[#0B2B48] to-[#1a4d7a] flex items-center justify-center p-4">
                <Card className="max-w-md w-full">
                    <CardHeader className="text-center">
                        <div className="mx-auto mb-4 h-16 w-16 rounded-full bg-green-100 flex items-center justify-center">
                            <CheckCircle2 className="h-10 w-10 text-green-600" />
                        </div>
                        <CardTitle className="text-2xl">¡Solicitud Recibida!</CardTitle>
                        <CardDescription>
                            Gracias por tu interés en Afico. Revisaremos tu solicitud y nos contactaremos contigo pronto.
                        </CardDescription>
                    </CardHeader>
                    <CardContent>
                        <div className="space-y-4">
                            <div className="bg-blue-50 p-4 rounded-lg">
                                <p className="text-sm text-blue-900">
                                    <strong>Próximos pasos:</strong>
                                </p>
                                <ul className="text-sm text-blue-800 mt-2 space-y-1 list-disc list-inside">
                                    <li>Revisaremos tu información (24-48 hrs)</li>
                                    <li>Te contactaremos vía WhatsApp al {formData.phone}</li>
                                    <li>Si todo está bien, recibirás tu préstamo</li>
                                </ul>
                            </div>
                            <Button onClick={() => router.push("/")} className="w-full">
                                Volver al Inicio
                            </Button>
                        </div>
                    </CardContent>
                </Card>
            </div>
        )
    }

    return (
        <div className="min-h-screen bg-gradient-to-br from-[#0B2B48] to-[#1a4d7a] py-12 px-4">
            <div className="max-w-2xl mx-auto">
                {/* Header */}
                <div className="text-center mb-8">
                    <h1 className="text-3xl font-bold text-white mb-2">Solicita tu Préstamo</h1>
                    <p className="text-blue-200">Completa el formulario y nos contactaremos contigo</p>
                </div>

                {/* Progress Steps */}
                <div className="flex justify-between mb-8">
                    {[
                        { key: "personal", label: "Datos" },
                        { key: "ubicacion", label: "Ubicación" },
                        { key: "documentos", label: "Documentos" },
                        { key: "prestamo", label: "Préstamo" },
                    ].map((s, idx) => (
                        <div key={s.key} className="flex-1">
                            <div className="relative">
                                <div className={`h-2 ${step === s.key || ["ubicacion", "documentos", "prestamo", "confirmacion"].indexOf(step) > ["personal", "ubicacion", "documentos", "prestamo"].indexOf(s.key) ? "bg-green-500" : "bg-gray-300"} rounded`} />
                                <div className="absolute -top-8 left-1/2 -translate-x-1/2 text-xs text-white whitespace-nowrap">
                                    {s.label}
                                </div>
                            </div>
                        </div>
                    ))}
                </div>

                {/* Formulario */}
                <Card>
                    <CardHeader>
                        <CardTitle>
                            {step === "personal" && "Información Personal"}
                            {step === "ubicacion" && "Tu Ubicación"}
                            {step === "documentos" && "Documentos"}
                            {step === "prestamo" && "Detalles del Préstamo"}
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="space-y-4">
                        {error && (
                            <Alert variant="destructive">
                                <AlertCircle className="h-4 w-4" />
                                <AlertDescription>{error}</AlertDescription>
                            </Alert>
                        )}

                        {/* Paso 1: Datos Personales */}
                        {step === "personal" && (
                            <>
                                <div className="space-y-2">
                                    <Label htmlFor="fullName">Nombre Completo *</Label>
                                    <Input
                                        id="fullName"
                                        value={formData.fullName}
                                        onChange={(e) => setFormData({ ...formData, fullName: e.target.value })}
                                        placeholder="Juan Pérez García"
                                    />
                                </div>
                                <div className="grid grid-cols-2 gap-4">
                                    <div className="space-y-2">
                                        <Label htmlFor="firstName">Nombre(s)</Label>
                                        <Input
                                            id="firstName"
                                            value={formData.firstName}
                                            onChange={(e) => setFormData({ ...formData, firstName: e.target.value })}
                                            placeholder="Juan"
                                        />
                                    </div>
                                    <div className="space-y-2">
                                        <Label htmlFor="lastName">Apellidos</Label>
                                        <Input
                                            id="lastName"
                                            value={formData.lastName}
                                            onChange={(e) => setFormData({ ...formData, lastName: e.target.value })}
                                            placeholder="Pérez García"
                                        />
                                    </div>
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="phone">Teléfono (WhatsApp) *</Label>
                                    <Input
                                        id="phone"
                                        type="tel"
                                        value={formData.phone}
                                        onChange={(e) => setFormData({ ...formData, phone: e.target.value })}
                                        placeholder="9990000000"
                                    />
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="rfc">RFC (Opcional)</Label>
                                    <Input
                                        id="rfc"
                                        value={formData.rfc}
                                        onChange={(e) => setFormData({ ...formData, rfc: e.target.value })}
                                        placeholder="XAXX010101000"
                                    />
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="address">Dirección Completa *</Label>
                                    <Input
                                        id="address"
                                        value={formData.address}
                                        onChange={(e) => setFormData({ ...formData, address: e.target.value })}
                                        placeholder="Calle Ejemplo #123, Col. Centro"
                                    />
                                </div>
                            </>
                        )}

                        {/* Paso 2: Ubicación GPS */}
                        {step === "ubicacion" && (
                            <div className="space-y-4">
                                <div className="bg-blue-50 p-6 rounded-lg text-center">
                                    <MapPin className="h-12 w-12 mx-auto mb-4 text-blue-600" />
                                    {formData.geoLat ? (
                                        <>
                                            <p className="font-medium text-green-700 mb-2">✓ Ubicación capturada</p>
                                            <p className="text-sm text-gray-600">
                                                Lat: {formData.geoLat.toFixed(6)}, Lng: {formData.geoLng?.toFixed(6)}
                                            </p>
                                        </>
                                    ) : (
                                        <>
                                            <Loader2 className="h-8 w-8 mx-auto mb-2 animate-spin text-blue-600" />
                                            <p className="text-sm text-gray-600">Obteniendo tu ubicación...</p>
                                        </>
                                    )}
                                </div>
                                <Alert>
                                    <AlertDescription>
                                        Necesitamos tu ubicación para validar que vives en la zona de cobertura.
                                        Por favor permite el acceso a tu ubicación cuando el navegador lo solicite.
                                    </AlertDescription>
                                </Alert>
                            </div>
                        )}

                        {/* Paso 3: Documentos */}
                        {step === "documentos" && (
                            <>
                                <Alert>
                                    <Camera className="h-4 w-4" />
                                    <AlertDescription>
                                        Sube fotos claras de tus documentos. Asegúrate de que sean legibles.
                                    </AlertDescription>
                                </Alert>
                                <div className="space-y-2">
                                    <Label htmlFor="ineFront">INE Frontal *</Label>
                                    <Input
                                        id="ineFront"
                                        type="file"
                                        accept="image/*"
                                        onChange={handleFileChange("ineFrontFile")}
                                    />
                                    {formData.ineFrontFile && (
                                        <p className="text-sm text-green-600">✓ {formData.ineFrontFile.name}</p>
                                    )}
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="ineBack">INE Reverso *</Label>
                                    <Input
                                        id="ineBack"
                                        type="file"
                                        accept="image/*"
                                        onChange={handleFileChange("ineBackFile")}
                                    />
                                    {formData.ineBackFile && (
                                        <p className="text-sm text-green-600">✓ {formData.ineBackFile.name}</p>
                                    )}
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="shopPhoto">Foto de tu Negocio (Opcional)</Label>
                                    <Input
                                        id="shopPhoto"
                                        type="file"
                                        accept="image/*"
                                        onChange={handleFileChange("shopPhotoFile")}
                                    />
                                    {formData.shopPhotoFile && (
                                        <p className="text-sm text-green-600">✓ {formData.shopPhotoFile.name}</p>
                                    )}
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="proofOfAddress">Comprobante de Domicilio (Opcional)</Label>
                                    <Input
                                        id="proofOfAddress"
                                        type="file"
                                        accept="image/*,application/pdf"
                                        onChange={handleFileChange("proofOfAddressFile")}
                                    />
                                    {formData.proofOfAddressFile && (
                                        <p className="text-sm text-green-600">✓ {formData.proofOfAddressFile.name}</p>
                                    )}
                                </div>
                            </>
                        )}

                        {/* Paso 4: Detalles del Préstamo */}
                        {step === "prestamo" && (
                            <>
                                <div className="space-y-2">
                                    <Label htmlFor="amount">¿Cuánto necesitas? *</Label>
                                    <Input
                                        id="amount"
                                        type="number"
                                        value={formData.requestedAmount}
                                        onChange={(e) => setFormData({ ...formData, requestedAmount: e.target.value })}
                                        placeholder="5000"
                                        min="100"
                                        max="50000"
                                    />
                                    <p className="text-xs text-gray-500">Monto entre $100 y $50,000 MXN</p>
                                </div>
                                <div className="space-y-2">
                                    <Label htmlFor="plan">Plan de Pago *</Label>
                                    <Select
                                        value={formData.paymentPlan}
                                        onValueChange={(value: string) => setFormData({ ...formData, paymentPlan: value })}
                                    >
                                        <SelectTrigger>
                                            <SelectValue placeholder="Selecciona un plan" />
                                        </SelectTrigger>
                                        <SelectContent>
                                            <SelectItem value="26_DAYS">26 días (pagos diarios)</SelectItem>
                                            <SelectItem value="52_DAYS">52 días (pagos cada 2 días)</SelectItem>
                                            <SelectItem value="80_DAYS">80 días (pagos semanales)</SelectItem>
                                        </SelectContent>
                                    </Select>
                                </div>
                                <div className="bg-yellow-50 p-4 rounded-lg">
                                    <p className="text-sm text-yellow-900">
                                        <strong>Nota importante:</strong> El monto final y las condiciones serán confirmados
                                        por nuestro equipo después de revisar tu solicitud.
                                    </p>
                                </div>
                            </>
                        )}

                        {/* Botones de navegación */}
                        <div className="flex gap-4 pt-4">
                            {step !== "personal" && (
                                <Button
                                    variant="outline"
                                    onClick={() => {
                                        const steps: FormStep[] = ["personal", "ubicacion", "documentos", "prestamo"]
                                        const idx = steps.indexOf(step)
                                        if (idx > 0) setStep(steps[idx - 1])
                                    }}
                                    className="flex-1"
                                >
                                    Atrás
                                </Button>
                            )}
                            {step !== "prestamo" ? (
                                <Button
                                    onClick={() => {
                                        const steps: FormStep[] = ["personal", "ubicacion", "documentos", "prestamo"]
                                        const idx = steps.indexOf(step)
                                        if (idx < steps.length - 1) setStep(steps[idx + 1])
                                    }}
                                    disabled={!canContinue()}
                                    className="flex-1"
                                >
                                    Continuar
                                </Button>
                            ) : (
                                <Button
                                    onClick={handleSubmit}
                                    disabled={!canContinue() || loading}
                                    className="flex-1"
                                >
                                    {loading ? (
                                        <>
                                            <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                                            Enviando...
                                        </>
                                    ) : (
                                        "Enviar Solicitud"
                                    )}
                                </Button>
                            )}
                        </div>
                    </CardContent>
                </Card>
            </div>
        </div>
    )
}
