import type { NextConfig } from "next";

if (process.env.VERCEL_ENV === "production") {
  for (const name of ["API_URL", "WEB_PROXY_KEY"]) {
    if (!process.env[name]) throw new Error(`Falta ${name}: la app publicada no podría hablar con la API`);
  }
}

const nextConfig: NextConfig = {
  output: "standalone",
  poweredByHeader: false,
  // El repositorio tiene otro package-lock.json en la raíz; la app vive aquí
  turbopack: { root: import.meta.dirname },
  outputFileTracingRoot: import.meta.dirname,
  // La política de contenido, con su nonce, va en proxy.ts
  headers: async () => [{
    source: "/:path*",
    headers: [
      { key: "X-Content-Type-Options", value: "nosniff" },
      // El enlace del portal lleva su llave en la dirección: no debe salir hacia otros sitios
      { key: "Referrer-Policy", value: "same-origin" },
      { key: "Permissions-Policy", value: "camera=(self), geolocation=(self), microphone=()" },
    ],
  }],
};

export default nextConfig;
