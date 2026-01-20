"use client"

import { Card, CardContent } from "@/components/ui/card"
import { Button } from "@/components/ui/button"
import { CreditCard } from "lucide-react"

export default function LoanSummary() {
  return (
    <Card className="border border-border bg-card">
      <CardContent className="p-8">
        <div className="space-y-6">
          {/* Status */}
          <div>
            <p className="text-sm font-medium text-muted-foreground">Next Payment Due</p>
            <p className="mt-1 text-lg font-semibold text-foreground">Today</p>
          </div>

          {/* Amount - Large and Bold */}
          <div>
            <p className="text-5xl font-bold text-[oklch(0.55_0.15_164)]">$136.00</p>
          </div>

          {/* Pay Now Button */}
          <Button size="lg" className="w-full bg-[oklch(0.55_0.15_164)] text-white hover:bg-[oklch(0.50_0.15_164)]">
            <CreditCard className="mr-2 h-5 w-5" />
            PAY NOW via Stripe
          </Button>
        </div>
      </CardContent>
    </Card>
  )
}
