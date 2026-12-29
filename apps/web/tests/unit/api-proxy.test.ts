// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, describe, expect, it, vi } from "vitest";
import { proxyToApi } from "@/lib/server/api-proxy";
import { jwt, person, reply } from "./helpers";

const SITE = "https://app.prueba.local";

function call(method: string, path: string, { headers = {}, body }: { headers?: Record<string, string>; body?: unknown } = {}) {
  return proxyToApi(
    new NextRequest(`${SITE}/api/v1${path}`, {
      method,
      headers: { "sec-fetch-site": "same-origin", ...headers },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  );
}

function mockUpstream(answer: () => Response | Promise<Response>) {
  return vi.spyOn(globalThis, "fetch").mockImplementation(async () => answer());
}
const sent = (api: ReturnType<typeof mockUpstream>) => new Headers(api.mock.calls[0]![1]!.headers);
const setCookies = (response: Response) => response.headers.getSetCookie();

afterEach(() => vi.unstubAllEnvs());

describe("puerta a la API", () => {
  it("al iniciar sesión guarda los tokens en cookies y no los entrega en el cuerpo", async () => {
    const token = jwt(900);
    mockUpstream(() => reply(200, { success: true, token, refreshToken: "secreto-r1", user: person() }));
    const response = await call("POST", "/auth/login", { body: { email: "a@b.mx", password: "x" } });

    const text = await response.text();
    expect(JSON.parse(text).user.role).toBe("COBRADOR");
    expect(text).not.toContain(token);
    expect(text).not.toContain("secreto-r1");
    const [access, refresh, role] = setCookies(response);
    expect(access).toMatch(/^__Host-afico_access=.*Path=\/;.*Secure; HttpOnly; SameSite=strict/i);
    expect(refresh).toMatch(/^__Secure-afico_refresh=secreto-r1;.*Path=\/api\/v1\/auth;.*Secure; HttpOnly; SameSite=strict/i);
    expect(role).toMatch(/^__Host-afico_role=COBRADOR;.*HttpOnly; SameSite=lax/i);
  });

  it("no abre sesión del personal a un cliente", async () => {
    mockUpstream(() => reply(200, { token: jwt(900), refreshToken: "r1", user: person("CLIENT") }));
    expect(setCookies(await call("POST", "/auth/login", { body: {} }))).toEqual([]);
  });

  it("cambia la cookie por el token y no reenvía cookies ni encabezados inventados", async () => {
    const api = mockUpstream(() => reply(200, [1], { "X-Total-Count": "57", "Set-Cookie": "ajena=1" }));
    const response = await call("GET", "/loans?page=2", {
      headers: { cookie: "__Host-afico_access=t1", authorization: "Bearer falso", "x-afico-client-ip": "1.1.1.1" },
    });
    expect(String(api.mock.calls[0]![0])).toBe("http://localhost:8888/afico-core/api/v1/loans?page=2");
    expect(sent(api).get("authorization")).toBe("Bearer t1");
    expect(sent(api).has("cookie")).toBe(false);
    expect(sent(api).has("x-afico-client-ip")).toBe(false);
    expect(response.headers.get("x-total-count")).toBe("57");
    expect(response.headers.get("cache-control")).toBe("no-store");
    expect(setCookies(response)).toEqual([]);
  });

  it.each<[string, Record<string, string>]>([
    ["otro sitio", { "sec-fetch-site": "cross-site" }],
    ["otro subdominio", { "sec-fetch-site": "same-site" }],
    ["otro origen en un navegador antiguo", { "sec-fetch-site": "", origin: "https://malo.invalid", host: "app.prueba.local" }],
    ["un origen desconocido", { "sec-fetch-site": "" }],
  ])("rechaza órdenes desde %s", async (_, headers) => {
    const api = mockUpstream(() => reply(200));
    expect((await call("POST", "/payments", { headers, body: {} })).status).toBe(403);
    expect(api).not.toHaveBeenCalled();
  });

  it("acepta navegadores antiguos cuando el origen es este sitio", async () => {
    mockUpstream(() => reply(201));
    const headers = { "sec-fetch-site": "", origin: SITE, host: "app.prueba.local" };
    expect((await call("POST", "/payments", { headers, body: {} })).status).toBe(201);
  });

  it("renueva con la cookie y borra la sesión solo si la API la rechaza", async () => {
    const headers = { cookie: "__Secure-afico_refresh=r1" };
    const api = mockUpstream(() => reply(200, { token: jwt(900), refreshToken: "r2", user: person() }));
    const renewed = await call("POST", "/auth/refresh", { headers });
    expect(api.mock.calls[0]![1]!.body).toBe(JSON.stringify({ refreshToken: "r1" }));
    expect(setCookies(renewed)[1]).toContain("__Secure-afico_refresh=r2");

    mockUpstream(() => reply(503));
    expect(setCookies(await call("POST", "/auth/refresh", { headers }))).toEqual([]);

    mockUpstream(() => reply(401));
    const closed = setCookies(await call("POST", "/auth/refresh", { headers }));
    expect(closed).toHaveLength(3);
    expect(closed.every((cookie) => cookie.includes("Max-Age=0"))).toBe(true);
  });

  it("cerrar sesión borra las cookies aunque la API esté caída", async () => {
    mockUpstream(() => Promise.reject(new TypeError("caída")));
    const response = await call("POST", "/auth/logout", { headers: { cookie: "__Secure-afico_refresh=r1" } });
    expect(response.status).toBe(204);
    expect(setCookies(response)).toHaveLength(3);
  });

  it("si la API no responde contesta 502, que el cobro trata como pago sin confirmar", async () => {
    mockUpstream(() => Promise.reject(new TypeError("caída")));
    expect((await call("POST", "/payments", { body: {} })).status).toBe(502);
  });

  it("informa la IP real solo dentro de Vercel y con la llave compartida", async () => {
    vi.stubEnv("WEB_PROXY_KEY", "llave");
    const headers = { "x-forwarded-for": "198.51.100.7" };
    const outside = mockUpstream(() => reply(200));
    await call("GET", "/loans", { headers });
    expect(sent(outside).has("x-afico-web-key")).toBe(false);
    outside.mockRestore();

    vi.stubEnv("VERCEL", "1");
    const inside = mockUpstream(() => reply(200));
    await call("GET", "/loans", { headers });
    expect(sent(inside).get("x-afico-client-ip")).toBe("198.51.100.7");
    expect(sent(inside).get("x-afico-web-key")).toBe("llave");
  });

  it.each(["/../../actuator/env", "/%2e%2e/%2e%2e/actuator/env"])("no permite salir de /api/v1 con %s", async (path) => {
    const api = mockUpstream(() => reply(200));
    expect((await call("GET", path)).status).toBe(404);
    expect(api).not.toHaveBeenCalled();
  });
});
