"use client"

import { useSearchParams } from "next/navigation"
import { ClientPortalProvider, useClientPortal } from "@/lib/contexts/ClientPortalContext"
import WelcomeHeader from "@/components/portal/welcome-header"
import LoanSummary from "@/components/portal/loan-summary"
import LoanProgress from "@/components/portal/loan-progress"
import PaymentHistory from "@/components/portal/payment-history"
import RecentTransactions from "@/components/portal/recent-transactions"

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
                <LoanSummary loan={primaryLoan} />
                <div className="mt-8">
                    <LoanProgress loan={primaryLoan} />
                </div>
                <div className="mt-8 grid gap-8 md:grid-cols-2">
                    <PaymentHistory loan={primaryLoan} />
                    <RecentTransactions />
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
