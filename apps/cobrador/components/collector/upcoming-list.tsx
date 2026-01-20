import { MapPin, Phone } from "lucide-react"

const upcomingClients = [
  {
    id: 1,
    name: "Maria Garcia",
    address: "Calle Secundaria 456",
    phone: "+1 (999) 000-0000",
    dueAmount: "$85",
  },
  {
    id: 2,
    name: "Juan Lopez",
    address: "Avenida Principal 789",
    phone: "+1 (999) 000-0000",
    dueAmount: "$120",
  },
  {
    id: 3,
    name: "Ana Martinez",
    address: "Calle del Río 321",
    phone: "+1 (999) 000-0000",
    dueAmount: "$95",
  },
]

export function UpcomingList() {
  return (
    <div className="space-y-3">
      {upcomingClients.map((client) => (
        <div
          key={client.id}
          className="bg-white rounded-lg border border-gray-200 shadow-sm p-3 cursor-pointer hover:shadow-md transition-shadow"
        >
          <div className="flex items-start justify-between mb-2">
            <h3 className="text-sm font-semibold text-gray-900">{client.name}</h3>
            <span className="text-sm font-semibold text-emerald-500">{client.dueAmount}</span>
          </div>

          <div className="space-y-1 text-xs text-gray-500">
            <div className="flex items-center gap-2">
              <MapPin size={14} className="flex-shrink-0" />
              <span>{client.address}</span>
            </div>

            <div className="flex items-center gap-2">
              <Phone size={14} className="flex-shrink-0" />
              <span>{client.phone}</span>
            </div>
          </div>
        </div>
      ))}
    </div>
  )
}
