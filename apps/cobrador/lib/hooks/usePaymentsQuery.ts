import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";

interface ProcessPaymentRequest {
  loanId: string;
  amount: number;
  gpsLat: number;
  gpsLng: number;
  paymentMethod: string;
}

const API_BASE = "http://localhost:8888/afico-core/api/v1";

const paymentService = {
  getAll: async () => {
    const res = await fetch(`${API_BASE}/payments`);
    if (!res.ok) throw new Error("Failed to fetch payments");
    return res.json();
  },
  getByLoanId: async (loanId: string) => {
    const res = await fetch(`${API_BASE}/loans/${loanId}/payments`);
    if (!res.ok) throw new Error("Failed to fetch payments for loan");
    return res.json();
  },
  process: async (data: ProcessPaymentRequest) => {
    const res = await fetch(`${API_BASE}/payments`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    });
    if (!res.ok) throw new Error("Failed to process payment");
    return res.json();
  },
};

export const usePayments = (loanId?: string) => {
  return useQuery({
    queryKey: ["payments", "history", loanId],
    queryFn: () =>
      loanId ? paymentService.getByLoanId(loanId) : paymentService.getAll(),
    enabled: !!loanId || !loanId, // Always enabled
  });
};

export const useProcessPayment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: ProcessPaymentRequest) => paymentService.process(data),
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["payments", "history"] });
      queryClient.invalidateQueries({
        queryKey: ["loans", "detail", variables.loanId],
      });
    },
  });
};
