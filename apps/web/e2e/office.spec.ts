import { createClient, createLoan, expect, loginAs, test } from "./fixtures";

test("el resumen muestra la cartera y una falla no parece un cero", async ({ page }) => {
  await loginAs(page, "gerente");
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();
  await page.getByText("Ver los datos en tabla").click();
  await expect(page.getByRole("figure").getByRole("row")).toHaveCount(15);

  const today = page.getByRole("region", { name: "Pagos de hoy" }).getByRole("rowheader");
  expect(await today.count()).toBeGreaterThan(0); // los datos de prueba incluyen cobros de hoy

  await page.route("**/loans/dashboard", (route) => route.fulfill({ status: 503, json: { message: "En mantenimiento" } }));
  await page.reload();
  await expect(page.getByRole("alert").filter({ hasText: "En mantenimiento" })).toBeVisible();
  await expect(page.getByText("$0.00")).toHaveCount(0);
  await page.unroute("**/loans/dashboard");
  await page.getByRole("button", { name: "Reintentar" }).click();
  await expect(page.getByText("Saldo por cobrar")).toBeVisible();
});

test("prioridad de cobro con su motivo y resumen con IA solo si está activado", async ({ page }) => {
  await loginAs(page, "gerente");
  const priorities = page.getByRole("region", { name: "A quién cobrar primero" });
  await expect(priorities.getByRole("rowheader").first()).toBeVisible();
  await expect(priorities.getByText(/días? de atraso/).first()).toBeVisible();
  await expect(page.getByRole("heading", { name: "Resumen con IA" })).toHaveCount(0); // el servidor de prueba no tiene clave

  await page.route("**/insights/portfolio-summary", (route) =>
    route.fulfill({
      json:
        route.request().method() === "GET"
          ? { enabled: true }
          : { headline: "Titular de prueba", findings: ["Hallazgo"], actions: ["Acción"], omitted: 1, generatedAt: "2026-12-28T10:00:00" },
    }),
  );
  await page.reload();
  await page.getByRole("button", { name: "Generar resumen" }).click();
  await expect(page.getByText("Titular de prueba")).toBeVisible();
  await expect(page.getByText(/Se omitieron frases con cifras que no coinciden con los datos: 1/)).toBeVisible();
});

test("alta de cliente, edición y validación del servidor", async ({ page }) => {
  await loginAs(page, "operador");
  const person = await createClient(page);
  await page.getByLabel("Buscar por nombre, código o teléfono").fill(person.phone);
  const table = page.getByRole("region", { name: "Clientes" });
  await expect(table.getByText(person.name)).toBeVisible();
  await expect(table.getByRole("row")).toHaveCount(2);

  await table.getByRole("button", { name: `Editar a ${person.name}` }).click();
  await page.getByRole("dialog").getByLabel("Dirección").fill("Calle 61 número 200");
  await page.getByRole("dialog").getByRole("button", { name: "Guardar cambios" }).click();
  await expect(table.getByText("Calle 61 número 200")).toBeVisible();

  await page.getByRole("button", { name: "Nuevo cliente" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Nombre completo").fill("Otra Persona");
  await dialog.getByLabel("Teléfono").fill(person.phone);
  await dialog.getByLabel("Dirección").fill("Calle 1");
  await dialog.getByRole("button", { name: "Crear cliente" }).click();
  await expect(dialog.getByRole("alert")).toContainText("Ya existe un cliente con ese teléfono");
  await page.keyboard.press("Escape");
  await expect(dialog).toBeHidden();
});

test("préstamo completo: otorgar, reasignar cobrador, buscar y refinanciar", async ({ page }) => {
  await loginAs(page, "gerente");
  const person = await createClient(page);
  const id = await createLoan(page, person.name, "Cobrador Norte Demo");
  await expect(page.getByRole("heading", { level: 1, name: person.name })).toBeVisible();
  await expect(page.getByRole("region", { name: "Cuotas" }).getByRole("rowheader")).toHaveCount(4);

  await page.getByLabel(/^Cobrador/).selectOption({ label: "Cobrador Sur Demo" });
  await page.getByRole("button", { name: "Guardar cobrador" }).click();
  await expect(page.getByLabel(/^Cobrador/).locator("option:checked")).toHaveText("Cobrador Sur Demo");

  await page.goto("/admin/prestamos");
  await page.getByLabel("Buscar por código o cliente").fill(person.name);
  const rows = page.getByRole("region", { name: "Préstamos" }).getByRole("row");
  await expect(rows).toHaveCount(2);
  await expect(rows.nth(1)).toContainText("Cobrador Sur Demo");

  await page.goto(`/admin/prestamos/${id}`);
  await page.getByRole("button", { name: "Refinanciar" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Refinanciar" }).click();
  await expect(page).not.toHaveURL(new RegExp(`/${id}$`));
  await expect(page.getByText("$1,440.00").first()).toBeVisible(); // 1,200 de saldo + 20 %
  await page.goto(`/admin/prestamos/${id}`);
  await expect(page.getByText("Refinanciado")).toBeVisible();
});
