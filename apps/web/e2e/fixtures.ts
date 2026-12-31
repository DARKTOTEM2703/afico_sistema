import { expect, test as base, type Page } from "@playwright/test";

export type Account = "admin" | "gerente" | "operador" | "cobrador1" | "cobrador2";
const password = process.env.DEV_ACCOUNTS_PASSWORD ?? "";
export const accountPassword = password;

/** Toda prueba falla si la página lanza un error o si la política de contenido bloquea algo. */
export const test = base.extend<{ watchdog: void }>({
  watchdog: [
    async ({ context }, use) => {
      const problems: string[] = [];
      context.on("weberror", (error) => problems.push(error.error().message));
      context.on("console", (message) => {
        if (/Content Security Policy|Hydration|hydrat/i.test(message.text())) problems.push(message.text());
      });
      context.on("response", (response) => {
        if (response.url().includes("/_next/static/") && !response.ok()) problems.push(`${response.status()} ${response.url()}`);
      });
      await use();
      expect(problems, "errores en el navegador").toEqual([]);
    },
    { auto: true },
  ],
});
export { expect };

export async function signIn(page: Page, email: string, secret = password) {
  await page.getByLabel("Correo electrónico").fill(email);
  await page.getByLabel("Contraseña", { exact: true }).fill(secret);
  await page.getByRole("button", { name: "Entrar" }).click();
}

export async function loginAs(page: Page, account: Account, path = "/login") {
  await page.goto(path);
  await signIn(page, `${account}@demo.afico.local`);
  await expect(page.getByRole("heading", { level: 1 })).not.toHaveText(/tiempo real/);
}

let counter = 0;
/** Datos únicos por ejecución: las pruebas pueden repetirse sobre la misma base. */
export function unique() {
  const id = `${Date.now()}${process.pid % 100}${counter++}`.slice(-9);
  return { name: `Cliente Prueba ${id}`, phone: `9${id}`, email: `persona${id}@prueba.local` };
}

export async function createClient(page: Page, person = unique()) {
  await page.goto("/admin/clientes");
  await page.getByRole("button", { name: "Nuevo cliente" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Nombre completo").fill(person.name);
  await dialog.getByLabel("Teléfono").fill(person.phone);
  await dialog.getByLabel("Dirección").fill("Calle 60 número 100");
  await dialog.getByLabel("Latitud").fill("20.967");
  await dialog.getByLabel("Longitud").fill("-89.623");
  await dialog.getByRole("button", { name: "Crear cliente" }).click();
  await expect(dialog).toBeHidden();
  return person;
}

export async function createLoan(page: Page, clientName: string, collector: string) {
  await page.goto("/admin/prestamos");
  await page.getByRole("button", { name: "Nuevo préstamo" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Buscar cliente").fill(clientName);
  const client = dialog.getByLabel("Cliente", { exact: true });
  await expect(client.locator("option")).toHaveCount(2); // "Elige un cliente" y el encontrado
  await client.selectOption({ index: 1 });
  // Estas pruebas parten de un cargo fijo: 1,000 + 20 % = 1,200
  await dialog.getByLabel("Cómo se calcula el interés").selectOption("FLAT");
  await dialog.getByLabel("Capital").fill("1000");
  await dialog.getByLabel("Interés %").fill("20");
  await dialog.getByLabel("Cuotas").fill("4");
  await dialog.getByLabel("Frecuencia").selectOption("WEEKLY");
  await dialog.getByLabel(/^Cobrador/).selectOption({ label: collector });
  await expect(dialog.getByText("$1,200.00")).toBeVisible();
  await dialog.getByRole("button", { name: "Otorgar préstamo" }).click();
  await page.waitForURL(/\/admin\/prestamos\/\d+/);
  return page.url().split("/").pop()!;
}
