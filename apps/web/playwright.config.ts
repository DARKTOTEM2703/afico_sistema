import { defineConfig, devices } from "@playwright/test";

/** Requiere la API en perfil dev con DEV_ACCOUNTS_PASSWORD; scripts/e2e.sh prepara todo en un entorno desechable. */
export default defineConfig({
  testDir: "e2e",
  timeout: 45_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 2,
  forbidOnly: !!process.env.CI,
  reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL: process.env.E2E_WEB_URL ?? "http://localhost:3000",
    locale: "es-MX",
    timezoneId: "America/Merida",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [
    { name: "oficina", testMatch: /office|session|simulation/, use: { ...devices["Desktop Chrome"] } },
    { name: "campo", testMatch: /field/, use: { ...devices["Pixel 7"] } },
    // Cambia la fecha de todo el servidor: corre al final, cuando las demás ya terminaron
    { name: "reloj", testMatch: /clock/, use: { ...devices["Desktop Chrome"] }, dependencies: ["oficina", "campo"] },
  ],
});
