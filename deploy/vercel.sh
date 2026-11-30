#!/usr/bin/env bash
# Despliega la app unificada (apps/web) en Vercel como proyecto afico-web.
# Requisitos: `vercel login` hecho y backend ya desplegado.
# Uso: API_URL=https://<servicio>.run.app/afico-core bash deploy/vercel.sh
set -euo pipefail

: "${API_URL:?Define API_URL (URL base del backend con context-path, sin /api/v1)}"
API_URL="${API_URL%/}"
WS_BASE="${API_URL/#https:/wss:}"; WS_BASE="${WS_BASE/#http:/ws:}"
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

vercel link --yes --project afico-web --cwd "$DIR"
set_env NEXT_PUBLIC_API_URL "$API_URL/api/v1"
set_env NEXT_PUBLIC_WS_URL "$WS_BASE/ws"
set_env NEXT_PUBLIC_GPS_WS_URL "$WS_BASE/ws-gps"
vercel deploy --prod --yes --cwd "$DIR"
