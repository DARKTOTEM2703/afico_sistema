import { Suspense } from "react"
import PortalClient from "./client"

export const dynamic = "force-dynamic"

export default function PortalPage() {
  return (
    <Suspense fallback={
      <div className="min-h-screen flex items-center justify-center">
        <p className="text-muted-foreground">Cargando...</p>
      </div>
    }>
      <PortalClient />
    </Suspense>
  )
}
