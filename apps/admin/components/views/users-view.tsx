"use client"

import { mockUsers } from "@/lib/mock-data"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { UserCog, Mail, Phone, Calendar } from "lucide-react"

export function UsersView() {
  const roleLabels = {
    super_admin: "Super Admin",
    admin: "Admin",
    collector: "Collector",
    support: "Support",
  }

  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <UserCog className="w-8 h-8 text-primary" />
          Users Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Users: {mockUsers.length}</p>
      </div>

      {/* Users Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {mockUsers.map((user) => (
          <Card key={user.id} className="p-6 hover:shadow-lg transition-shadow">
            <div className="space-y-4">
              {/* Name & Status */}
              <div className="flex items-start justify-between">
                <div>
                  <h3 className="text-lg font-semibold text-foreground">{user.name}</h3>
                  <p className="text-sm text-primary mt-1">{roleLabels[user.role]}</p>
                </div>
                <Badge variant={user.status === "active" ? "default" : "secondary"}>{user.status}</Badge>
              </div>

              {/* Contact Info */}
              <div className="space-y-2 text-sm">
                <div className="flex items-center gap-2 text-foreground/70">
                  <Mail className="w-4 h-4" />
                  {user.email}
                </div>
                <div className="flex items-center gap-2 text-foreground/70">
                  <Phone className="w-4 h-4" />
                  {user.phone}
                </div>
                <div className="flex items-center gap-2 text-foreground/70">
                  <Calendar className="w-4 h-4" />
                  Joined: {new Date(user.createdAt).toLocaleDateString()}
                </div>
              </div>

              {/* Additional Info */}
              <div className="pt-4 border-t border-border space-y-2 text-sm">
                <div className="flex justify-between">
                  <span className="text-foreground/60">Department</span>
                  <span className="font-medium text-foreground">{user.department}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-foreground/60">Last Login</span>
                  <span className="text-foreground">{new Date(user.lastLogin).toLocaleDateString()}</span>
                </div>
              </div>
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
