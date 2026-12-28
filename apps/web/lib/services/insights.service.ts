import type { PortfolioSummary } from "@/lib/types/api.types";
import apiService from "./api.service";

const PATH = "/insights/portfolio-summary";
/** El modelo tarda más que una consulta normal; el servidor corta antes de este tiempo. */
const TIMEOUT_MS = 130_000;

export const insightsService = {
  status: () => apiService.get<{ enabled: boolean }>(PATH),
  summarize: () => apiService.post<PortfolioSummary>(PATH, undefined, TIMEOUT_MS),
};
