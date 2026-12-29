#!/usr/bin/env bash
# Despliega la app unificada (apps/web) en Vercel como proyecto afico-web.
# Requisitos: `vercel login` hecho y backend ya desplegado con deploy/cloudrun.sh.
# WEB_PROXY_KEY (la llave con la que la web informa a la API la IP real) se lee de Secret Manager o se pide por teclado.
# Uso: API_URL=https://<servicio>.run.app/afico-core bash deploy/vercel.sh
set -euo pipefail

: "${API_URL:?Define API_URL (URL base del backend con context-path, sin /api/v1)}"
API_URL="${API_URL%/}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DIR="$ROOT/apps/web"

echo "Backend: $API_URL"
echo "Proyecto: afico-web"
read -r -p "Escribe SI para desplegar a PRODUCCION en Vercel: " ok
[ "$ok" = "SI" ] || { echo "Cancelado."; exit 1; }

set_env() {
  vercel env rm "$1" production --yes --cwd "$DIR" >/dev/null 2>&1 || true
  printf '%s' "$2" | vercel env add "$1" production --cwd "$DIR" >/dev/null
}

WEB_PROXY_KEY="${WEB_PROXY_KEY:-$(gcloud secrets versions access latest --secret=afico-WEB_PROXY_KEY 2>/dev/null || true)}"
[ -n "$WEB_PROXY_KEY" ] || { read -r -s -p "WEB_PROXY_KEY (la misma del backend): " WEB_PROXY_KEY; echo; }
[ -n "$WEB_PROXY_KEY" ] || { echo "WEB_PROXY_KEY es obligatoria"; exit 1; }

vercel link --yes --project afico-web --cwd "$DIR"
set_env API_URL "$API_URL"
set_env WEB_PROXY_KEY "$WEB_PROXY_KEY"
vercel deploy --prod --yes --cwd "$DIR"
