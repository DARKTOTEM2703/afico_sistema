import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { LoanDialog } from "@/components/loans/LoanDialog";
import { clientService } from "@/lib/services/client.service";
import { loanService } from "@/lib/services/loan.service";
import { staffService } from "@/lib/services/staff.service";
import type { Client } from "@/lib/types/api.types";

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/lib/hooks/useBusinessDate", () => ({ useBusinessDate: () => ({ date: "2026-12-30" }) }));

const person = (id: string, fullName: string) => ({ id, fullName, phone: `999000000${id}` }) as Client;
const ana = person("1", "Ana Martínez");
const carmen = person("2", "Carmen Ruiz");
const carmela = person("3", "Carmela Díaz");

function open() {
  // jsdom no implementa <dialog>
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
    this.open = true;
  };
  render(
    <QueryClientProvider client={new QueryClient()}>
      <LoanDialog onClose={() => {}} />
    </QueryClientProvider>
  );
}

const field = (label: string | RegExp) => screen.getByLabelText(label) as HTMLInputElement;

describe("alta de préstamo", () => {
  beforeEach(() => {
    vi.spyOn(clientService, "list").mockImplementation(async (term = "") => {
      const items = term ? [carmela] : [ana, carmen];
      return { items, total: items.length };
    });
    vi.spyOn(staffService, "activeCollectors").mockResolvedValue([]);
    vi.spyOn(loanService, "preview").mockReturnValue(new Promise(() => {}));
  });
  afterEach(cleanup);

  it("buscar otro nombre no cambia el cliente elegido y Enter en el buscador no envía", async () => {
    open();
    await screen.findByRole("option", { name: /Ana/, hidden: true });
    fireEvent.change(field("Cliente"), { target: { value: "1" } });
    const search = field("Buscar cliente");
    fireEvent.change(search, { target: { value: "Carmen" } });
    await screen.findByRole("option", { name: /Carmela/, hidden: true }); // ya llegaron los resultados
    expect(field("Cliente").value).toBe("1");
    expect(fireEvent.keyDown(search, { key: "Enter" })).toBe(false);
  });

  it("una fecha a medio teclear no se reemplaza por la sugerida", async () => {
    open();
    const date = field("Fecha del primer pago");
    expect(date.value).not.toBe(""); // la sugerida
    fireEvent.change(date, { target: { value: "2027-03-15" } });
    fireEvent.change(date, { target: { value: "" } });
    expect(date.value).toBe("");
  });

  it("varios envíos seguidos crean una sola petición, con su identificador", async () => {
    const create = vi.spyOn(loanService, "create").mockReturnValue(new Promise(() => {}));
    open();
    await screen.findByRole("option", { name: /Ana/, hidden: true });
    fireEvent.change(field("Cliente"), { target: { value: "1" } });
    const form = field("Cliente").closest("form")!;
    fireEvent.submit(form);
    fireEvent.submit(form);
    fireEvent.submit(form);
    await waitFor(() => expect(create).toHaveBeenCalled());
    expect(create).toHaveBeenCalledTimes(1);
    expect(create.mock.calls[0]![0]).toMatchObject({ clientId: "1", requestId: expect.stringMatching(/^[0-9a-f-]{36}$/) });
  });
});
