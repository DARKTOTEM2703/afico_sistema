import { Phone, MapPin, AlertCircle } from "lucide-react"
import { Button } from "@/components/ui/button"

export function ActiveClientCard() {
  return (
    <div className="bg-white rounded-lg border border-gray-200 shadow-sm p-4">
      {/* Client Info */}
      <div className="mb-4 pb-4 border-b border-gray-200">
        <h2 className="text-lg font-bold text-gray-900 mb-3">Fabian Alfredo</h2>

        <div className="space-y-2 text-sm text-gray-600">
          <div className="flex items-start gap-2">
            <MapPin size={16} className="mt-0.5 flex-shrink-0 text-gray-400" />
            <span>Calle Principal 123, Apt 4B</span>
          </div>

          <div className="flex items-center gap-2">
            <Phone size={16} className="flex-shrink-0 text-gray-400" />
            <span>+1 (999) 000-0000</span>
          </div>
        </div>
      </div>

      {/* Loan Status */}
      <div className="mb-6 p-3 bg-rose-50 rounded border border-rose-200">
        <div className="flex items-start gap-2">
          <AlertCircle size={16} className="mt-0.5 text-rose-500 flex-shrink-0" />
          <div className="text-sm">
            <p className="font-medium text-rose-900">Pending Payment</p>
            <p className="text-rose-700">$136 due</p>
          </div>
        </div>
      </div>

      {/* Action Buttons */}
      <div className="space-y-3">
        <Button className="w-full h-12 bg-emerald-500 hover:bg-emerald-600 text-white font-semibold">
          RECEIVE $136
        </Button>

        <Button className="w-full h-12 bg-rose-500 hover:bg-rose-600 text-white font-semibold">REPORT NO PAY</Button>

        <Button
          variant="outline"
          className="w-full h-10 border-emerald-500 text-emerald-500 hover:bg-emerald-50 font-semibold bg-transparent"
        >
          Partial Amount
        </Button>
      </div>
    </div>
  )
}
