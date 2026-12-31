import type { Page } from "@playwright/test";
import { createClient, createLoan, expect, loginAs, test } from "./fixtures";

test.use({ permissions: ["geolocation"], geolocation: { latitude: 20.967, longitude: -89.623 } });

const noHorizontalScroll = (page: Page) =>
  page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth);

test("cobro en campo: si se corta la red, reintentar no cobra dos veces y el cliente lo ve en su portal", async ({ browser, page }) => {
  const options = test.info().project.use;
  const office = await browser.newContext({ baseURL: options.baseURL, viewport: { width: 1280, height: 900 }, locale: "es-MX", timezoneId: "America/Merida" });
  const desk = await office.newPage();
  await loginAs(desk, "operador");
  const person = await createClient(desk);
  const loanId = await createLoan(desk, person.name, "Cobrador Norte Demo");

  await desk.goto("/admin/clientes");
  await desk.getByLabel("Buscar por nombre, código o teléfono").fill(person.phone);
  await desk.getByRole("button", { name: `Portal de ${person.name}` }).click();
  await desk.getByRole("button", { name: "Crear enlace" }).click();
  const link = await desk.getByLabel("Enlace", { exact: true }).inputValue();

  // El cobrador ve la visita y la cobra; la respuesta se pierde después de que el servidor guardó el pago
  await loginAs(page, "cobrador1");
  await expect(page).toHaveURL(/\/cobrador\/ruta$/);
  await page.getByRole("link", { name: `Cobrar a ${person.name}` }).click();
  await expect(page).toHaveURL(new RegExp(`/cobrador/cobrar/${loanId}$`));
  expect(await noHorizontalScroll(page)).toBe(true);
  let sent = 0;
  await page.route("**/api/v1/payments", async (route) => {
    if (route.request().method() !== "POST") return route.continue();
    sent++;
    const response = await route.fetch();
    return sent === 1 ? route.abort("connectionreset") : route.fulfill({ response });
  });
  await page.getByRole("button", { name: "Registrar $300.00" }).click();
  await page.getByRole("button", { name: "Confirmar pago" }).click(); // primero se revisa el desglose
  await expect(page.getByRole("heading", { name: "Pago sin confirmar" })).toBeVisible();
  await page.reload(); // el teléfono se reinicia o el cobrador cierra la app
  await page.getByRole("button", { name: "Reintentar" }).click();
  await expect(page.getByRole("heading", { name: "Este pago ya estaba registrado" })).toBeVisible();
  await expect(page.getByText("$900.00")).toBeVisible();
  await page.getByRole("link", { name: "Volver a mi ruta" }).click();
  await expect(page.getByRole("heading", { name: "Ruta del día" })).toBeVisible();
  await expect(page.getByText(person.name)).toHaveCount(0);
  await expect(page.getByText("Efectivo por entregar")).toBeVisible();

  // El cliente entra sin contraseña
  const anonymous = await browser.newContext({ ...options });
  const portal = await anonymous.newPage();
  await portal.goto(new URL(link).pathname + new URL(link).search);
  await expect(portal.getByRole("heading", { name: `Hola, ${person.name}` })).toBeVisible();
  await expect(portal.getByText("$900.00", { exact: true })).toBeVisible();
  await expect(portal.getByRole("listitem")).toHaveCount(1);
  await expect(portal.getByRole("img", { name: "Tu código QR de cliente" })).toBeVisible();
  expect(await noHorizontalScroll(portal)).toBe(true);

  // La oficina ve un solo pago, con la ubicación verificada, y la posición del cobrador
  await desk.goto("/admin/pagos");
  await desk.getByLabel("Buscar por cliente, folio o préstamo").fill(person.name);
  const rows = desk.getByRole("region", { name: "Pagos" }).getByRole("row");
  await expect(rows).toHaveCount(2);
  await expect(rows.nth(1)).toContainText("GPSverificado");
  await expect(rows.nth(1)).toContainText("QRsin verificar");
  await desk.goto("/admin/rastreo");
  await expect(desk.getByText("Cobrador Norte Demo", { exact: true })).toBeVisible();

  await Promise.all([office.close(), anonymous.close()]);
});

test("un cobrador no ve la cartera de otro ni la zona de oficina", async ({ browser, page }) => {
  const office = await browser.newContext({ baseURL: test.info().project.use.baseURL });
  const desk = await office.newPage();
  await loginAs(desk, "operador");
  const person = await createClient(desk);
  const loanId = await createLoan(desk, person.name, "Cobrador Norte Demo");
  await office.close();

  await loginAs(page, "cobrador2");
  await expect(page.getByRole("heading", { name: "Ruta del día" })).toBeVisible();
  await expect(page.getByText(person.name)).toHaveCount(0);
  await page.goto(`/cobrador/cobrar/${loanId}`);
  await expect(page.getByRole("alert").filter({ hasText: /permiso|cartera|asignad/i })).toBeVisible();
  await page.goto("/admin/dashboard");
  await expect(page).toHaveURL(/\/cobrador\/ruta$/);
  expect(await noHorizontalScroll(page)).toBe(true);
});

test("un enlace de portal inválido no revela nada", async ({ page }) => {
  await page.goto("/portal?token=00000000-0000-0000-0000-000000000000");
  await expect(page.getByRole("heading", { name: "Este enlace ya no funciona" })).toBeVisible();
  await page.goto("/portal/pago?resultado=rechazado");
  await expect(page.getByRole("heading", { name: "El pago no se completó" })).toBeVisible();
});
