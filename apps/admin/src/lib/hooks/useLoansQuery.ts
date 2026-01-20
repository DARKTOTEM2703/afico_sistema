import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";

interface CreateLoanRequest {
  clientId: string;
  principalAmount: number;
  interestRate: number;
  frequency: string;
  numberOfInstallments: number;
  startDate: string;
}

const API_BASE = "http://localhost:8888/afico-core/api/v1";

const loanService = {
  getAll: async () => {
    const res = await fetch(`${API_BASE}/loans`);
    if (!res.ok) throw new Error("Failed to fetch loans");
    return res.json();
  },
  getById: async (id: string) => {
    const res = await fetch(`${API_BASE}/loans/${id}`);
    if (!res.ok) throw new Error("Failed to fetch loan");
    return res.json();
  },
  create: async (data: CreateLoanRequest) => {
    const res = await fetch(`${API_BASE}/loans`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    });
    if (!res.ok) throw new Error("Failed to create loan");
    return res.json();
  },
};

export const useLoans = () => {
  return useQuery({
    queryKey: ["loans", "list"],
    queryFn: () => loanService.getAll(),
  });
};

export const useLoanById = (id: string) => {
  return useQuery({
    queryKey: ["loans", "detail", id],
    queryFn: () => loanService.getById(id),
    enabled: !!id,
  });
};

export const useCreateLoan = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: CreateLoanRequest) => loanService.create(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["loans", "list"] });
    },
  });
};
