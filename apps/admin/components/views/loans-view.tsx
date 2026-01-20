"use client"

import { mockLoans } from "@/lib/mock-data"
import { Card } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { CreditCard } from "lucide-react"

export function LoansView() {
  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <CreditCard className="w-8 h-8 text-primary" />
          Loans Management
        </h1>
        <p className="text-foreground/60 mt-2">Total Loans: {mockLoans.length}</p>
      </div>

      {/* Loans Table */}
      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="bg-muted border-b border-border">
              <tr>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Client</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Loan Amount</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Daily Payment</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Term</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Total Paid</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Pending</th>
                <th className="px-6 py-3 text-left text-sm font-semibold text-foreground">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {mockLoans.map((loan) => (
                <tr key={loan.id} className="hover:bg-muted/30 transition-colors">
                  <td className="px-6 py-4">
                    <div>
                      <p className="font-medium text-foreground">{loan.clientName}</p>
                      <p className="text-xs text-foreground/60">{loan.id}</p>
                    </div>
                  </td>
                  <td className="px-6 py-4 text-foreground font-semibold">${loan.loanAmount.toLocaleString()}</td>
                  <td className="px-6 py-4 text-foreground">${loan.dailyPayment}</td>
                  <td className="px-6 py-4 text-foreground">{loan.term} days</td>
                  <td className="px-6 py-4 text-primary font-semibold">${loan.totalPaid.toLocaleString()}</td>
                  <td className="px-6 py-4 text-destructive font-semibold">${loan.pendingBalance.toLocaleString()}</td>
                  <td className="px-6 py-4">
                    <Badge
                      variant={
                        loan.status === "active" ? "default" : loan.status === "completed" ? "secondary" : "destructive"
                      }
                    >
                      {loan.status}
                    </Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  )
}
