# AFICO

Sistema de préstamos y cobranza en campo: otorga créditos, arma el cronograma de cuotas, traza la ruta diaria de cada
cobrador y deja evidencia de cada cobro. API en Java (Spring Boot) y una app web en Next.js.

## Qué resuelve
| Quién | Qué hace |
|---|---|
| Oficina | Clientes, préstamos, refinanciamiento, pagos, usuarios, ubicación de cobradores y resumen de cartera con IA |
| Cobrador (móvil) | Ruta del día por prioridad, cobro con ubicación y QR del cliente; reintentar un cobro no lo duplica |
| Cliente | Portal con su saldo y sus pagos mediante un enlace personal con vencimiento |

## Arquitectura
```mermaid
flowchart LR
    N[Navegador] -->|cookies httpOnly| W["Web Next.js<br/>(Vercel)"]
    W -->|JWT| A["API Spring Boot<br/>(Cloud Run)"]
    A --> P[("Postgres + Flyway<br/>(Neon)")]
    A --> S[("Archivos S3<br/>(Neon)")]
    A -.opcional.-> MP[Mercado Pago]
    A -.opcional.-> G[Gemini]
    A -.opcional.-> C[Correo SMTP]
```

## Decisiones técnicas
- Los tokens nunca llegan al JavaScript de la página: la web los guarda en cookies `httpOnly` y hace de intermediaria.
- Cobros idempotentes y con bloqueo del préstamo; aviso de Mercado Pago aceptado solo con firma válida.
- Límites de peticiones e intentos de acceso guardados en Postgres, válidos con varias instancias.
- La IA recibe solo totales y se descarta toda frase con una cifra que no esté en los datos.
- Pruebas de integración sobre Postgres real (Testcontainers) y de punta a punta con Playwright.


| Parte | Ruta | Puerto local |
|---|---|---|
| API (Flyway, Postgres) | `backend/` | 8888, context-path `/afico-core` |
| Web: oficina `/admin`, cobrador `/cobrador`, portal del cliente `/portal` | `apps/web` | 3000 |

Estado actual, decisiones y pendientes: [docs/ESTADO.md](docs/ESTADO.md).

## Desarrollo local
Requiere Java 17 o superior, Maven, Node 22 y Docker.

1. `cp .env.example .env` y `cp .env.example backend/.env`; rellena valores propios. `docker compose up -d postgres minio` levanta la base y el almacenamiento.
2. API: `cd backend && set -a; source .env; set +a; SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run`
3. Web: si la API no está en `http://localhost:8888/afico-core`, define `API_URL` en `apps/web/.env.local`. Luego `cd apps/web && npm ci && npm run dev`.

### Cuentas de prueba
Con el perfil `dev` y `DEV_ACCOUNTS_PASSWORD` definida se crean `admin`, `gerente`, `operador`, `cobrador1` y `cobrador2`
`@demo.afico.local`, todas con esa contraseña, junto con clientes, préstamos y pagos de ejemplo. No existen en producción.

## Pruebas
| Qué | Comando | Necesita |
|---|---|---|
| API: unitarias e integración sobre Postgres real | `cd backend && mvn test` | Docker |
| Web: lint, tipos y unitarias | `cd apps/web && npm run lint && npm run typecheck && npm test` | — |
| Punta a punta (base, API, web y navegador desechables) | `bash scripts/e2e.sh` | Docker y `npx playwright install chromium` |

CI corre las tres en cada pull request a `main`.

## Despliegue
1. API en Cloud Run: `PROJECT_ID=… APP_FRONTEND_URL=https://… ADMIN_INITIAL_EMAIL=… bash deploy/cloudrun.sh`. Pide los secretos por teclado y los guarda en Secret Manager.
2. Web en Vercel: `API_URL=https://<servicio>.run.app/afico-core bash deploy/vercel.sh`.
3. Base de datos y archivos: Neon (Postgres y Object Storage). Flyway aplica las migraciones al arrancar.

Correo, Mercado Pago y el resumen con IA son opcionales: sin sus variables la función queda apagada (ver `.env.example`).

## Reglas
Los secretos solo viven en variables de entorno o en Secret Manager; `.env` está ignorado por git.
