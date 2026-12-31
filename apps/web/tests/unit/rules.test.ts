import { netAmount, paymentNote } from "@/lib/payment-labels";
import { describe, expect, it } from "vitest";
import { day, defaultFirstPayment, isoDay, latestFirstPayment, money, parseDay } from "@/lib/format";
import { destinationAfterLogin, homeFor, rolesFor } from "@/lib/roles";
import { mapsUrl, planRoute } from "@/lib/services/route.service";
import type { RouteStop } from "@/lib/types/api.types";

const stop = (data: Partial<RouteStop>): RouteStop => ({
  loanId: "1", loanCode: "L1", clientId: "1", clientName: "A", phone: null, address: null, latitude: null, longitude: null,
  collectorName: null, amountDue: 100, balance: 1000, daysOverdue: 0, paymentStatus: "AL_CORRIENTE", priority: 0, reasons: [], ...data,
});

describe("destino después de iniciar sesión", () => {
  it.each([
    ["//sitio-falso.com", "/cobrador/ruta"],
    ["/\\sitio-falso.com", "/cobrador/ruta"],
    ["https://sitio-falso.com/admin", "/cobrador/ruta"],
    ["javascript:alert(1)", "/cobrador/ruta"],
    ["/admin/usuarios", "/cobrador/ruta"],
    ["/cobrador/cobrar/12?x=1", "/cobrador/cobrar/12?x=1"],
    [null, "/cobrador/ruta"],
  ])("%s lleva a %s", (redirect, expected) => {
    expect(destinationAfterLogin(redirect, "COBRADOR")).toBe(expected);
  });

  it("cada rol tiene su inicio y solo ADMIN ve usuarios", () => {
    expect(homeFor("GERENTE")).toBe("/admin/dashboard");
    expect(homeFor("CLIENT")).toBe("/login");
    expect(rolesFor("/admin/usuarios")).toEqual(["ADMIN"]);
    expect(rolesFor("/administracion")).toBeNull();
    expect(rolesFor("/portal")).toBeNull();
  });
});

describe("formatos", () => {
  it("una fecha sin hora no se recorre un día en México", () => {
    expect(parseDay("2026-01-31").getDate()).toBe(31);
    expect(day("2026-01-31")).toContain("31");
    expect(isoDay(new Date(2026, 0, 31, 23, 30))).toBe("2026-01-31");
  });

  it("da formato de pesos y tolera valores ausentes", () => {
    expect(money(1234.5)).toBe("$1,234.50");
    expect(money(null)).toBe("$0.00");
    expect(day(null)).toBe("—");
  });
});

describe("primer pago por omisión", () => {
  it.each([
    ["2026-03-04", "DAILY", "AMORTIZED", "2026-03-05"],
    ["2026-03-07", "DAILY", "AMORTIZED", "2026-03-09"], // sábado: el domingo no se cobra
    ["2026-03-04", "WEEKLY", "AMORTIZED", "2026-03-11"],
    ["2026-03-04", "BIWEEKLY", "AMORTIZED", "2026-03-18"],
    ["2026-01-31", "MONTHLY", "AMORTIZED", "2026-02-28"],
    ["2026-03-04", "MONTHLY", "FLAT", "2026-03-04"],
  ])("%s %s %s → %s", (today, frequency, method, expected) => {
    expect(defaultFirstPayment(today, frequency, method)).toBe(expected);
  });
});

describe("ruta de cobro", () => {
  it("prioriza el atraso, no sugiere más que el saldo y suma sin errores de centavos", () => {
    const plan = planRoute([
      stop({ loanId: "tarde", daysOverdue: 9, amountDue: 500, balance: 0.2 }),
      stop({ loanId: "hoy", amountDue: 0.1 }),
    ]);
    expect(plan.stops.map((s) => s.loanId)).toEqual(["tarde", "hoy"]);
    expect(plan.stops[0]!.suggested).toBe(0.2);
    expect(plan.toCollect).toBe(0.3);
    expect(plan.late).toBe(1);
  });

  it("abre el mapa con coordenadas o, si faltan, con la dirección", () => {
    expect(mapsUrl(stop({ latitude: 20.9, longitude: -89.6 }))).toContain("destination=20.9,-89.6");
    expect(mapsUrl(stop({ address: "Calle 60 #1" }))).toContain("Calle%2060%20%231");
    expect(mapsUrl(stop({}))).toBeNull();
  });
});

describe("pagos devueltos", () => {
  const paid = { amount: 1000, status: "COMPLETED", refundedAmount: 0 };
  it("solo cuentan por lo que quedó cobrado y se marcan", () => {
    expect([netAmount(paid), paymentNote(paid)]).toEqual([1000, null]);
    expect(netAmount({ ...paid, refundedAmount: 400 })).toBe(600);
    expect(paymentNote({ ...paid, refundedAmount: 400 })).toBe("Devuelto $400.00");
    expect(netAmount({ ...paid, status: "REFUNDED", refundedAmount: 1000 })).toBe(0);
    expect(paymentNote({ ...paid, status: "REFUNDED" })).toBe("Reembolsado");
  });
});

describe("límite del primer pago", () => {
  it("cuenta los días desde la fecha de negocio y sin el dato del servidor no acota", () => {
    expect(latestFirstPayment("2026-12-30", 90)).toBe("2027-03-30");
    expect(latestFirstPayment("2028-01-01", 90)).toBe("2028-03-31");
    expect(latestFirstPayment("2026-12-30", undefined)).toBeUndefined();
  });
});
