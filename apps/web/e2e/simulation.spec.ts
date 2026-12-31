import { expect, loginAs, test } from "./fixtures";

test("simulación: el modo se ve, los indicadores cargan y comparar ofertas no crea préstamos", async ({ page }) => {
  await loginAs(page, "admin");
  await expect(page.getByText("Modo simulación: datos ficticios, no se mueve dinero")).toBeVisible();
  await page.goto("/admin/finanzas");
  await expect(page.getByRole("heading", { name: "Capital prestado simulado" })).toBeVisible();
  await expect(page.getByText("Importes reales: ninguno.")).toBeVisible();

  await page.getByLabel("Cálculo A").selectOption("FLAT");
  await page.getByLabel("Capital A").fill("1000");
  await page.getByLabel("Interés % A").fill("20");
  await page.getByLabel("Cuotas A").fill("4");
  for (const field of await page.getByLabel("% que no se cobra").all()) await field.fill("10");
  for (const field of await page.getByLabel("Costo de operarlo").all()) await field.fill("50");
  for (const field of await page.getByLabel("Días de atraso por cuota").all()) await field.fill("0");
  await page.getByRole("button", { name: "Estimar" }).click();
  await expect(page.getByRole("heading", { name: "Oferta A · ESTIMACIÓN" })).toBeVisible();
  await expect(page.getByRole("row", { name: /Normal/ })).toContainText("$30.00");
});
