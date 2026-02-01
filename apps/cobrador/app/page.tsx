"use client"

import { useState, useEffect } from "react"
import { AficoHeader } from "@/components/afico/header"
import { ClientCard, type Client } from "@/components/afico/client-card"
import { BottomNav } from "@/components/afico/bottom-nav"
import { LoanDetailSheet } from "@/components/afico/loan-detail-sheet"
import { MapView } from "@/components/afico/views/map-view"
import { WalletView } from "@/components/afico/views/wallet-view"
import { ProfileView } from "@/components/afico/views/profile-view"
import { NotificationsPanel } from "@/components/afico/notifications-panel"
import { Calendar, TrendingUp, Bell } from "lucide-react"
import { loanService } from "@/lib/services/loan.service"
import type { LoanResponse } from "@/lib/types/api.types"

function loanToClient(loan: LoanResponse): Client {
  const amountDue = loan.remainingBalance ?? loan.principalAmount ?? 0
  const isOverdue = loan.status === "OVERDUE"
  return {
    id: String(loan.id),
    name: loan.clientName || `Cliente ${String(loan.clientId).slice(0, 8)}`,
    address: loan.clientAddress || "Sin dirección",
    status: isOverdue ? "atrasado" : "al_corriente",
    amountDue,
    nextPaymentDate: "Hoy",
    loanId: String(loan.id),
  }
}


export default function CollectorApp() {
  const [activeTab, setActiveTab] = useState<"home" | "map" | "wallet" | "profile">("home")
  const [selectedClient, setSelectedClient] = useState<Client | null>(null)
  const [isDetailOpen, setIsDetailOpen] = useState(false)
  const [isNotificationsOpen, setIsNotificationsOpen] = useState(false)
  const [clients, setClients] = useState<Client[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [mounted, setMounted] = useState(false)
  const [todayDate, setTodayDate] = useState("")

  useEffect(() => {
    setMounted(true)
    setTodayDate(new Date().toLocaleDateString("es-MX", {
      weekday: "long",
      day: "numeric",
      month: "long",
    }))
  }, [])

  useEffect(() => {
    loanService.getAllLoans()
      .then((loans) => setClients(loans.filter((l) => l.status === "ACTIVE").map(loanToClient)))
      .catch((e) => setError(e instanceof Error ? e.message : "Error al cargar"))
      .finally(() => setLoading(false))
  }, [])

  const handleRegisterPayment = (client: Client) => {
    setSelectedClient(client)
    setIsDetailOpen(true)
  }

  const handleViewDetails = (client: Client) => {
    setSelectedClient(client)
    setIsDetailOpen(true)
  }

  const handleCloseDetail = () => {
    setIsDetailOpen(false)
    setSelectedClient(null)
  }

  const handleFullPayment = async (amount?: number) => {
    if (!selectedClient?.loanId) return
    try {
      await loanService.processPayment(selectedClient.loanId!, {
        amount: amount ?? selectedClient.amountDue,
        paymentMethod: "CASH",
      })
      setClients((prev) => prev.filter((c) => c.id !== selectedClient.id))
      handleCloseDetail()
    } catch (e) {
      alert("Error al registrar pago: " + (e instanceof Error ? e.message : "Error"))
    }
  }

  const handlePartialPayment = () => {
    const amount = prompt("Monto del pago parcial:")
    if (amount && !isNaN(parseFloat(amount))) {
      handleFullPayment(parseFloat(amount))
    }
  }

  const handleNoPayment = () => {
    handleCloseDetail()
  }

  const totalToCollect = clients.reduce((sum, c) => sum + c.amountDue, 0)
  const clientsWithDelay = clients.filter((c) => c.status === "atrasado").length

  // Datos del usuario (consumir del backend)
  const currentUser = {
    name: "Juan",
    zone: "Zona Centro",
  }

  const unreadNotifications = 2 // Este valor debe venir del backend

  if (!mounted) {
    return null
  }

  return (
    <div className="min-h-screen bg-gray-50 max-w-[430px] mx-auto relative md:max-w-[768px] lg:max-w-[1024px]">
      {/* Header */}
      <AficoHeader
        userName={currentUser.name}
        unreadNotifications={unreadNotifications}
        onNotificationsClick={() => setIsNotificationsOpen(true)}
        onMenuClick={() => alert("Menú lateral")}
      />

      {/* Content por tab */}
      {activeTab === "home" && (
        <main className="pb-24 px-4 pt-4">
          {/* Date and Stats */}
          <div className="mb-6">
            <div className="flex items-center gap-2 text-gray-500 text-sm mb-2">
              <Calendar className="w-4 h-4" />
              <span className="capitalize">{todayDate}</span>
            </div>
            <h1 className="text-2xl font-bold text-[var(--color-afico-navy)] mb-4">
              Ruta del Día
            </h1>

            {/* Stats Cards */}
            <div className="grid grid-cols-2 gap-3">
              <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                  <TrendingUp className="w-4 h-4" />
                  Por cobrar hoy
                </div>
                <p className="text-2xl font-bold text-[var(--color-afico-navy)]">
                  ${totalToCollect.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
                </p>
              </div>
              <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                <div className="flex items-center gap-2 text-gray-500 text-xs uppercase tracking-wide mb-1">
                  Clientes
                </div>
                <p className="text-2xl font-bold text-[var(--color-afico-navy)]">
                  {clients.length}
                  {clientsWithDelay > 0 && (
                    <span className="text-sm font-medium text-[var(--color-afico-red)] ml-2">
                      ({clientsWithDelay} atrasados)
                    </span>
                  )}
                </p>
              </div>
            </div>
          </div>

          {/* Client List */}
          <div className="space-y-4">
            {loading && <p className="text-gray-500">Cargando ruta...</p>}
            {error && <p className="text-red-500">Error: {error}</p>}
            {!loading && !error && clients.length === 0 && (
              <p className="text-gray-500">No hay clientes con cobros pendientes hoy.</p>
            )}
            {clients.map((client) => (
              <ClientCard
                key={client.id}
                client={client}
                onRegisterPayment={handleRegisterPayment}
                onViewDetails={handleViewDetails}
              />
            ))}
          </div>
        </main>
      )}

      {activeTab === "map" && (
        <MapView
          clients={clients}
          loading={loading}
          error={error}
          onRegisterPayment={handleRegisterPayment}
          onViewDetails={handleViewDetails}
        />
      )}

      {activeTab === "wallet" && (
        <WalletView clients={clients} />
      )}

      {activeTab === "profile" && (
        <ProfileView onLogout={() => alert("Cerrando sesión...")} />
      )}

      {/* Bottom Navigation */}
      <BottomNav activeTab={activeTab} onTabChange={setActiveTab} />

      {/* Notifications Panel */}
      <NotificationsPanel
        isOpen={isNotificationsOpen}
        onClose={() => setIsNotificationsOpen(false)}
      />

      {/* Loan Detail Sheet */}
      <LoanDetailSheet
        client={selectedClient}
        isOpen={isDetailOpen}
        onClose={handleCloseDetail}
        onFullPayment={handleFullPayment}
        onPartialPayment={handlePartialPayment}
        onNoPayment={handleNoPayment}
      />
    </div>
  )
}
