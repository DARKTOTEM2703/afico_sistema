import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, cleanup, render } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { AuthProvider } from "@/lib/contexts/AuthContext";
import { session } from "@/lib/session";
import type { SessionUser } from "@/lib/types/auth.types";

const user = (id: string) => ({ id, fullName: id, role: "COBRADOR" }) as SessionUser;

describe("datos en caché y sesión", () => {
  afterEach(() => {
    cleanup();
    localStorage.clear();
  });

  it("se borran cuando la sesión termina sin pasar por cerrar sesión, también desde otra pestaña", () => {
    session.save(user("norte"));
    const client = new QueryClient();
    render(
      <QueryClientProvider client={client}>
        <AuthProvider>x</AuthProvider>
      </QueryClientProvider>
    );
    client.setQueryData(["loans", "route"], ["de norte"]);

    act(() => session.save(user("norte"))); // renovar la sesión no borra nada
    expect(client.getQueryData(["loans", "route"])).toEqual(["de norte"]);

    act(() => {
      localStorage.removeItem("user");
      window.dispatchEvent(new StorageEvent("storage"));
    });
    expect(client.getQueryData(["loans", "route"])).toBeUndefined();

    act(() => session.save(user("norte")));
    client.setQueryData(["loans", "route"], ["de norte"]);
    act(() => session.save(user("sur")));
    expect(client.getQueryData(["loans", "route"])).toBeUndefined();
  });
});
