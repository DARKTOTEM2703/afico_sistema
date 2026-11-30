"use client"

import { MapPin, Phone, ChevronRight, Navigation } from "lucide-react"
import { cn } from "@/lib/utils"

export interface Client {
  id: string
  loanId?: string
  name: string
  address: string
  phone?: string
  status: "atrasado" | "al_corriente" | "pagado"
  amountDue: number
  nextPaymentDate?: string
  geoLat?: number | null
  geoLng?: number | null
  installmentNumber?: number
  totalInstallments?: number
}

interface ClientCardProps {
  client: Client
  onRegisterPayment: (client: Client) => void
  onViewDetails: (client: Client) => void
}

export function ClientCard({ client, onRegisterPayment, onViewDetails }: ClientCardProps) {
  const isLate = client.status === "atrasado"

  return (
    <div className="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden">
      <div className="p-4 pb-3">
        <div className="flex items-start justify-between mb-3">
          <div className="flex-1 pr-3">
            <button
              type="button"
              onClick={() => onViewDetails(client)}
              className="text-left group"
            >
              <h3 className="font-semibold text-[var(--color-afico-navy)] text-lg group-hover:underline">
                {client.name}
              </h3>
            </button>
            <div className="flex items-center gap-1 text-gray-500 text-sm mt-1">
              <MapPin className="w-4 h-4 shrink-0" />
              <span>{client.address}</span>
            </div>
            {client.phone && (
              <div className="flex items-center gap-1 text-gray-500 text-sm mt-1">
                <Phone className="w-4 h-4 shrink-0" />
                <span>{client.phone}</span>
              </div>
            )}
          </div>
          <span
            className={cn(
              "shrink-0 px-3 py-1 rounded-full text-xs font-semibold uppercase tracking-wide whitespace-nowrap",
              isLate
                ? "bg-[var(--color-afico-red)] text-white"
                : "bg-[var(--color-afico-green)] text-white"
            )}
          >
            {isLate ? "Atrasado" : "Al corriente"}
          </span>
        </div>

        <div className="flex items-center justify-between pt-3 border-t border-gray-100 mb-4">
          <div>
            <p className="text-xs text-gray-500 uppercase tracking-wide">Monto a cobrar</p>
            <p className="text-2xl font-bold text-[var(--color-afico-navy)]">
              ${client.amountDue.toLocaleString("es-MX", { minimumFractionDigits: 2 })}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <a
            href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(client.address)}`}
            target="_blank"
            rel="noopener noreferrer"
            className="bg-[var(--color-afico-navy)] hover:bg-[var(--color-afico-navy)]/90 text-white font-semibold px-3 py-3 rounded-lg transition-colors flex items-center justify-center gap-2 min-h-[48px] text-sm"
          >
            <Navigation className="w-4 h-4" />
            <span>Ubicación</span>
          </a>
          <button
            type="button"
            onClick={() => onRegisterPayment(client)}
            className="bg-[var(--color-afico-gold)] hover:bg-[var(--color-afico-gold-dark)] text-[var(--color-afico-navy)] font-bold px-3 py-3 rounded-lg transition-colors flex items-center justify-center gap-2 min-h-[48px] text-sm"
          >
            <ChevronRight className="w-4 h-4" />
            <span>Registrar</span>
          </button>
        </div>
      </div>
    </div>
  )
}
