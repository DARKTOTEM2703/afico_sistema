import { beforeEach, describe, expect, it } from "vitest";
import { apiService, ApiError } from "@/lib/services/api.service";
import { authService } from "@/lib/services/auth.service";
import { session } from "@/lib/session";
import { auth, bearer, jwt, mockApi, reply } from "./helpers";

describe("sesión", () => {
  beforeEach(() => session.clear());

  it("usa el token guardado mientras sigue vigente", async () => {
    const token = jwt(600);
    session.save(auth(token, "r1"));
    const api = mockApi((_, init) => reply(200, { sent: bearer(init) }));
    expect(await apiService.get("/loans")).toEqual({ sent: `Bearer ${token}` });
    expect(api).toHaveBeenCalledTimes(1);
  });

  it("renueva una sola vez aunque haya varias peticiones a la vez con el token vencido", async () => {
    session.save(auth(jwt(-10), "r1"));
    const fresh = jwt(600, "nuevo");
    let renewals = 0;
    mockApi(async (path, init) => {
      if (path !== "/auth/refresh") return reply(200, { sent: bearer(init) });
      renewals++;
      expect(JSON.parse(String(init.body))).toEqual({ refreshToken: "r1" });
      await new Promise((resolve) => setTimeout(resolve, 5));
      return reply(200, auth(fresh, "r2"));
    });
    const results = await Promise.all([apiService.get("/a"), apiService.get("/b"), apiService.get("/c")]);
    expect(renewals).toBe(1);
    expect(results).toEqual(Array(3).fill({ sent: `Bearer ${fresh}` }));
    expect(session.refreshToken()).toBe("r2");
  });

  it("renueva y reintenta si la API rechaza un token que parecía vigente (reloj del teléfono desajustado)", async () => {
    const rejected = jwt(600, "viejo");
    const fresh = jwt(600, "nuevo");
    session.save(auth(rejected, "r1"));
    mockApi((path, init) => {
      if (path === "/auth/refresh") return reply(200, auth(fresh, "r2"));
      return bearer(init) === `Bearer ${fresh}` ? reply(200, "ok") : reply(401);
    });
    expect(await apiService.get("/loans")).toBe("ok");
  });

  it("cierra la sesión solo cuando el servidor rechaza la renovación", async () => {
    session.save(auth(jwt(-10), "r1"));
    mockApi(() => reply(401));
    await expect(apiService.get("/loans")).rejects.toMatchObject({ status: 401 });
    expect(session.userSnapshot()).toBeNull();
    expect(document.cookie).not.toContain("COBRADOR");
  });

  it.each([
    ["una caída del servidor", () => reply(503)],
    ["la falta de red", () => Promise.reject(new TypeError("Failed to fetch"))],
  ])("conserva la sesión ante %s", async (_, answer) => {
    session.save(auth(jwt(-10), "r1"));
    mockApi(answer);
    await expect(apiService.get("/loans")).rejects.toMatchObject({ status: 0 });
    expect(session.userSnapshot()).not.toBeNull();
  });

  it("no guarda el token en la cookie", () => {
    const token = jwt(600);
    session.save(auth(token, "r1"));
    expect(document.cookie).toContain("afico_role=COBRADOR");
    expect(document.cookie).not.toContain(token);
  });

  it("cerrar sesión limpia el navegador aunque no haya red", async () => {
    session.save(auth(jwt(600), "r1"));
    mockApi(() => Promise.reject(new TypeError("Failed to fetch")));
    await authService.logout();
    expect(session.userSnapshot()).toBeNull();
    expect(session.refreshToken()).toBeNull();
  });

  it("un cliente no entra a la zona del personal", async () => {
    mockApi(() => reply(200, auth(jwt(600), "r1", "CLIENT")));
    await expect(authService.login("a@b.mx", "secreta-123")).rejects.toThrow(/enlace personal/);
    expect(session.userSnapshot()).toBeNull();
  });
});

describe("cliente de la API", () => {
  it("muestra el mensaje y los errores por campo que envía el servidor", async () => {
    mockApi(() => reply(400, { message: "Datos inválidos", fields: { phone: "Debe tener 10 dígitos" } }));
    const error = await apiService.public.post("/clients", {}).catch((e) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 400, message: "Datos inválidos", fields: { phone: "Debe tener 10 dígitos" } });
  });

  it("lee el total de la paginación y omite los filtros vacíos", async () => {
    const api = mockApi(() => reply(200, [1, 2], { "X-Total-Count": "57" }));
    expect(await apiService.getPage("/loans", { search: "", status: undefined, page: 0 })).toEqual({ items: [1, 2], total: 57 });
    expect(String(api.mock.calls[0][0])).toMatch(/\/loans\?page=0$/);
  });

  it("las rutas públicas no envían el token del personal", async () => {
    session.save(auth(jwt(600), "r1"));
    const api = mockApi(() => reply(200, {}));
    await apiService.public.get("/clients/magic-link/abc");
    expect(bearer(api.mock.calls[0][1]!)).toBeUndefined();
  });
});
