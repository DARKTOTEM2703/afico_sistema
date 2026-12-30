import type { EstimatedExpense, SimulationBoard, SimulationInput, SimulationResult } from "@/lib/types/api.types";
import apiService from "./api.service";

export const simulationService = {
  dashboard: (from: string, to: string, collectorId: string) =>
    apiService.get<SimulationBoard>("/simulation/dashboard", { from, to, collectorId }),
  expenses: () => apiService.get<EstimatedExpense[]>("/simulation/expenses"),
  addExpense: (expense: Omit<EstimatedExpense, "id">) => apiService.post("/simulation/expenses", expense),
  removeExpense: (id: number) => apiService.delete(`/simulation/expenses/${id}`),
  compare: (input: SimulationInput) => apiService.post<SimulationResult>("/simulation/loans", input),
};
