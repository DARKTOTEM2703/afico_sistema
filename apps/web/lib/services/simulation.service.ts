import type {
  EstimatedExpense,
  SimulationBoard,
  SimulationDate,
  SimulationInput,
  SimulationMode,
  SimulationResult,
} from "@/lib/types/api.types";
import apiService from "./api.service";

export const simulationService = {
  mode: () => apiService.get<SimulationMode>("/simulation/mode"),
  date: () => apiService.get<SimulationDate>("/simulation/date"),
  setDate: (date: string) => apiService.put<SimulationDate>("/simulation/date", { date }),
  resetDate: () => apiService.delete<SimulationDate>("/simulation/date"),
  dashboard: (from: string, to: string, collectorId: string) =>
    apiService.get<SimulationBoard>("/simulation/dashboard", { from, to, collectorId }),
  expenses: () => apiService.get<EstimatedExpense[]>("/simulation/expenses"),
  addExpense: (expense: Omit<EstimatedExpense, "id">) => apiService.post("/simulation/expenses", expense),
  removeExpense: (id: number) => apiService.delete(`/simulation/expenses/${id}`),
  compare: (input: SimulationInput) => apiService.post<SimulationResult>("/simulation/loans", input),
};
