import nextVitals from "eslint-config-next/core-web-vitals";
import nextTypescript from "eslint-config-next/typescript";
import tsconfig from "./tsconfig.json" with { type: "json" };

/** tsconfig.json › exclude lista el código retirado que falta borrar; aquí se ignora lo mismo. */
const config = [
  { ignores: [".next/**", "next-env.d.ts", "playwright-report/**", "test-results/**", ...tsconfig.exclude] },
  ...nextVitals,
  ...nextTypescript,
];

export default config;
