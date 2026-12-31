import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { PaymentBreakdown } from "@/components/loans/PaymentBreakdown";
import type { Breakdown } from "@/lib/types/api.types";

const example: Breakdown = {
  paymentId: 1,
  paymentCode: "PAY1",
  status: "COMPLETED",
  received: 400,
  toInterest: 50,
  toMoratory: 0,
  toPrincipal: 250,
  toBalance: 0,
  toCredit: 100,
  refunded: 0,
  installments: [{ number: 1, dueDate: "2026-03-02", interest: 50, moratory: 0, principal: 250, fullyPaid: true }],
  pendingInstallments: [2, 3, 4],
  balance: 800,
  totalDue: 800,
  moratoryCalculations: [],
  notes: [],
};

describe("desglose de un pago", () => {
  it("explica a dónde fue cada peso sin confundir el adelanto con una reducción de deuda", () => {
    render(<PaymentBreakdown breakdown={example} />);
    const amount = (label: string) => screen.getByText(label).nextElementSibling?.textContent;

    expect(amount("Dinero recibido")).toBe("$400.00");
    expect(amount("Aplicado a intereses")).toBe("$50.00");
    expect(amount("Redujo tu deuda")).toBe("$250.00");
    expect(amount("Pago adelantado")).toBe("$100.00");
    expect(amount("Saldo pendiente")).toBe("$800.00");
    expect(screen.getByText("Cuotas cubiertas: 1 (completa)")).toBeTruthy();
    expect(screen.getByText(/No reduce el capital/)).toBeTruthy();
    expect(screen.queryByText("Reembolso")).toBeNull();
  });

  it("un pago devuelto por completo no dice que cubrió cuotas", () => {
    render(<PaymentBreakdown breakdown={{ ...example, refunded: 400 }} />);

    expect(screen.queryByText(/Cuotas cubiertas/)).toBeNull();
    expect(screen.getByText("Pago devuelto: no cubre ninguna cuota.")).toBeTruthy();
  });
});
