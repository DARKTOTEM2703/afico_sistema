"use client"

import { useState } from "react"
import { MapPin, AlertTriangle, ChevronDown } from "lucide-react"
import { mockCollectors, mockMapPins } from "@/lib/mock-data"

export function MapaAuditoriaView() {
  const [selectedCollector, setSelectedCollector] = useState<string | null>(null)

  return (
    <div className="flex h-screen bg-white">
      {/* Main Map Area */}
      <div className="flex-1 relative bg-gradient-to-br from-slate-50 to-slate-100">
        {/* Map Placeholder - Leaflet style */}
        <div className="w-full h-full relative overflow-hidden">
          {/* Map Background */}
          <svg className="w-full h-full" viewBox="0 0 1200 700" preserveAspectRatio="xMidYMid slice">
            {/* Map background tiles */}
            <defs>
              <pattern id="mapPattern" x="0" y="0" width="40" height="40" patternUnits="userSpaceOnUse">
                <rect width="40" height="40" fill="#e0e7ff" />
                <path d="M0,0 L40,40 M40,0 L0,40" stroke="#c7d2fe" strokeWidth="0.5" />
              </pattern>
            </defs>
            <rect width="1200" height="700" fill="url(#mapPattern)" />
            {/* Light grid overlay */}
            <g stroke="#d1d5db" strokeWidth="0.5" opacity="0.3">
              {Array.from({ length: 31 }).map((_, i) => (
                <line key={`v${i}`} x1={i * 40} y1="0" x2={i * 40} y2="700" />
              ))}
              {Array.from({ length: 18 }).map((_, i) => (
                <line key={`h${i}`} x1="0" y1={i * 40} x2="1200" y2={i * 40} />
              ))}
            </g>

            {/* City boundaries (decorative) */}
            <rect x="100" y="150" width="1000" height="450" fill="none" stroke="#9ca3af" strokeWidth="2" strokeDasharray="5,5" opacity="0.5" />
            <text x="120" y="180" fontSize="14" fill="#6b7280" fontWeight="bold">
              Mexico City
            </text>

            {/* Map Pins and Lines */}
            {mockMapPins.map((pin) => {
              const scale = 1000 // Scale to SVG coordinates
              const x = (pin.longitude + 99.2) * scale
              const y = (20 - pin.latitude) * scale

              if (pin.type === "registered") {
                return (
                  <g key={pin.id}>
                    {/* Blue pin for registered address */}
                    <circle cx={x} cy={y} r="8" fill="#3B82F6" stroke="white" strokeWidth="2" />
                    <circle cx={x} cy={y} r="12" fill="none" stroke="#3B82F6" strokeWidth="1" opacity="0.3" />
                  </g>
                )
              }

              if (pin.type === "payment") {
                return (
                  <g key={pin.id}>
                    {/* Green dot for payment location */}
                    <circle cx={x} cy={y} r="6" fill="#22C55E" stroke="white" strokeWidth="2" />
                    <circle cx={x} cy={y} r="10" fill="none" stroke="#22C55E" strokeWidth="1" opacity="0.3" />
                  </g>
                )
              }

              if (pin.type === "fraud_alert") {
                // Draw red line connecting registered and payment locations
                const registeredPin = mockMapPins.find((p) => p.type === "registered" && p.clientName === pin.clientName)
                if (registeredPin) {
                  const x1 = (registeredPin.longitude + 99.2) * scale
                  const y1 = (20 - registeredPin.latitude) * scale
                  return (
                    <g key={pin.id}>
                      {/* Red alert line */}
                      <line x1={x1} y1={y1} x2={x} y2={y} stroke="#EF4444" strokeWidth="2.5" strokeDasharray="5,3" opacity="0.8" />
                      {/* Alert markers */}
                      <circle cx={(x1 + x) / 2} cy={(y1 + y) / 2} r="5" fill="none" stroke="#EF4444" strokeWidth="2" opacity="0.8" />
                    </g>
                  )
                }
              }

              return null
            })}
          </svg>

          {/* Map Controls */}
          <div className="absolute bottom-4 left-4 flex flex-col gap-2 bg-white rounded-lg shadow-lg overflow-hidden border border-slate-200">
            <button className="p-2 hover:bg-slate-100 text-slate-700 font-bold text-lg w-10 h-10 flex items-center justify-center">
              +
            </button>
            <div className="w-px bg-slate-200" />
            <button className="p-2 hover:bg-slate-100 text-slate-700 font-bold text-lg w-10 h-10 flex items-center justify-center">
              −
            </button>
          </div>

          {/* Legend */}
          <div className="absolute top-4 right-4 bg-white rounded-lg shadow-lg p-4 border border-slate-200 max-w-xs">
            <h3 className="font-bold text-slate-900 mb-3 text-sm">Leyenda del Mapa</h3>
            <div className="space-y-2 text-sm">
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#3B82F6] rounded-full" />
                <span className="text-slate-600">Dirección Registrada (Cliente)</span>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-3 h-3 bg-[#22C55E] rounded-full" />
                <span className="text-slate-600">Ubicación de Pago (Hoy)</span>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-0.5 h-4 bg-[#EF4444]" />
                <span className="text-slate-600">Alerta de Fraude</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Right Sidebar - Corte de Caja */}
      <div className="w-96 bg-white border-l border-slate-200 flex flex-col">
        {/* Header */}
        <div className="p-6 border-b border-slate-200">
          <h2 className="text-xl font-bold text-[#0B2B48]">Corte de Caja</h2>
          <p className="text-xs text-slate-500 mt-1">Hoy: 8 de Enero, 2025</p>
        </div>

        {/* Collectors List */}
        <div className="flex-1 overflow-y-auto">
          {mockCollectors.map((collector) => (
            <div
              key={collector.id}
              className={`border-b border-slate-100 transition-all duration-200 ${
                selectedCollector === collector.id ? "bg-slate-50" : "hover:bg-slate-50/50"
              }`}
            >
              <button
                onClick={() => setSelectedCollector(selectedCollector === collector.id ? null : collector.id)}
                className="w-full p-4 text-left"
              >
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <h3 className="font-semibold text-slate-900">{collector.name}</h3>
                    <div className="flex items-center gap-2 mt-1">
                      <span
                        className={`px-2 py-1 rounded-full text-xs font-medium ${
                          collector.status === "en_ruta"
                            ? "bg-[#22C55E]/10 text-[#22C55E]"
                            : "bg-[#EAB308]/10 text-[#EAB308]"
                        }`}
                      >
                        {collector.status === "en_ruta" ? "En Ruta" : "Cierre Pendiente"}
                      </span>
                    </div>
                  </div>
                  <ChevronDown
                    className={`w-5 h-5 text-slate-400 transition-transform ${
                      selectedCollector === collector.id ? "rotate-180" : ""
                    }`}
                  />
                </div>

                {/* Summary Line */}
                <div className="mt-3 grid grid-cols-2 gap-2 text-sm">
                  <div className="bg-slate-50 rounded-lg p-2">
                    <p className="text-slate-600 text-xs font-medium">Efectivo</p>
                    <p className="font-bold text-slate-900 text-sm">
                      ${collector.totalCashCollected.toLocaleString("es-MX")}
                    </p>
                  </div>
                  <div className="bg-slate-50 rounded-lg p-2">
                    <p className="text-slate-600 text-xs font-medium">Stripe</p>
                    <p className="font-bold text-slate-900 text-sm">
                      ${collector.totalStripeCollected.toLocaleString("es-MX")}
                    </p>
                  </div>
                </div>
              </button>

              {/* Expanded Content */}
              {selectedCollector === collector.id && (
                <div className="border-t border-slate-100 bg-slate-50/50 p-4 space-y-3">
                  {/* Contact Info */}
                  <div className="space-y-1 text-xs">
                    <p className="text-slate-600">
                      <span className="font-medium">Email:</span> {collector.email}
                    </p>
                    <p className="text-slate-600">
                      <span className="font-medium">Teléfono:</span> {collector.phone}
                    </p>
                    <p className="text-slate-600">
                      <span className="font-medium">Actualizado:</span> {new Date(collector.lastUpdated).toLocaleTimeString("es-MX")}
                    </p>
                  </div>

                  <div className="pt-2 border-t border-slate-200" />

                  {/* Collections Today */}
                  <div>
                    <p className="font-semibold text-slate-900 text-sm mb-2">Cobros de Hoy</p>
                    <div className="space-y-1 max-h-40 overflow-y-auto">
                      {collector.collectionsToday.map((collection) => (
                        <div key={collection.id} className="flex justify-between items-center text-xs bg-white rounded px-2 py-1.5">
                          <span className="text-slate-600">{collection.paymentMethod === "cash" ? "💵 Efectivo" : "💳 Stripe"}</span>
                          <span className="font-semibold text-slate-900">
                            ${collection.amount.toLocaleString("es-MX")}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>

                  {/* Total Summary */}
                  <div className="bg-white rounded-lg p-3 border border-slate-200">
                    <div className="flex justify-between items-center mb-2">
                      <span className="text-slate-600 text-sm">Total Hoy:</span>
                      <span className="font-bold text-[#0B2B48] text-lg">
                        ${(collector.totalCashCollected + collector.totalStripeCollected).toLocaleString("es-MX")}
                      </span>
                    </div>
                  </div>

                  {/* Action Button */}
                  {collector.status === "cierre_pendiente" && (
                    <button className="w-full bg-[#E6A65D] hover:bg-[#E6A65D]/90 text-white font-semibold py-2 px-4 rounded-lg transition-colors flex items-center justify-center gap-2">
                      <AlertTriangle className="w-4 h-4" />
                      Completar Cierre
                    </button>
                  )}
                </div>
              )}
            </div>
          ))}
        </div>

        {/* Footer Summary */}
        <div className="p-4 border-t border-slate-200 bg-slate-50">
          <div className="space-y-2 text-sm mb-4">
            <div className="flex justify-between">
              <span className="text-slate-600">Total Efectivo:</span>
              <span className="font-bold text-slate-900">
                ${mockCollectors.reduce((acc, c) => acc + c.totalCashCollected, 0).toLocaleString("es-MX")}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Total Stripe:</span>
              <span className="font-bold text-slate-900">
                ${mockCollectors.reduce((acc, c) => acc + c.totalStripeCollected, 0).toLocaleString("es-MX")}
              </span>
            </div>
          </div>
          <div className="bg-white rounded-lg p-3 border border-[#E6A65D]/20">
            <p className="text-xs text-slate-600 mb-1">Gran Total del Día</p>
            <p className="text-2xl font-bold text-[#E6A65D]">
              ${(
                mockCollectors.reduce((acc, c) => acc + c.totalCashCollected + c.totalStripeCollected, 0)
              ).toLocaleString("es-MX")}
            </p>
          </div>
        </div>
      </div>
    </div>
  )
}
