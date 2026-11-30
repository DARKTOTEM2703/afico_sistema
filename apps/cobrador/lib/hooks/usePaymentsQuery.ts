import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import apiService from "@/lib/services/api.service";

interface ProcessPaymentRequest {
  loanId: number;
  amount: number;
  paymentMethod: string;
  collectorLatitude?: number;
  collectorLongitude?: number;
  clientLatitude?: number;
  clientLongitude?: number;
  qrCode?: string;
  notes?: string;
}

const paymentService = {
  getToday: () => apiService.get<unknown[]>("/payments/today"),
  getByLoanId: (loanId: number) => apiService.get<unknown[]>(`/payments/loan/${loanId}`),
  process: (data: ProcessPaymentRequest) => apiService.post("/payments", data),
};

export const usePayments = (loanId?: number) => {
  return useQuery({
    queryKey: ["payments", "history", loanId],
    queryFn: () => (loanId ? paymentService.getByLoanId(loanId) : paymentService.getToday()),
  });
};

export const useProcessPayment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: ProcessPaymentRequest) => paymentService.process(data),
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["payments", "history"] });
      queryClient.invalidateQueries({ queryKey: ["loans", "detail", variables.loanId] });
    },
  });
};
