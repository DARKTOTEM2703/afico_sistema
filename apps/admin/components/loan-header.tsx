"use client"

interface LoanHeaderProps {
  clientName: string
  loanAmount: number
  dailyPayment: number
  term: number
  startDate: string
}

export function LoanHeader({ clientName, loanAmount, dailyPayment, term, startDate }: LoanHeaderProps) {
  const metrics = [
    { label: "Loan Amount", value: `$${loanAmount.toLocaleString()}`, color: "bg-primary" },
    { label: "Daily Payment", value: `$${dailyPayment}`, color: "bg-primary" },
    { label: "Term", value: `${term} Days`, color: "bg-primary" },
    { label: "Start Date", value: startDate, color: "bg-primary" },
  ]

  return (
    <div className="mb-8">
      <h1 className="text-3xl font-bold text-foreground mb-6">
        Client: <span className="text-primary">{clientName}</span>
      </h1>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {metrics.map((metric) => (
          <div key={metric.label} className={`${metric.color} text-primary-foreground rounded-lg p-6 shadow-md`}>
            <p className="text-sm font-medium opacity-90 mb-2">{metric.label}</p>
            <p className="text-2xl font-bold">{metric.value}</p>
          </div>
        ))}
      </div>
    </div>
  )
}
