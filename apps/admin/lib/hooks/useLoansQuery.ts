import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";

import apiService from "@/lib/services/api.service";
import type { CreateLoanRequest } from "@/lib/types/api.types";

const loanService = {
  getAll: () => apiService.get<unknown>("/loans"),
  getById: (id: number) => apiService.get<unknown>(`/loans/${id}`),
  create: (data: CreateLoanRequest) => apiService.post<unknown>("/loans", data),
};

export const useLoans = () => {
  return useQuery({
    queryKey: ["loans", "list"],
    queryFn: () => loanService.getAll(),
  });
};

export const useLoanById = (id: number) => {
  return useQuery({
    queryKey: ["loans", "detail", id],
    queryFn: () => loanService.getById(id),
    enabled: id > 0,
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
