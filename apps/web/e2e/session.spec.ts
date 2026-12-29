import { accountPassword, expect, loginAs, signIn, test, unique } from "./fixtures";

test("rechaza credenciales incorrectas sin revelar si la cuenta existe", async ({ page }) => {
  await page.goto("/login");
  await signIn(page, `${unique().email}`, "incorrecta-123");
  await expect(page.getByRole("alert").filter({ hasText: "Credenciales inválidas" })).toBeVisible();
});

test("lleva a la página pedida y nunca a otro sitio", async ({ page }) => {
  await loginAs(page, "operador", "/admin/pagos");
  await expect(page).toHaveURL(/\/admin\/pagos$/);
  await page.getByRole("button", { name: "Cerrar sesión" }).click();
  await expect(page).toHaveURL(/\/login/);

  await page.goto("/login?redirect=//sitio-falso.invalid");
  await signIn(page, "operador@demo.afico.local");
  await expect(page).toHaveURL(/\/admin\/dashboard$/);
});

test("cada rol ve solo lo suyo", async ({ page }) => {
  await loginAs(page, "operador");
  await expect(page.getByRole("link", { name: "Préstamos" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Usuarios" })).toBeHidden();
  await page.goto("/admin/usuarios");
  await expect(page).toHaveURL(/\/admin\/dashboard$/);
});

test("ningún script de la página puede leer los tokens de la sesión", async ({ page, context }) => {
  const bodies: Promise<string>[] = [];
  page.on("response", (response) => {
    if (response.url().includes("/api/v1/auth/")) bodies.push(response.text());
  });
  await loginAs(page, "gerente");
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();

  const cookies = (await context.cookies()).filter((cookie) => cookie.name.startsWith("afico_"));
  expect(cookies.map((cookie) => cookie.name).sort()).toEqual(["afico_access", "afico_refresh", "afico_role"]);
  expect(cookies.every((cookie) => cookie.httpOnly)).toBe(true);
  const tokens = cookies.filter((cookie) => cookie.name !== "afico_role");
  expect(tokens.every((cookie) => cookie.sameSite === "Strict")).toBe(true);

  const visible = await page.evaluate(() => document.cookie + JSON.stringify({ ...localStorage, ...sessionStorage }));
  for (const text of [visible, ...(await Promise.all(bodies))]) {
    for (const token of tokens) expect(text).not.toContain(token.value);
    expect(text).not.toMatch(/refreshToken|eyJ/);
  }
  expect(bodies.length).toBeGreaterThan(0);
});

test("la sesión sigue abierta cuando vence el token de acceso y cerrar sesión la termina", async ({ page, context }) => {
  const refreshValue = async () =>
    (await context.cookies(new URL("/api/v1/auth", page.url()).href)).find((cookie) => cookie.name === "afico_refresh")?.value;
  await loginAs(page, "gerente");
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();
  const before = await refreshValue();
  expect(before).toBeTruthy();
  await context.clearCookies({ name: "afico_access" }); // el navegador la borra al vencer
  await page.goto("/admin/prestamos");
  await expect(page.getByRole("region", { name: "Préstamos" })).toBeVisible();
  expect(await refreshValue()).not.toBe(before);

  await page.getByRole("button", { name: "Cerrar sesión" }).click();
  await expect(page).toHaveURL(/\/login/);
  await expect.poll(async () => (await context.cookies()).filter((c) => c.name.startsWith("afico_")).length).toBe(0);
  expect(await refreshValue()).toBeUndefined();
});

test("sin red la sesión se cierra en pantalla y se termina al volver la conexión", async ({ page, context }) => {
  await loginAs(page, "operador");
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();
  await page.route("**/api/v1/auth/logout", (route) => route.abort());
  await page.getByRole("button", { name: "Cerrar sesión" }).click();
  await expect(page).toHaveURL(/\/login/);
  expect((await context.cookies()).some((cookie) => cookie.name === "afico_access")).toBe(true);

  await page.unroute("**/api/v1/auth/logout");
  await page.evaluate(() => window.dispatchEvent(new Event("online")));
  await expect.poll(async () => (await context.cookies()).some((cookie) => cookie.name === "afico_access")).toBe(false);
});

test("una cuenta nueva debe cambiar su contraseña antes de entrar", async ({ page, browser }) => {
  const person = unique();
  const temporary = "temporal-123";
  await loginAs(page, "admin", "/admin/usuarios");
  await page.getByRole("button", { name: "Nuevo usuario" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Nombre completo").fill(person.name);
  await dialog.getByLabel("Correo").fill(person.email);
  await dialog.getByLabel("Rol").selectOption("OPERADOR");
  await dialog.getByLabel("Acceso").selectOption({ label: "Asignar contraseña temporal" });
  await dialog.getByLabel("Contraseña temporal").fill(temporary);
  await dialog.getByRole("button", { name: "Crear usuario" }).click();
  await expect(page.getByRole("region", { name: "Usuarios" }).getByText(person.email)).toBeVisible();

  const other = await browser.newContext({ baseURL: test.info().project.use.baseURL });
  const fresh = await other.newPage();
  await fresh.goto("/login");
  await signIn(fresh, person.email, temporary);
  await expect(fresh.getByRole("heading", { name: "Elige tu contraseña" })).toBeVisible();
  await fresh.goto("/admin/clientes");
  await expect(fresh.getByRole("heading", { name: "Elige tu contraseña" })).toBeVisible();

  await fresh.getByLabel("Contraseña actual").fill(temporary);
  await fresh.getByLabel("Nueva contraseña", { exact: true }).fill(accountPassword);
  await fresh.getByLabel("Repite la nueva contraseña").fill(accountPassword);
  await fresh.getByRole("button", { name: "Guardar y continuar" }).click();
  await expect(fresh.getByRole("heading", { name: "Resumen financiero" })).toBeVisible();
  await other.close();
});

test("quien olvidó su contraseña pide un enlace sin que se revele si la cuenta existe", async ({ page }) => {
  await page.goto("/login");
  await page.getByRole("link", { name: "¿Olvidaste tu contraseña?" }).click();
  await expect(page.getByRole("heading", { name: "Recupera tu acceso" })).toBeVisible();

  for (const email of [unique().email, "operador@demo.afico.local"]) {
    await page.getByLabel("Correo electrónico").fill(email);
    await page.getByRole("button", { name: "Enviar enlace" }).click();
    await expect(page.getByRole("status").filter({ hasText: `Si ${email} pertenece a una cuenta activa` })).toBeVisible();
  }

  await page.goto("/activar?token=enlace-que-no-existe");
  await page.getByLabel("Nueva contraseña", { exact: true }).fill(accountPassword);
  await page.getByLabel("Repite la nueva contraseña").fill(accountPassword);
  await page.getByRole("button", { name: "Guardar contraseña" }).click();
  await expect(page.getByRole("alert").filter({ hasText: /inválido/ })).toBeVisible();
  await page.getByRole("link", { name: /Pide otro/ }).click();
  await expect(page).toHaveURL(/\/recuperar$/);
});

test("si la invitación por correo no sale, el administrador se entera", async ({ page }) => {
  const person = unique(); // el servidor de prueba no tiene correo configurado
  await loginAs(page, "admin", "/admin/usuarios");
  await page.getByRole("button", { name: "Nuevo usuario" }).click();
  await page.getByLabel("Nombre completo").fill(person.name);
  await page.getByLabel("Correo").fill(person.email);
  await page.getByRole("button", { name: "Crear usuario" }).click();
  await expect(page.getByText(`La cuenta de ${person.name} ya existe, pero el correo no salió`)).toBeVisible();
  await page.getByRole("button", { name: "Entendido" }).click();

  await page.getByRole("button", { name: `Editar a ${person.name}` }).click();
  await page.getByRole("button", { name: "Enviar enlace para crear contraseña" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "No se pudo enviar el correo" })).toBeVisible();
});
