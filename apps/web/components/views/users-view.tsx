"use client"

import { useEffect, useState } from "react"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { UserCog, Mail, Phone } from "lucide-react"
import { businessApi } from "@/lib/services/business-api.service"

export function UsersView() {
  const [users, setUsers] = useState<any[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const fetchUsers = async () => {
      try {
        const data = await businessApi.users.getAll()
        setUsers(data)
      } catch (error) {
        console.error("Error fetching users:", error)
      } finally {
        setLoading(false)
      }
    }

    fetchUsers()
  }, [])

  if (loading) {
    return <div className="p-8">Cargando usuarios...</div>
  }

  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <UserCog className="w-8 h-8 text-primary" />
          Users Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Users: {users.length}</p>
      </div>

      {/* Users Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {users.map((user: any) => (
          <Card key={user.id} className="p-6 hover:shadow-lg transition-shadow">
            <div className="space-y-4">
              {/* Name & Status */}
              <div className="flex items-start justify-between">
                <div>
                  <h3 className="text-lg font-semibold text-foreground">{user.fullName}</h3>
                  <p className="text-sm text-primary mt-1">{user.role}</p>
                </div>
                <Badge variant={user.status === "ACTIVE" ? "default" : "secondary"}>{user.status}</Badge>
              </div>

              {/* Contact Info */}
              <div className="space-y-2">
                <div className="flex items-center gap-2 text-sm text-foreground/70">
                  <Mail className="w-4 h-4" />
                  <span>{user.email}</span>
                </div>
                {user.phoneNumber && (
                  <div className="flex items-center gap-2 text-sm text-foreground/70">
                    <Phone className="w-4 h-4" />
                    <span>{user.phoneNumber}</span>
                  </div>
                )}
              </div>

              {/* Timestamps */}
              <div className="text-xs text-foreground/50 pt-2 border-t">
                <p>Created: {new Date(user.createdAt).toLocaleDateString('es-MX')}</p>
                {user.lastLogin && <p>Last login: {new Date(user.lastLogin).toLocaleDateString('es-MX')}</p>}
              </div>
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
