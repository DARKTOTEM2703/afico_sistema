"use client"

import { mockClients } from "@/lib/mock-data"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { Users, Mail, Phone, MapPin } from "lucide-react"

export function ClientsView() {
  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <Users className="w-8 h-8 text-primary" />
          Clients Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Clients: {mockClients.length}</p>
      </div>

      {/* Clients Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        {mockClients.map((client) => (
          <Card key={client.id} className="p-6 hover:shadow-lg transition-shadow">
            <div className="space-y-4">
              {/* Name & Status */}
              <div className="flex items-start justify-between">
                <div>
                  <h3 className="text-lg font-semibold text-foreground">{client.name}</h3>
                  <p className="text-sm text-foreground/60 mt-1">{client.id}</p>
                </div>
                <Badge
                  variant={
                    client.status === "active" ? "default" : client.status === "inactive" ? "secondary" : "destructive"
                  }
                >
                  {client.status}
                </Badge>
              </div>

              {/* Contact Info */}
              <div className="space-y-2 text-sm">
                <div className="flex items-center gap-2 text-foreground/70">
                  <Mail className="w-4 h-4" />
                  {client.email}
                </div>
                <div className="flex items-center gap-2 text-foreground/70">
                  <Phone className="w-4 h-4" />
                  {client.phone}
                </div>
                <div className="flex items-center gap-2 text-foreground/70">
                  <MapPin className="w-4 h-4" />
                  {client.city}
                </div>
              </div>

              {/* Stats */}
              <div className="pt-4 border-t border-border space-y-2">
                <div className="flex justify-between text-sm">
                  <span className="text-foreground/60">Total Loans</span>
                  <span className="font-semibold text-foreground">{client.totalLoans}</span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-foreground/60">Total Borrowed</span>
                  <span className="font-semibold text-primary">${client.totalBorrowed.toLocaleString()}</span>
                </div>
              </div>
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
