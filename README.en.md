# AFICO

[Español](README.md)

Field lending and collection system: loans, instalment schedules, prioritized daily routes and evidence for every collection. UI is in Spanish.

## Problem

Field collection needs to know whom to visit first, avoid double charges and keep a verifiable record.

## Features

Office (clients, loans, refinancing, payments, users, collector location, optional AI portfolio summary); collector mobile view (prioritized route, geolocated collection, client QR, safe retries); client portal through an expiring personal link.

Every payment shows where each peso went (interest, principal, late interest, advance payment). Money held in advance is applied to each installment on its due date; late interest is charged only when the loan's contract terms are fully captured; refunds need a second person. Policy (Spanish): [docs/politica-financiera.md](docs/politica-financiera.md).

## Architecture

```mermaid
flowchart LR
  B[Browser] -->|httpOnly cookies| W[Next.js]
  W -->|JWT| A[Spring Boot API]
  A --> P[(PostgreSQL + Flyway)]
  A --> S[(S3 files)]
  A -.optional.-> MP[Mercado Pago]
  A -.optional.-> G[Gemini]
  A -.optional.-> C[SMTP]
```

## Stack

Java 17+, Spring Boot 3.5, PostgreSQL, Flyway, Testcontainers, Next.js 16, React 19, TypeScript, Vitest, Playwright.

## Layout

`backend/` API · `apps/web/` web · `deploy/` deployment scripts · `scripts/e2e.sh` disposable end-to-end environment.

## Install, configure, run

```bash
cp .env.example .env && cp .env.example backend/.env   # use your own values
docker compose up -d postgres minio
cd backend && set -a; source .env; set +a; SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
cd apps/web && npm ci && npm run dev
```

## Tests

`cd backend && mvn test` (Docker) · `cd apps/web && npm run lint && npm run typecheck && npm test` · `bash scripts/e2e.sh`

Results for this copy (2026-12-30, local):

| Check | Result |
|---|---|
| API (`mvn test`, Testcontainers) | 214/214 |
| Web lint, types, build | Pass |
| Web Vitest | 42/42 |
| End to end (Playwright) | 17/17 |

The system runs in **simulation mode only** (fictitious data, sandbox gateway). See [docs/modo-simulacion.md](docs/modo-simulacion.md) (Spanish).
| `npm audit --omit=dev` | 0 vulnerabilities |

## Security

httpOnly `SameSite=Strict` cookies; idempotent payments with loan locking; refresh and access-link tokens stored as SHA-256; signed Mercado Pago notifications; database-backed rate limits; only aggregated totals sent to the AI.

## Demo

No public demo linked.

## Technical decisions

Web app as API proxy; a single payment use case keyed by UUID; rate limits in PostgreSQL; delinquency computed on read; hexagonal separation complete only for loans and payments.

## Limitations

- **Mercado Pago is not verified** (neither production nor sandbox).
- Migration `V16` (token hashing) converts data and is irreversible: back up and stop older instances first. Applied to production on 2026-12-30, after a backup.
- A rotated refresh token is rejected, but reusing it does not revoke the other sessions.
- A loan allows only one unconfirmed card charge. If the gateway's answer never arrives (no webhook, no retry with the same key), card charges for that loan stay on hold until reviewed by hand.
- Two consecutive partial charges are not flagged as duplicates; payment links and cash collection are not blocked while a card charge is in flight.
- Refunds are requested, authorized and reconciled in the app, but money is returned outside it.
- The lender's legal status is undetermined, VAT on interest is not modeled, and the late-interest and advance-payment rules need legal review.
- Migration `V17` needs a backup first; it has a tested manual rollback. Not applied to production.
- A collector can only open receipts they uploaded; older receipts are office-only.
- Access tokens stay valid up to 15 minutes after logout.
- No offline mode; phone QR scanning untested; legal review required before real use.

## Status

| Component | Status |
|---|---|
| Loans, payments, roles, portal, routes | Implemented and tested locally |
| Mercado Pago, AI summary, SMTP | Implemented; not verified |
| Token hashing and online payment idempotency | Implemented and tested locally |
| Deployment | Backend on Cloud Run (2026-12-30) |

Part of the development was AI-assisted.
