# AFICO

[English](README.en.md)

Sistema de préstamos y cobranza en campo: otorga créditos, arma el cronograma de cuotas, ordena la ruta diaria de cada cobrador y registra evidencia de cada cobro.

## Problema

La cobranza en campo necesita saber a quién visitar primero, evitar cobros duplicados y dejar rastro verificable de cada pago.

## Funcionalidades

| Quién | Qué hace |
|---|---|
| Oficina | Clientes, préstamos, refinanciamiento, pagos, usuarios, ubicación de cobradores y resumen de cartera con IA (opcional) |
| Cobrador (móvil) | Ruta del día por prioridad, cobro con ubicación y QR del cliente; reintentar un cobro no lo duplica |
| Cliente | Portal con saldo y pagos mediante un enlace personal con vencimiento |

Cada pago muestra a dónde fue cada peso (intereses, capital, mora, pago adelantado). Las reglas de aplicación, mora, devoluciones y conciliación, con ejemplos y validaciones legales pendientes, están en [docs/politica-financiera.md](docs/politica-financiera.md).

## Arquitectura

```mermaid
flowchart LR
  N[Navegador] -->|cookies httpOnly| W[Web Next.js]
  W -->|JWT| A[API Spring Boot]
  A --> P[(PostgreSQL + Flyway)]
  A --> S[(Archivos S3)]
  A -.opcional.-> MP[Mercado Pago]
  A -.opcional.-> G[Gemini]
  A -.opcional.-> C[Correo SMTP]
```

La API separa `domain`, `application` (casos de uso y puertos) e `infrastructure` (adaptadores).

## Stack

Java 17+, Spring Boot 3.5, PostgreSQL, Flyway, Testcontainers, Next.js 16, React 19, TypeScript, Vitest, Playwright.

## Estructura

| Ruta | Contenido |
|---|---|
| `backend/` | API (puerto 8888, context-path `/afico-core`) |
| `apps/web/` | Web de oficina (`/admin`), cobrador (`/cobrador`) y portal (`/portal`) |
| `deploy/` | Scripts para Cloud Run y Vercel (piden los secretos por teclado) |
| `scripts/e2e.sh` | Entorno desechable de punta a punta |

## Instalación y configuración

Requiere Java 17 o superior, Maven, Node 22 y Docker.

```bash
cp .env.example .env && cp .env.example backend/.env   # rellena valores propios
docker compose up -d postgres minio
```

Si la API no está en `http://localhost:8888/afico-core`, define `API_URL` en `apps/web/.env.local`.

## Ejecución

```bash
cd backend && set -a; source .env; set +a; SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
cd apps/web && npm ci && npm run dev
```

Con el perfil `dev` y `DEV_ACCOUNTS_PASSWORD` se crean `admin`, `gerente`, `operador`, `cobrador1` y `cobrador2` `@demo.afico.local`, con datos ficticios.

## Pruebas

| Qué | Comando | Necesita |
|---|---|---|
| API | `cd backend && mvn test` | Docker |
| Web | `cd apps/web && npm run lint && npm run typecheck && npm test` | — |
| Punta a punta | `bash scripts/e2e.sh` | Docker y `npx playwright install chromium` |

Resultado en esta copia (30-dic-2026, local):

| Comprobación | Resultado |
|---|---|
| API (`mvn test`, Testcontainers) | 214/214 |
| Web: lint, tipos, compilación | Correctos |
| Web: Vitest | 42/42 |
| Punta a punta (Playwright) | 17/17 |
| `npm audit --omit=dev` | 0 vulnerabilidades |

Mercado Pago, Gemini y el correo no se ejercitan contra los servicios reales.

El sistema solo opera en **modo simulación** (datos ficticios, pasarela de pruebas). Candados y alcance en [docs/modo-simulacion.md](docs/modo-simulacion.md).

## Seguridad

- Los tokens no llegan al JavaScript de la página: viven en cookies `httpOnly` con `SameSite=Strict`.
- Cobros idempotentes y con bloqueo del préstamo; un error ambiguo de la pasarela queda como resultado desconocido.
- Tokens de renovación y de enlaces de acceso guardados como SHA-256; cada token de renovación sirve una sola vez.
- Avisos de Mercado Pago aceptados solo con firma válida.
- Límites de peticiones e intentos de acceso guardados en PostgreSQL.
- A la IA se le envían solo totales agregados; se descartan frases con cifras que no estén en los datos.

## Demo

Sin demo pública enlazada.

## Decisiones técnicas

| Decisión | Motivo / trade-off |
|---|---|
| La web como intermediaria de la API | Tokens fuera del navegador; un salto adicional |
| Un solo caso de uso para todos los pagos, con UUID de idempotencia | Reintentos sin cobro doble |
| Límites en PostgreSQL | Válidos con varias instancias; más escrituras en la base |
| Semáforo de atraso calculado al consultar | Sin datos desactualizados; más cálculo por consulta |
| Arquitectura hexagonal parcial | Completa en préstamos y pagos; el resto usa repositorios directamente |

Reglas principales: ninguna cuota vence en domingo; semáforo de 0, 1–7, 8–30 y 31+ días (límites ajustables); la ruta prioriza por atraso, cuotas acumuladas y tiempo sin pagar (pesos iniciales, ajustables); los préstamos nuevos usan cuota fija sobre saldos con tasa anual, y el cargo fijo queda como opción.

## Limitaciones y pendientes

- **Mercado Pago no está verificado** (ni producción ni sandbox).
- La migración `V16` (hash de tokens) convierte datos y no es reversible: requiere respaldo y detener las instancias anteriores. Aplicada en producción el 30-dic-2026, con respaldo previo.
- Reutilizar un token de renovación ya rotado se rechaza, pero no cierra las demás sesiones.
- Cada préstamo admite un solo cobro con tarjeta sin confirmar. Si la respuesta de la pasarela nunca llega, ni el aviso ni un reintento con la misma clave, los cobros con tarjeta de ese préstamo quedan detenidos hasta revisarlo a mano.
- No se detectan dos cobros parciales seguidos y legítimos en apariencia; el enlace de pago y el cobro en efectivo no se bloquean mientras hay un cobro con tarjeta en curso.
- Las devoluciones se registran y autorizan en el sistema, pero el dinero se devuelve fuera de él.
- La figura jurídica está pendiente, no se calcula IVA y las reglas de excedentes y mora requieren validación legal ([detalle](docs/politica-financiera.md#9-pendiente-de-validar-legal-y-contractual)).
- La migración `V17` requiere respaldo previo; tiene reversa manual probada. No se ha aplicado en producción.
- Un cobrador solo abre los comprobantes que subió; los subidos antes de este cambio los abre la oficina.
- Un token de acceso emitido sigue vigente hasta 15 minutos tras cerrar sesión.
- Sin trabajo sin conexión; lectura de QR con cámara de teléfono sin probar.
- Antes de usarse con clientes reales requiere revisión legal (presentación de la tasa, aviso de privacidad, ubicación de cobradores); debe verificarse con un especialista.

## Estado real

| Componente | Estado |
|---|---|
| Préstamos, cuotas, pagos manuales, roles, portal, ruta | Implementado y probado en local |
| Mercado Pago | Implementado; No verificado |
| Resumen con IA y correo | Implementado; No verificado contra servicios reales |
| Hash de tokens e idempotencia de cobros en línea | Implementado y probado en local |
| Despliegue | Backend en Cloud Run (30-dic-2026) |

Parte del desarrollo se hizo con asistencia de herramientas de IA.
