import type { Metadata } from "next";
import { Inter, JetBrains_Mono } from "next/font/google";
import "./globals.css";
import { AuthProvider } from "@/lib/contexts/AuthContext";
import QueryProvider from "@/lib/providers/QueryProvider";
import { PreferencesProvider } from "@/lib/contexts/PreferencesContext";

const inter = Inter({
  subsets: ["latin"],
  variable: "--font-inter",
  display: "swap",
});

const jetbrainsMono = JetBrains_Mono({
  subsets: ["latin"],
  variable: "--font-mono",
  display: "swap",
});

export const metadata: Metadata = {
  title: "AFICO — Plataforma Financiera",
  description: "Gestión integral de cartera, cobranza en campo y portal de clientes.",
  icons: { icon: "/logo.svg" },
};

/** La política de contenido lleva un nonce distinto en cada petición, así que el HTML no puede quedar prerenderizado. */
export const dynamic = "force-dynamic";

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="es-MX" className={`dark ${inter.variable} ${jetbrainsMono.variable}`} suppressHydrationWarning>
      <body className="min-h-screen bg-background font-sans text-foreground">
        <a
          href="#main-content"
          className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:rounded-lg focus:bg-primary focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-primary-foreground"
        >
          Saltar al contenido principal
        </a>
        {/* El servidor no admite otro modo: ver FinancialMode */}
        <p className="border-b border-amber-500/40 bg-amber-500/15 px-4 py-1 text-center text-xs font-medium">
          Modo simulación: datos ficticios, no se mueve dinero
        </p>
        <PreferencesProvider>
          <QueryProvider>
            <AuthProvider>{children}</AuthProvider>
          </QueryProvider>
        </PreferencesProvider>
      </body>
    </html>
  );
}
