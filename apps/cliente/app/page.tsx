"use client"

import { useEffect } from "react"
import { useRouter } from "next/navigation"

// Página de redirección inteligente
export default function HomePage() {
  const router = useRouter()

  useEffect(() => {
    // Si tiene token de magic link, ir al portal
    const urlParams = new URLSearchParams(window.location.search)
    const token = urlParams.get("token")

    if (token) {
      router.push(`/portal?token=${token}`)
    } else {
      // Sin token, mostrar landing page pública
      router.push("/inicio")
    }
  }, [router])

  return (
    <div className="min-h-screen bg-[#0B2B48] flex items-center justify-center">
      <div className="text-white text-center">
        <div className="animate-spin rounded-full h-12 w-12 border-t-2 border-b-2 border-[#E6A65D] mx-auto mb-4"></div>
        <p>Cargando...</p>
      </div>
    </div>
  )
}
