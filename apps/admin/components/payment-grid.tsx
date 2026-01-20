"use client"

interface PaymentGridProps {
  totalPayments: number
  paidUntil: number
  latePaymentDay?: number
}

export function PaymentGrid({ totalPayments, paidUntil, latePaymentDay = 26 }: PaymentGridProps) {
  const getPaymentStatus = (day: number) => {
    // Paid (Green) - boxes 1-25
    if (day <= paidUntil) {
      return {
        bg: "bg-emerald-500",
        text: "text-white",
        status: "Paid",
      }
    }
    // Late/Mora (Red) - box 26
    if (day === latePaymentDay) {
      return {
        bg: "bg-rose-500",
        text: "text-white",
        status: "Late",
      }
    }
    // Rest Day (Blue) - every 7th box (Sundays)
    if (day % 7 === 0) {
      return {
        bg: "bg-blue-500",
        text: "text-white",
        status: "Rest",
      }
    }
    // Future (Gray) - remaining boxes
    return {
      bg: "bg-muted",
      text: "text-muted-foreground",
      status: "Future",
    }
  }

  // Generate date for each payment (starting from Nov 21, 2024)
  const getPaymentDate = (dayNumber: number) => {
    const startDate = new Date(2024, 10, 21) // Nov 21, 2024
    const paymentDate = new Date(startDate)
    paymentDate.setDate(paymentDate.getDate() + dayNumber - 1)
    return paymentDate.toLocaleDateString("en-US", {
      month: "short",
      day: "numeric",
    })
  }

  return (
    <div className="bg-card border border-border rounded-lg p-8 mb-8">
      <h2 className="text-xl font-bold text-foreground mb-6">Payment Schedule Grid (80 Days)</h2>

      {/* Legend */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-8 pb-6 border-b border-border">
        <div className="flex items-center gap-3">
          <div className="w-4 h-4 bg-emerald-500 rounded" />
          <span className="text-sm text-foreground">Paid (1-25)</span>
        </div>
        <div className="flex items-center gap-3">
          <div className="w-4 h-4 bg-rose-500 rounded" />
          <span className="text-sm text-foreground">Late/Mora (26)</span>
        </div>
        <div className="flex items-center gap-3">
          <div className="w-4 h-4 bg-blue-500 rounded" />
          <span className="text-sm text-foreground">Rest Day (Every Sunday)</span>
        </div>
        <div className="flex items-center gap-3">
          <div className="w-4 h-4 bg-muted rounded" />
          <span className="text-sm text-foreground">Future</span>
        </div>
      </div>

      {/* Payment Grid - 7 columns (week) */}
      <div className="grid grid-cols-7 gap-3">
        {Array.from({ length: totalPayments }).map((_, index) => {
          const dayNumber = index + 1
          const status = getPaymentStatus(dayNumber)
          const date = getPaymentDate(dayNumber)

          return (
            <div
              key={dayNumber}
              className={`${status.bg} ${status.text} rounded-lg p-4 text-center shadow-sm hover:shadow-md transition-shadow cursor-pointer group`}
            >
              <div className="font-bold text-lg">{dayNumber}</div>
              <div className="text-xs mt-1 opacity-80">{date}</div>
              <div className="text-xs mt-2 font-semibold opacity-70 group-hover:opacity-100 transition-opacity">
                {status.status}
              </div>
            </div>
          )
        })}
      </div>

      {/* Grid Info */}
      <div className="mt-8 pt-6 border-t border-border">
        <p className="text-sm text-muted-foreground">
          Total Payment Days: <span className="font-semibold text-foreground">{totalPayments}</span>
        </p>
      </div>
    </div>
  )
}
