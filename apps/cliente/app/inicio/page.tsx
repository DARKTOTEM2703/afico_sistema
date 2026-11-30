"use client"

import { useRouter } from "next/navigation"
import { Button } from "@/components/ui/button"
import { Card, CardContent } from "@/components/ui/card"
import { Zap, Shield, Clock, MapPin, CheckCircle } from "lucide-react"

export default function LandingPage() {
    const router = useRouter()

    return (
        <div className="min-h-screen bg-gradient-to-br from-[#0B2B48] via-[#1a4d7a] to-[#0B2B48]">
            {/* Header */}
            <header className="px-4 py-6">
                <div className="mx-auto max-w-6xl flex items-center justify-between">
                    <div className="flex items-center gap-2">
                        <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-[#E6A65D]">
                            <span className="text-lg font-bold text-[#0B2B48]">A</span>
                        </div>
                        <span className="text-2xl font-bold text-white">Afico</span>
                    </div>
                    <Button
                        variant="outline"
                        onClick={() => router.push("/portal")}
                        className="bg-white/10 text-white border-white/20 hover:bg-white/20"
                    >
                        Acceso Clientes
                    </Button>
                </div>
            </header>

            {/* Hero Section */}
            <section className="px-4 py-20 text-center">
                <div className="mx-auto max-w-4xl">
                    <h1 className="text-5xl md:text-6xl font-bold text-white mb-6 leading-tight">
                        Préstamos Rápidos
                        <br />
                        <span className="text-[#E6A65D]">para tu Negocio</span>
                    </h1>
                    <p className="text-xl text-blue-100 mb-8 max-w-2xl mx-auto">
                        Obtén financiamiento en menos de 24 horas. Sin trámites complicados,
                        sin garantías bancarias. Solo necesitas tu INE.
                    </p>
                    <div className="flex flex-col sm:flex-row gap-4 justify-center">
                        <Button
                            size="lg"
                            onClick={() => router.push("/solicitar")}
                            className="bg-[#E6A65D] hover:bg-[#d89948] text-[#0B2B48] font-semibold text-lg px-8 py-6"
                        >
                            Solicitar Préstamo
                            <Zap className="ml-2 h-5 w-5" />
                        </Button>
                        <Button
                            size="lg"
                            variant="outline"
                            className="bg-white/10 text-white border-white/20 hover:bg-white/20 text-lg px-8 py-6"
                            onClick={() => {
                                document.getElementById("como-funciona")?.scrollIntoView({ behavior: "smooth" })
                            }}
                        >
                            ¿Cómo Funciona?
                        </Button>
                    </div>
                </div>
            </section>

            {/* Beneficios */}
            <section className="px-4 py-16 bg-white/5">
                <div className="mx-auto max-w-6xl">
                    <h2 className="text-3xl font-bold text-white text-center mb-12">
                        ¿Por qué Afico?
                    </h2>
                    <div className="grid md:grid-cols-4 gap-6">
                        {[
                            {
                                icon: Clock,
                                title: "Respuesta Rápida",
                                description: "Aprobación en menos de 24 horas",
                            },
                            {
                                icon: Shield,
                                title: "Sin Buro",
                                description: "No consultamos historial crediticio",
                            },
                            {
                                icon: Zap,
                                title: "Proceso Simple",
                                description: "Solo necesitas tu INE y celular",
                            },
                            {
                                icon: MapPin,
                                title: "Cerca de Ti",
                                description: "Cobradores en tu zona todos los días",
                            },
                        ].map((benefit, idx) => (
                            <Card key={idx} className="bg-white/10 border-white/20 backdrop-blur">
                                <CardContent className="p-6 text-center">
                                    <div className="mx-auto mb-4 h-12 w-12 rounded-full bg-[#E6A65D] flex items-center justify-center">
                                        <benefit.icon className="h-6 w-6 text-[#0B2B48]" />
                                    </div>
                                    <h3 className="font-semibold text-white mb-2">{benefit.title}</h3>
                                    <p className="text-sm text-blue-200">{benefit.description}</p>
                                </CardContent>
                            </Card>
                        ))}
                    </div>
                </div>
            </section>

            {/* Cómo Funciona */}
            <section id="como-funciona" className="px-4 py-16">
                <div className="mx-auto max-w-4xl">
                    <h2 className="text-3xl font-bold text-white text-center mb-12">
                        3 Pasos para tu Préstamo
                    </h2>
                    <div className="space-y-8">
                        {[
                            {
                                step: "1",
                                title: "Llena el Formulario",
                                description: "Completa tus datos básicos y sube fotos de tu INE. Toma menos de 5 minutos.",
                            },
                            {
                                step: "2",
                                title: "Espera la Aprobación",
                                description: "Revisamos tu solicitud en 24 horas. Te contactamos por WhatsApp.",
                            },
                            {
                                step: "3",
                                title: "Recibe tu Dinero",
                                description: "Una vez aprobado, recibes el dinero en efectivo o transferencia.",
                            },
                        ].map((step, idx) => (
                            <div key={idx} className="flex gap-4">
                                <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-[#E6A65D] text-2xl font-bold text-[#0B2B48]">
                                    {step.step}
                                </div>
                                <div>
                                    <h3 className="text-xl font-semibold text-white mb-2">{step.title}</h3>
                                    <p className="text-blue-200">{step.description}</p>
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            </section>

            {/* Requisitos */}
            <section className="px-4 py-16 bg-white/5">
                <div className="mx-auto max-w-4xl">
                    <h2 className="text-3xl font-bold text-white text-center mb-12">
                        Requisitos
                    </h2>
                    <div className="grid md:grid-cols-2 gap-4">
                        {[
                            "Ser mayor de 18 años",
                            "Tener INE vigente",
                            "Número de celular (WhatsApp)",
                            "Tener un negocio o actividad comercial",
                            "Vivir en zona de cobertura",
                            "No tener préstamos vencidos",
                        ].map((req, idx) => (
                            <div key={idx} className="flex items-center gap-3 text-white">
                                <CheckCircle className="h-5 w-5 text-[#E6A65D] shrink-0" />
                                <span>{req}</span>
                            </div>
                        ))}
                    </div>
                </div>
            </section>

            {/* CTA Final */}
            <section className="px-4 py-20 text-center">
                <div className="mx-auto max-w-2xl">
                    <h2 className="text-4xl font-bold text-white mb-6">
                        ¿Listo para Impulsar tu Negocio?
                    </h2>
                    <p className="text-xl text-blue-100 mb-8">
                        Solicita tu préstamo ahora y recibe una respuesta en menos de 24 horas.
                    </p>
                    <Button
                        size="lg"
                        onClick={() => router.push("/solicitar")}
                        className="bg-[#E6A65D] hover:bg-[#d89948] text-[#0B2B48] font-semibold text-xl px-12 py-7"
                    >
                        Solicitar Ahora
                        <Zap className="ml-2 h-6 w-6" />
                    </Button>
                </div>
            </section>

            {/* Footer */}
            <footer className="px-4 py-8 border-t border-white/10">
                <div className="mx-auto max-w-6xl text-center text-blue-200 text-sm">
                    <p>© 2026 Afico. Todos los derechos reservados.</p>
                    <p className="mt-2">Préstamos responsables para negocios mexicanos.</p>
                </div>
            </footer>
        </div>
    )
}
