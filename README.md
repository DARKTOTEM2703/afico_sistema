# AFICO

Sistema de préstamos y cobranza: backend Spring Boot y tres apps Next.js.

| Parte | Ruta | Puerto local |
|---|---|---|
| Backend (API, Flyway, Postgres) | `backend/` | 8888, context-path `/afico-core` |
| Admin | `apps/admin` | 3002 |
| Cobrador (móvil, GPS, QR) | `apps/cobrador` | 3001 |
| Cliente (portal por magic link) | `apps/cliente` | 3003 |

Estado actual, decisiones y pendientes: [docs/ESTADO.md](docs/ESTADO.md).

## Desarrollo local
1. `cp .env.example .env` y rellena valores propios. `docker compose up -d` levanta Postgres, Redis, MinIO y pgAdmin.
2. Backend: `cp .env.example backend/.env`, luego `set -a; source backend/.env; set +a` y `cd backend && SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run` (el perfil `dev` carga datos de ejemplo).
3. Apps: en cada `apps/<app>` crea `.env.local` con `NEXT_PUBLIC_*` (ver `.env.example`), `npm ci` y `npm run dev`.
4. Tests: `cd backend && mvn test`; en cada app `npx tsc --noEmit && npm run build`.

## Despliegue
- Backend en Cloud Run: `deploy/cloudrun.sh` (secretos en Secret Manager).
- Frontends en Vercel (`afico-admin`, `afico-cliente`, `afico-cobrador`): `deploy/vercel.sh`.
- Base de datos y archivos: Neon (Postgres y Object Storage).
- Migraciones en `backend/src/main/resources/db/migration`; datos de ejemplo solo en `db/seed` (perfil `dev`).

## Reglas
Los secretos solo viven en variables de entorno o en Secret Manager; `.env` está ignorado por git.
