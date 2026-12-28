/** Dirección de la API. Next la incrusta al compilar, así que en producción debe existir en el build. */
const LOCAL_API = "http://localhost:8888/afico-core/api/v1";

function apiUrl(): string {
  const value = process.env.NEXT_PUBLIC_API_URL;
  if (!value) {
    if (process.env.VERCEL_ENV === "production") {
      throw new Error("Falta NEXT_PUBLIC_API_URL: la app publicada apuntaría a localhost");
    }
    return LOCAL_API;
  }
  return new URL(value).toString().replace(/\/$/, "");
}

export const envConfig = { apiUrl: apiUrl() };

export default envConfig;
