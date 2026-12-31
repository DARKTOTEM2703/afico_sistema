import { createClient, createLoan, expect, loginAs, signIn, test } from "./fixtures";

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
  await page.getByRole("button", { name: "Calendario" }).click();
  await expect(page.getByRole("region", { name: "Cuotas" }).getByRole("rowheader")).toHaveCount(4);
  await page.getByRole("button", { name: "Resumen", exact: true }).click();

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

test("cuota fija sobre saldos: la vista previa del servidor y los cuatro apartados", async ({ page }) => {
  await loginAs(page, "gerente");
  const person = await createClient(page);
  await page.goto("/admin/prestamos");
  await page.getByRole("button", { name: "Nuevo préstamo" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Buscar cliente").fill(person.name);
  const client = dialog.getByLabel("Cliente", { exact: true });
  await expect(client.locator("option")).toHaveCount(2);
  await client.selectOption({ index: 1 });
  await expect(dialog.getByLabel("Tasa de interés anual (%)")).toHaveValue(""); // no se propone ninguna tasa
  await dialog.getByLabel("Capital").fill("10000");
  await dialog.getByLabel("Tasa de interés anual (%)").fill("24");
  await dialog.getByLabel("Plazo en meses").fill("12");
  await dialog.getByLabel("Frecuencia").selectOption("MONTHLY");
  const preview = dialog.getByRole("region", { name: "Vista previa" });
  for (const value of ["$945.60", "$1,347.15", "$11,347.15"]) await expect(preview.getByText(value)).toBeVisible();
  await expect(preview).toContainText("no constituye una oferta");
  await dialog.getByRole("button", { name: "Otorgar préstamo" }).click();
  await page.waitForURL(/\/admin\/prestamos\/\d+/);

  await expect(page.getByText("De dónde sale el total")).toBeVisible();
  await expect(page.getByText("$11,347.15").first()).toBeVisible();
  await page.getByRole("button", { name: "Calendario" }).click();
  await expect(page.getByRole("region", { name: "Cuotas" }).getByRole("rowheader")).toHaveCount(12);
  await page.getByRole("button", { name: "Intereses" }).click();
  await expect(page.getByText(/24% anual entre 12 periodos/)).toBeVisible();
  await expect(page.getByText("Mora pendiente de revisión.", { exact: false })).toBeVisible(); // sin tasa del contrato
  await page.getByRole("button", { name: "Morosidad" }).click();
  await expect(page.getByText("= Total exigible vencido")).toBeVisible();
  await expect(page.getByText("Al corriente").first()).toBeVisible();
});

test("liquidar hoy sin interés futuro y autorizar entre dos personas un cambio que reduce la mora", async ({ page }) => {
  const shot = (name: string) =>
    process.env.E2E_SHOTS ? page.screenshot({ path: `${process.env.E2E_SHOTS}/${name}.png`, fullPage: true }) : null;
  await loginAs(page, "gerente");
  const person = await createClient(page);
  await page.goto("/admin/prestamos");
  await page.getByRole("button", { name: "Nuevo préstamo" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Buscar cliente").fill(person.name);
  const client = dialog.getByLabel("Cliente", { exact: true });
  await expect(client.locator("option")).toHaveCount(2);
  await client.selectOption({ index: 1 });
  await dialog.getByLabel("Capital").fill("10000");
  await dialog.getByLabel("Tasa de interés anual (%)").fill("24");
  await dialog.getByLabel("Plazo en meses").fill("12");
  await dialog.getByLabel("Frecuencia").selectOption("MONTHLY");
  await expect(dialog.getByRole("region", { name: "Vista previa" }).getByText("$945.60")).toBeVisible();
  await dialog.getByRole("button", { name: "Otorgar préstamo" }).click();
  await page.waitForURL(/\/admin\/prestamos\/\d+/);
  const id = page.url().split("/").pop()!;

  // Condiciones de mora: agregarlas rige de inmediato; bajarlas lo autoriza otra persona
  await page.getByRole("button", { name: "Intereses" }).click();
  const saveTerms = async (rate: string, reason?: string) => {
    await page.getByRole("button", { name: "Condiciones de mora" }).click();
    await dialog.getByLabel("Referencia del contrato").fill("Contrato de prueba");
    await dialog.getByLabel("Tasa moratoria (%)").fill(rate);
    await dialog.getByLabel("Tipo de tasa").selectOption("ANNUAL");
    await dialog.getByLabel("Base de días").selectOption("360");
    await dialog.getByLabel("Redondeo").selectOption("HALF_UP");
    if (reason) await dialog.getByLabel("Motivo").fill(reason);
    await shot(`condiciones-${rate}`);
    await dialog.getByRole("button", { name: "Guardar condiciones" }).click();
    await expect(dialog).toBeHidden();
  };
  await saveTerms("36");
  await saveTerms("12", "Acuerdo con el cliente");
  const pending = page.getByRole("group", { name: "Cambio de mora por autorizar" });
  await expect(pending).toContainText("Motivo: Acuerdo con el cliente");
  await expect(pending.getByRole("button", { name: "Autorizar cambio" })).toHaveCount(0); // lo pidió esta persona
  await page.getByRole("button", { name: "Cerrar sesión" }).click();
  await signIn(page, "admin@demo.afico.local");
  await expect(page.getByRole("heading", { level: 1 })).not.toHaveText(/tiempo real/);
  await page.goto(`/admin/prestamos/${id}`);
  await page.getByRole("button", { name: "Intereses" }).click();
  await shot("mora-por-autorizar");
  await pending.getByRole("button", { name: "Autorizar cambio" }).click();
  await expect(pending).toHaveCount(0);
  await page.getByText("Historial de cambios (2)").click();
  await shot("mora-historial");

  // Liquidar el mismo día: solo el capital
  await page.getByRole("button", { name: "Liquidar hoy" }).click();
  await expect(dialog.getByText("$10,000.00").first()).toBeVisible();
  await expect(dialog.getByText("No se cobran $1,347.15")).toBeVisible();
  await shot("liquidar-hoy");
  await dialog.getByRole("button", { name: "Liquidar hoy" }).click();
  await expect(dialog).toBeHidden();
  await page.getByRole("button", { name: "Resumen", exact: true }).click();
  await expect(page.getByText("No se cobraron $1,347.15 de interés.", { exact: false })).toBeVisible();
  await shot("liquidado");
  await page.setViewportSize({ width: 390, height: 844 });
  await shot("liquidado-movil");
});
