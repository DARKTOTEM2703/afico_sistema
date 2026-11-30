"use client"

import { useEffect, useState } from "react"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { Users, Mail, Phone, MapPin } from "lucide-react"
import { businessApi } from "@/lib/services/business-api.service"

export function ClientsView() {
  const [clients, setClients] = useState<any[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchClients = async () => {
      try {
        const data = await businessApi.clients.getAll()
        setClients(data)
      } catch (error) {
        console.error("Error fetching clients:", error)
      } finally {
        setLoading(false)
      }
    }

    fetchClients()
  }, [])

  if (loading) {
    return <div className="p-8">Cargando clientes...</div>
  }

  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <Users className="w-8 h-8 text-primary" />
          Clients Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Clients: {clients.length}</p>
      </div>

      {/* Clients Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {clients.map((client: any) => (
          <Card key={client.id} className="p-6 hover:shadow-lg transition-shadow">
            <div className="space-y-4">
              {/* Name */}
              <div>
                <h3 className="text-lg font-semibold text-foreground">{client.fullName}</h3>
                {client.rfc && <p className="text-xs text-muted-foreground">RFC: {client.rfc}</p>}
              </div>

              {/* Contact Info */}
              <div className="space-y-2">
                <div className="flex items-center gap-2 text-sm text-foreground/70">
                  <Mail className="w-4 h-4" />
                  <span>{client.email}</span>
                </div>
                <div className="flex items-center gap-2 text-sm text-foreground/70">
                  <Phone className="w-4 h-4" />
                  <span>{client.phoneNumber}</span>
                </div>
                {client.address && (
                  <div className="flex items-center gap-2 text-sm text-foreground/70">
                    <MapPin className="w-4 h-4" />
                    <span className="line-clamp-2">{client.address}</span>
                  </div>
                )}
              </div>

              {/* GPS Location */}
              {client.geoLat && client.geoLng && (
                <div className="text-xs text-foreground/50 pt-2 border-t">
                  <p>GPS: {client.geoLat.toFixed(6)}, {client.geoLng.toFixed(6)}</p>
                </div>
              )}

              {/* Timestamps */}
              {client.createdAt && (
                <div className="text-xs text-foreground/50">
                  <p>Cliente desde: {new Date(client.createdAt).toLocaleDateString('es-MX')}</p>
                </div>
              )}
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
