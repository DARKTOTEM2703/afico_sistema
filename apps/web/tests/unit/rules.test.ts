import { describe, expect, it } from "vitest";
import { day, isoDay, money, parseDay } from "@/lib/format";
import { loanQuote } from "@/lib/loan-quote";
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

describe("vista previa del préstamo", () => {
  it("aplica el interés fijo sobre el capital", () => {
    expect(loanQuote(1000, 20, 26)).toEqual({ interest: 200, total: 1200, installment: 46.15 });
  });
  it("no calcula con datos incompletos", () => {
    expect(loanQuote(0, 20, 26)).toBeNull();
    expect(loanQuote(1000, 20, 0)).toBeNull();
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
