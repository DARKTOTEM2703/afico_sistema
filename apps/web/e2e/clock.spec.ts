import { createClient, createLoan, expect, loginAs, test } from "./fixtures";

/** YYYY-MM-DD dentro de tantos días, en la zona del navegador de la prueba. */
const inDays = (days: number) => new Intl.DateTimeFormat("sv-SE").format(new Date(Date.now() + days * 86_400_000));

test("fecha simulada: el atraso aparece con su desglose y al volver se deshace", async ({ page }) => {
  await loginAs(page, "admin");
  const person = await createClient(page);
  const id = await createLoan(page, person.name, "Cobrador Norte Demo");
  const notice = page.getByText(/^Fecha simulada: /);

  await page.goto("/admin/finanzas");
  await page.getByLabel("Nueva fecha").fill(inDays(45));
  await page.getByRole("button", { name: "Cambiar fecha" }).click();
  await expect(notice).toBeVisible();

  await page.goto(`/admin/prestamos/${id}`);
  await page.getByRole("button", { name: "Morosidad" }).click();
  await expect(page.getByText("Morosidad prolongada", { exact: false }).first()).toBeVisible();
  await expect(page.getByRole("region", { name: "Cuotas vencidas" }).getByRole("rowheader")).toHaveCount(4);
  await expect(page.getByText("$1,200.00").first()).toBeVisible();

  await page.goto("/admin/dashboard");
  const late = page.getByRole("region", { name: "Préstamos con más atraso" });
  await expect(late.getByRole("rowheader").first()).toBeVisible();
  await page.goto("/admin/prestamos");
  await page.getByRole("button", { name: "Con atraso" }).click();
  await page.getByLabel("Buscar por código o cliente").fill(person.name);
  await expect(page.getByRole("region", { name: "Préstamos" }).getByRole("row")).toHaveCount(2);

  await page.goto("/admin/finanzas");
  await page.getByRole("button", { name: "Volver a la fecha real" }).click();
  await expect(notice).toHaveCount(0);
  await page.goto(`/admin/prestamos/${id}`);
  await page.getByRole("button", { name: "Morosidad" }).click();
  await expect(page.getByText("Al corriente").first()).toBeVisible();
});
