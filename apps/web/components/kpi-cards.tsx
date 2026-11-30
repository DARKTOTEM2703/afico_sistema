"use client"

import { TrendingUp, AlertCircle, Calendar } from "lucide-react"

interface KPICardsProps {
  totalPaid: number
  pendingBalance: number
  nextPaymentDue: string
}

export function KPICards({ totalPaid, pendingBalance, nextPaymentDue }: KPICardsProps) {
  return (
    <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
      {/* Total Paid */}
      <div className="bg-card border border-border rounded-lg p-6 shadow-md hover:shadow-lg transition-shadow">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-sm font-medium text-muted-foreground mb-2">Total Paid</p>
            <p className="text-3xl font-bold text-emerald-500">${totalPaid.toLocaleString()}</p>
          </div>
          <div className="p-3 bg-emerald-500/10 rounded-lg">
            <TrendingUp className="w-6 h-6 text-emerald-500" />
          </div>
        </div>
        <div className="mt-4 pt-4 border-t border-border">
          <p className="text-xs text-muted-foreground">Payment Progress</p>
          <div className="w-full bg-muted rounded-full h-2 mt-2">
            <div className="bg-emerald-500 h-2 rounded-full" style={{ width: `${(totalPaid / 8000) * 100}%` }} />
          </div>
        </div>
      </div>

      {/* Pending Balance */}
      <div className="bg-card border border-border rounded-lg p-6 shadow-md hover:shadow-lg transition-shadow">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-sm font-medium text-muted-foreground mb-2">Pending Balance</p>
            <p className="text-3xl font-bold text-rose-500">${pendingBalance.toLocaleString()}</p>
          </div>
          <div className="p-3 bg-rose-500/10 rounded-lg">
            <AlertCircle className="w-6 h-6 text-rose-500" />
          </div>
        </div>
        <div className="mt-4 pt-4 border-t border-border">
          <p className="text-xs text-muted-foreground">Outstanding</p>
          <p className="text-sm font-semibold text-foreground mt-1">
            {((pendingBalance / 8000) * 100).toFixed(1)}% remaining
          </p>
        </div>
      </div>

      {/* Next Payment Due */}
      <div className="bg-card border border-border rounded-lg p-6 shadow-md hover:shadow-lg transition-shadow">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-sm font-medium text-muted-foreground mb-2">Next Payment Due</p>
            <p className="text-2xl font-bold text-primary">{nextPaymentDue}</p>
          </div>
          <div className="p-3 bg-primary/10 rounded-lg">
            <Calendar className="w-6 h-6 text-primary" />
          </div>
        </div>
        <div className="mt-4 pt-4 border-t border-border">
          <p className="text-xs text-muted-foreground">Amount Due</p>
          <p className="text-lg font-bold text-foreground mt-1">$136.00</p>
        </div>
      </div>
    </div>
  )
}
