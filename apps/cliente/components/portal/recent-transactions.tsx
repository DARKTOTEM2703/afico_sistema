"use client"

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"

export default function RecentTransactions() {
  const transactions = [
    { id: 1, date: "Jan 06", type: "Cash Payment", amount: "$136", status: "completed" },
    { id: 2, date: "Jan 05", type: "Stripe Payment", amount: "$136", status: "completed" },
    { id: 3, date: "Dec 20", type: "Stripe Payment", amount: "$136", status: "completed" },
    { id: 4, date: "Dec 10", type: "Cash Payment", amount: "$136", status: "completed" },
  ]

  return (
    <Card className="border border-border bg-card">
      <CardHeader>
        <CardTitle className="text-lg">Recent Transactions</CardTitle>
      </CardHeader>
      <CardContent>
        <div className="space-y-3">
          {transactions.map((transaction) => (
            <div
              key={transaction.id}
              className="flex items-center justify-between border-b border-border py-3 last:border-0"
            >
              <div className="flex-1">
                <p className="text-sm font-medium text-foreground">
                  {transaction.date} - {transaction.type}
                </p>
              </div>
              <p className="font-semibold text-[oklch(0.55_0.15_164)]">{transaction.amount}</p>
            </div>
          ))}
        </div>
      </CardContent>
    </Card>
  )
}
