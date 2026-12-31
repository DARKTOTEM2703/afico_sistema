#!/usr/bin/env bash
# Pruebas de punta a punta en un entorno desechable: Postgres en Docker, API, web y navegador.
# Uso: bash scripts/e2e.sh [argumentos de Playwright]
# Requiere Docker, Maven, Node y, la primera vez, `npx playwright install chromium` en apps/web.
# No lee ningún .env: contraseñas y llaves se generan en cada corrida y la base se destruye al terminar.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK="$(mktemp -d)"
DB_NAME="afico-e2e-$$"
API_PID="" WEB_PID=""

cleanup() {
  [ -z "$WEB_PID" ] || kill "$WEB_PID" 2>/dev/null || true
  [ -z "$API_PID" ] || kill "$API_PID" 2>/dev/null || true
  docker rm -f "$DB_NAME" >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

secret() { openssl rand -hex "$1"; }
free_port() { node -e 'const s=require("net").createServer().listen(0,"127.0.0.1",()=>{console.log(s.address().port);s.close()})'; }
wait_for() { # nombre url pid registro
  for _ in $(seq 120); do
    curl -sf -o /dev/null "$2" && return
    kill -0 "$3" 2>/dev/null || break
    sleep 1
  done
  echo "$1 no arrancó:"; tail -40 "$4"; exit 1
}

API_PORT="$(free_port)" WEB_PORT="$(free_port)"
API_URL="http://localhost:$API_PORT/afico-core"
WEB_URL="http://localhost:$WEB_PORT"
export DEV_ACCOUNTS_PASSWORD="$(secret 12)" POSTGRES_PASSWORD="$(secret 16)" NEXT_TELEMETRY_DISABLED=1

echo "Preparando base, API y web…"
docker run -d --rm --name "$DB_NAME" -e POSTGRES_PASSWORD -e POSTGRES_USER=afico -e POSTGRES_DB=afico \
  -p 127.0.0.1::5432 postgres:16-alpine >/dev/null
DB_PORT="$(docker port "$DB_NAME" 5432/tcp | cut -d: -f2)"
(cd "$ROOT/backend" && mvn -B -q -DskipTests package) &
BUILD_API=$!
(cd "$ROOT/apps/web" && npm run build >"$WORK/build.log" 2>&1) \
  || { tail -40 "$WORK/build.log"; exit 1; }
wait "$BUILD_API"
for _ in $(seq 30); do docker exec "$DB_NAME" pg_isready -q -h 127.0.0.1 -U afico && break; sleep 1; done

JAR="$(ls "$ROOT"/backend/target/afico-core-banking-*.jar)"
# env -i: la API de prueba no hereda credenciales reales que hubiera en la terminal
# Todas las pruebas salen de la misma IP: el límite por minuto se sube aquí (se prueba en el backend)
(cd "$WORK" && exec env -i PATH="$PATH" HOME="$HOME" SPRING_PROFILES_ACTIVE=dev SERVER_PORT="$API_PORT" \
  DB_URL="jdbc:postgresql://127.0.0.1:$DB_PORT/afico" DB_USERNAME=afico DB_PASSWORD="$POSTGRES_PASSWORD" \
  JWT_SECRET="$(secret 48)" STORAGE_ACCESS_KEY="$(secret 8)" STORAGE_SECRET_KEY="$(secret 16)" \
  CORS_ALLOWED_ORIGINS="$WEB_URL" APP_FRONTEND_URL="$WEB_URL" DEV_ACCOUNTS_PASSWORD="$DEV_ACCOUNTS_PASSWORD" RATE_LIMIT_REQUESTS_PER_MINUTE=3000 \
  java -Xmx512m -jar "$JAR" >"$WORK/api.log" 2>&1) &
API_PID=$!
(cd "$ROOT/apps/web" && API_URL="$API_URL" exec node node_modules/next/dist/bin/next start -p "$WEB_PORT" >"$WORK/web.log" 2>&1) &
WEB_PID=$!
wait_for "La API" "$API_URL/actuator/health" "$API_PID" "$WORK/api.log"
wait_for "La web" "$WEB_URL/login" "$WEB_PID" "$WORK/web.log"

cd "$ROOT/apps/web"
E2E_WEB_URL="$WEB_URL" npx playwright test "$@"
