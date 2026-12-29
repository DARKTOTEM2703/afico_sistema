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
};

export default nextConfig;
