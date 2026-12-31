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

test("antes de cobrar por adelantado interés que no se genera, se avisa cuánto se ahorra liquidando", async ({ browser, page }) => {
  const office = await browser.newContext({ baseURL: test.info().project.use.baseURL, viewport: { width: 1280, height: 900 }, locale: "es-MX", timezoneId: "America/Merida" });
  const desk = await office.newPage();
  await loginAs(desk, "operador");
  const person = await createClient(desk);
  await desk.goto("/admin/prestamos");
  await desk.getByRole("button", { name: "Nuevo préstamo" }).click();
  const dialog = desk.getByRole("dialog");
  await dialog.getByLabel("Buscar cliente").fill(person.name);
  const client = dialog.getByLabel("Cliente", { exact: true });
  await expect(client.locator("option")).toHaveCount(2);
  await client.selectOption({ index: 1 });
  await dialog.getByLabel("Capital").fill("10000");
  await dialog.getByLabel("Tasa de interés anual (%)").fill("24");
  await dialog.getByLabel("Plazo en meses").fill("12");
  await dialog.getByLabel("Frecuencia").selectOption("MONTHLY");
  await dialog.getByLabel(/^Cobrador/).selectOption({ label: "Cobrador Norte Demo" });
  await expect(dialog.getByRole("region", { name: "Vista previa" }).getByText("$945.60")).toBeVisible();
  await dialog.getByRole("button", { name: "Otorgar préstamo" }).click();
  await desk.waitForURL(/\/admin\/prestamos\/\d+/);
  const loanId = desk.url().split("/").pop()!;
  await office.close();

  await loginAs(page, "cobrador1");
  await expect(page).toHaveURL(/\/cobrador\/ruta$/);
  await page.goto(`/cobrador/cobrar/${loanId}`);
  await page.getByLabel("Monto recibido").fill("11347.15");
  await page.getByRole("button", { name: "Registrar $11,347.15" }).click();
  await expect(page.getByText("cubre $1,347.15 de interés que todavía no se genera", { exact: false })).toBeVisible();
  await expect(page.getByText("se ahorran $1,347.15", { exact: false })).toBeVisible();
  expect(await noHorizontalScroll(page)).toBe(true);
  if (process.env.E2E_SHOTS) await page.screenshot({ path: `${process.env.E2E_SHOTS}/aviso-cobro.png`, fullPage: true });
  await page.getByRole("button", { name: "Corregir" }).click(); // nada se cobró
});

test("sin señal el cobro queda guardado en el teléfono aunque se cierre la app", async ({ browser, page, context }) => {
  const office = await browser.newContext({ baseURL: test.info().project.use.baseURL, viewport: { width: 1280, height: 900 }, locale: "es-MX", timezoneId: "America/Merida" });
  const desk = await office.newPage();
  await loginAs(desk, "operador");
  const person = await createClient(desk);
  const loanId = await createLoan(desk, person.name, "Cobrador Norte Demo");
  await office.close();

  await loginAs(page, "cobrador1");
  await expect(page).toHaveURL(/\/cobrador\/ruta$/);
  await page.goto(`/cobrador/cobrar/${loanId}`);
  await expect(page.getByRole("button", { name: "Registrar $300.00" })).toBeVisible();
  await context.setOffline(true);
  await page.getByRole("button", { name: "Registrar $300.00" }).click();
  await page.getByRole("button", { name: "Confirmar pago" }).click(); // sin desglose, pero se puede confirmar
  await expect(page.getByRole("heading", { name: "Pago sin confirmar" })).toBeVisible();
  await page.close();

  await context.setOffline(false);
  const again = await context.newPage();
  await again.goto(`/cobrador/cobrar/${loanId}`);
  await again.getByRole("button", { name: "Reintentar" }).click();
  await expect(again.getByRole("heading", { name: "Pago registrado" })).toBeVisible();
});

test("al autorizar una devolución se indica quién entrega el dinero y baja el efectivo por entregar del cobrador", async ({ browser, page }) => {
  const options = { baseURL: test.info().project.use.baseURL, locale: "es-MX", timezoneId: "America/Merida" };
  const office = await browser.newContext(options);
  const desk = await office.newPage();
  await loginAs(desk, "operador");
  const person = await createClient(desk);
  const loanId = await createLoan(desk, person.name, "Cobrador Norte Demo");

  await loginAs(page, "cobrador1");
  await page.goto(`/cobrador/cobrar/${loanId}`);
  await page.getByRole("button", { name: "Registrar $300.00" }).click();
  await page.getByRole("button", { name: "Confirmar pago" }).click();
  await expect(page.getByRole("heading", { name: "Pago registrado" })).toBeVisible();
  const cash = async () => {
    await page.goto("/cobrador/ruta");
    const value = page.getByText("Efectivo por entregar").locator("..").getByText(/^\$/);
    await expect(value).toBeVisible();
    return Number((await value.innerText()).replace(/[^0-9.]/g, ""));
  };
  const before = await cash();

  await desk.goto(`/admin/prestamos/${loanId}`);
  await desk.getByRole("button", { name: "Detalle" }).click();
  await desk.getByRole("button", { name: "Solicitar reembolso" }).click();
  const dialog = desk.getByRole("dialog");
  await dialog.getByLabel("Importe").fill("100");
  await dialog.getByLabel("Motivo").fill("Cobro de más");
  await dialog.getByRole("button", { name: "Ver qué cambia" }).click();
  await dialog.getByRole("button", { name: "Enviar a autorización" }).click();
  await expect(dialog).toBeHidden();

  const approval = await browser.newContext(options);
  const boss = await approval.newPage();
  await loginAs(boss, "gerente");
  await boss.goto(`/admin/prestamos/${loanId}`);
  await boss.getByRole("button", { name: "Autorizar", exact: true }).click(); // sin elegir no se envía
  const source = boss.getByLabel("¿Quién entrega el dinero?");
  await expect(source).toBeVisible();
  await source.selectOption({ label: "El cobrador" });
  await boss.getByRole("button", { name: "Autorizar", exact: true }).click();
  await boss.getByLabel("Comprobante de la devolución ya hecha").fill("Recibo de prueba");
  await boss.getByRole("button", { name: "Registrar devolución" }).click();
  await expect(boss.getByText("entrega el dinero: El cobrador", { exact: false })).toBeVisible();

  expect(await cash()).toBe(before - 100);
  await Promise.all([office.close(), approval.close()]);
});
