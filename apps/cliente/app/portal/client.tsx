"use client"

import { useEffect } from "react"
import { useSearchParams } from "next/navigation"
import { ClientPortalProvider, useClientPortal } from "@/lib/contexts/ClientPortalContext"
import WelcomeHeader from "@/components/portal/welcome-header"
import LoanSummary from "@/components/portal/loan-summary"
import LoanProgress from "@/components/portal/loan-progress"
import PaymentHistory from "@/components/portal/payment-history"
import RecentTransactions from "@/components/portal/recent-transactions"
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert"
import { CheckCircle, XCircle, Clock } from "lucide-react"

function PaymentResultAlert() {
    const searchParams = useSearchParams()
    const paymentStatus = searchParams.get("payment")

    if (!paymentStatus) return null

    if (paymentStatus === "success") {
        return (
            <Alert className="mb-6 border-emerald-500 bg-emerald-50">
                <CheckCircle className="h-5 w-5 text-emerald-500" />
                <AlertTitle className="text-emerald-700">¡Pago exitoso!</AlertTitle>
                <AlertDescription className="text-emerald-600">
                    Tu pago ha sido procesado correctamente. El balance se actualizará en unos momentos.
                </AlertDescription>
            </Alert>
        )
    }

    if (paymentStatus === "failed") {
        return (
            <Alert className="mb-6 border-rose-500 bg-rose-50">
                <XCircle className="h-5 w-5 text-rose-500" />
                <AlertTitle className="text-rose-700">Pago fallido</AlertTitle>
                <AlertDescription className="text-rose-600">
                    No se pudo procesar tu pago. Por favor intenta de nuevo o usa otro método de pago.
                </AlertDescription>
            </Alert>
        )
    }

    if (paymentStatus === "pending") {
        return (
            <Alert className="mb-6 border-amber-500 bg-amber-50">
                <Clock className="h-5 w-5 text-amber-500" />
                <AlertTitle className="text-amber-700">Pago pendiente</AlertTitle>
                <AlertDescription className="text-amber-600">
                    Tu pago está siendo procesado. Recibirás una confirmación cuando se complete.
                </AlertDescription>
            </Alert>
        )
    }

    return null
}

function PortalContent() {
    const { client, loans, isLoading, error } = useClientPortal()

    if (isLoading) {
        return (
            <div className="min-h-screen flex items-center justify-center">
                <p className="text-muted-foreground">Cargando...</p>
            </div>
        )
    }

    if (error) {
        return (
            <div className="min-h-screen flex items-center justify-center p-4">
                <div className="text-center">
                    <p className="text-destructive mb-2">Error: {error}</p>
                    <p className="text-sm text-muted-foreground">Verifica que el enlace de acceso sea correcto.</p>
                </div>
            </div>
        )
    }

    const primaryLoan = loans.find((l) => l.status === "ACTIVE") ?? loans[0]

    return (
        <div className="min-h-screen bg-background">
            <WelcomeHeader client={client} />
            <main className="mx-auto max-w-4xl px-4 py-8 md:px-6 md:py-12">
                <PaymentResultAlert />
                <LoanSummary loan={primaryLoan} />
                <div className="mt-8">
                    <LoanProgress loan={primaryLoan} />
                </div>
                <div className="mt-8 grid gap-8 md:grid-cols-2">
                    <PaymentHistory loan={primaryLoan} />
                    <RecentTransactions loanId={primaryLoan?.id} />
                </div>
            </main>
        </div>
    )
}

export default function PortalClient() {
    const searchParams = useSearchParams()
    const token = searchParams.get("token")

    return (
        <ClientPortalProvider token={token}>
            <PortalContent />
        </ClientPortalProvider>
    )
}
