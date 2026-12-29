import { proxyToApi } from "@/lib/server/api-proxy";

/** El resumen con IA es lo más lento; el resto responde en segundos, salvo el arranque en frío de la API. */
export const maxDuration = 150;

export { proxyToApi as GET, proxyToApi as POST, proxyToApi as PUT, proxyToApi as DELETE };
