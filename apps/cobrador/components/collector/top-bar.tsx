import { MapPin } from "lucide-react"

export function TopBar() {
  return (
    <div className="sticky top-0 z-50 bg-[oklch(0.15_0_0)] text-white px-4 py-3 flex items-center justify-between">
      <span className="text-sm font-medium">Route: Centro - Jan 07</span>
      <MapPin size={20} className="text-emerald-500" />
    </div>
  )
}
