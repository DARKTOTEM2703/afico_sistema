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

test("la sesión sigue abierta cuando vence el token de acceso", async ({ page }) => {
  await loginAs(page, "gerente");
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();
  const before = await page.evaluate(() => {
    localStorage.setItem("token", `x.${btoa(JSON.stringify({ exp: 1 }))}.x`);
    return localStorage.getItem("refreshToken");
  });
  await page.goto("/admin/prestamos");
  await expect(page.getByRole("region", { name: "Préstamos" })).toBeVisible();
  expect(await page.evaluate(() => localStorage.getItem("refreshToken"))).not.toBe(before);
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
