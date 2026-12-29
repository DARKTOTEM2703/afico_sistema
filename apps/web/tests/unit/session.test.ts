import { beforeEach, describe, expect, it } from "vitest";
import { apiService, ApiError } from "@/lib/services/api.service";
import { authService } from "@/lib/services/auth.service";
import { finishPendingLogout, session } from "@/lib/session";
import { mockApi, person, reply } from "./helpers";

const pause = (ms = 5) => new Promise((resolve) => setTimeout(resolve, ms));

/** API cuya sesión está vencida hasta que alguien la renueva. */
function expiredUntilRenewed() {
  let open = false;
  const seen = { renewals: 0 };
  mockApi(async (path) => {
    if (path !== "/auth/refresh") return open ? reply(200, path) : reply(401);
    seen.renewals++;
    await pause();
    open = true;
    return reply(200, { user: person() });
  });
  return seen;
}

describe("sesión", () => {
  beforeEach(async () => {
    session.save(person());
    await pause(2); // las peticiones salen después de abrir la sesión
  });

  it("renueva una sola vez aunque varias peticiones reciban 401 a la vez", async () => {
    const seen = expiredUntilRenewed();
    expect(await Promise.all([apiService.get("/a"), apiService.get("/b"), apiService.get("/c")])).toEqual(["/a", "/b", "/c"]);
    expect(seen.renewals).toBe(1);
  });

  it("no gasta otra renovación si la sesión ya se renovó mientras la petición viajaba", async () => {
    const seen = expiredUntilRenewed();
    const api = globalThis.fetch;
    let slow = true;
    globalThis.fetch = async (url, init) => {
      const response = await api(url, init);
      if (slow && String(url).endsWith("/lenta")) {
        slow = false;
        await pause(30);
      }
      return response;
    };
    expect(await Promise.all([apiService.get("/lenta"), apiService.get("/rapida")])).toEqual(["/lenta", "/rapida"]);
    expect(seen.renewals).toBe(1);
    globalThis.fetch = api;
  });

  it("cierra la sesión solo cuando el servidor rechaza la renovación", async () => {
    mockApi(() => reply(401));
    await expect(apiService.get("/loans")).rejects.toMatchObject({ status: 401 });
    expect(session.userSnapshot()).toBeNull();
  });

  it.each([
    ["una caída del servidor", () => reply(503)],
    ["la falta de red", () => Promise.reject(new TypeError("Failed to fetch"))],
  ])("conserva la sesión ante %s al renovar", async (_, answer) => {
    mockApi((path) => (path === "/auth/refresh" ? answer() : reply(401)));
    await expect(apiService.get("/loans")).rejects.toMatchObject({ status: 0 });
    expect(session.userSnapshot()).not.toBeNull();
  });

  it("si se cierra sin red, la termina al volver la conexión", async () => {
    mockApi(() => Promise.reject(new TypeError("Failed to fetch")));
    await authService.logout();
    expect(session.userSnapshot()).toBeNull();

    const api = mockApi(() => reply(204));
    await finishPendingLogout();
    await finishPendingLogout();
    expect(api).toHaveBeenCalledTimes(1);
  });

  it("un cierre pendiente no termina la sesión de quien entró después", async () => {
    mockApi(() => Promise.reject(new TypeError("Failed to fetch")));
    await authService.logout();
    const api = mockApi(() => reply(200, { user: person() }));
    await authService.login("a@b.mx", "secreta-123");
    await finishPendingLogout();
    expect(api).toHaveBeenCalledTimes(1);
    expect(session.userSnapshot()).not.toBeNull();
  });

  it("credenciales incorrectas no intentan renovar la sesión", async () => {
    const api = mockApi(() => reply(401, { message: "Credenciales inválidas" }));
    await expect(authService.login("a@b.mx", "mala")).rejects.toMatchObject({ status: 401, message: "Credenciales inválidas" });
    expect(api).toHaveBeenCalledTimes(1);
  });

  it("un cliente no entra a la zona del personal", async () => {
    session.clear();
    mockApi(() => reply(200, { user: person("CLIENT") }));
    await expect(authService.login("a@b.mx", "secreta-123")).rejects.toThrow(/enlace personal/);
    expect(session.userSnapshot()).toBeNull();
  });

  it("si la API exige cambiar la contraseña, la interfaz se entera", async () => {
    mockApi(() => reply(403, { code: "PASSWORD_CHANGE_REQUIRED", message: "Debe cambiar su contraseña" }));
    await expect(apiService.get("/loans")).rejects.toMatchObject({ status: 403 });
    expect(JSON.parse(session.userSnapshot()!).requiresPasswordChange).toBe(true);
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
    expect(String(api.mock.calls[0]![0])).toMatch(/\/loans\?page=0$/);
  });

  it("las rutas públicas no envían la sesión del personal", async () => {
    session.save(person());
    const api = mockApi(() => reply(200, {}));
    await apiService.public.get("/clients/magic-link/abc");
    expect(api.mock.calls[0]![1]!.credentials).toBe("omit");
  });
});
