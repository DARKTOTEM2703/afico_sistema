"use client"

import { useState } from "react"
import { AficoHeader } from "@/components/afico/header"
import { ClientCard, type Client } from "@/components/afico/client-card"
import { BottomNav } from "@/components/afico/bottom-nav"
import { LoanDetailSheet } from "@/components/afico/loan-detail-sheet"
import { Calendar, TrendingUp } from "lucide-react"

// Mock data for clients
const mockClients: Client[] = [
  {
    id: "1",
    name: "María López",
    address: "C. 54 x 37, Centro",
    phone: "999 000 0000",
    status: "atrasado",
    amountDue: 150.0,
    nextPaymentDate: "Hoy",
  },
  {
    id: "2",
    name: "Carlos Hernández",
    address: "Av. Itzáes 234, Col. García Ginerés",
    phone: "999 000 0000",
    status: "al_corriente",
    amountDue: 200.0,
    nextPaymentDate: "Hoy",
  },
  {
    id: "3",
    name: "Ana Rodríguez",
    address: "C. 60 x 45, Francisco de Montejo",
    phone: "999 000 0000",
    status: "al_corriente",
    amountDue: 175.0,
    nextPaymentDate: "Hoy",
  },
  {
    id: "4",
    name: "José García",
    address: "C. 21 x 30, Col. México",
    phone: "999 000 0000",
    status: "atrasado",
    amountDue: 250.0,
    nextPaymentDate: "Hoy",
  },
  {
    id: "5",
    name: "Laura Martínez",
    address: "Av. Cupules 89, Col. Chuburná",
    phone: "999 000 0000",
    status: "al_corriente",
    amountDue: 125.0,
    nextPaymentDate: "Hoy",
  },
]

export default function CollectorApp() {
  const [activeTab, setActiveTab] = useState<"home" | "map" | "wallet" | "profile">("home")
  const [selectedClient, setSelectedClient] = useState<Client | null>(null)
  const [isDetailOpen, setIsDetailOpen] = useState(false)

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

  const handleFullPayment = () => {
    alert("Pago completo registrado")
    handleCloseDetail()
  }

  const handlePartialPayment = () => {
    alert("Ingresa el monto del pago parcial")
  }

  const handleNoPayment = () => {
    alert("Incidencia registrada")
    handleCloseDetail()
  }

  const todayDate = new Date().toLocaleDateString("es-MX", {
    weekday: "long",
    day: "numeric",
    month: "long",
  })

  const totalToCollect = mockClients.reduce((sum, c) => sum + c.amountDue, 0)
  const clientsWithDelay = mockClients.filter((c) => c.status === "atrasado").length

  return (
    <div className="min-h-screen bg-gray-50 max-w-[430px] mx-auto relative">
      {/* Header */}
      <AficoHeader userName="Juan" />

      {/* Main Content */}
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
                {mockClients.length}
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
          {mockClients.map((client) => (
            <ClientCard
              key={client.id}
              client={client}
              onRegisterPayment={handleRegisterPayment}
              onViewDetails={handleViewDetails}
            />
          ))}
        </div>
      </main>

      {/* Bottom Navigation */}
      <BottomNav activeTab={activeTab} onTabChange={setActiveTab} />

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
