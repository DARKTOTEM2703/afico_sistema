#!/usr/bin/env bash
# Despliega las 3 apps en Vercel como proyectos afico-admin, afico-cliente y afico-cobrador.
# Requisitos: `npx vercel login` hecho y backend ya desplegado.
# Uso: API_URL=https://<servicio>.run.app/afico-core bash deploy/vercel.sh [admin cliente cobrador]
# Las NEXT_PUBLIC_* se incrustan al compilar: por eso se definen antes de desplegar.
set -euo pipefail

: "${API_URL:?Define API_URL (URL base del backend con context-path, sin /api/v1)}"
API_URL="${API_URL%/}"
WS_BASE="${API_URL/#https:/wss:}"; WS_BASE="${WS_BASE/#http:/ws:}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APPS=("$@"); [ ${#APPS[@]} -gt 0 ] || APPS=(admin cliente cobrador)
VERCEL=(npx --yes vercel)

echo "Backend: $API_URL"
echo "Proyectos: ${APPS[*]/#/afico-}"
read -r -p "Escribe SI para desplegar a PRODUCCION en Vercel: " ok
[ "$ok" = "SI" ] || { echo "Cancelado."; exit 1; }

set_env() { # app nombre valor
  "${VERCEL[@]}" env rm "$2" production --yes --cwd "$ROOT/apps/$1" >/dev/null 2>&1 || true
  printf '%s' "$3" | "${VERCEL[@]}" env add "$2" production --cwd "$ROOT/apps/$1" >/dev/null
}

for app in "${APPS[@]}"; do
  dir="$ROOT/apps/$app"
  [ -d "$dir" ] || { echo "App desconocida: $app"; exit 1; }
  echo "== afico-$app"
  "${VERCEL[@]}" link --yes --project "afico-$app" --cwd "$dir"
  set_env "$app" NEXT_PUBLIC_API_URL "$API_URL/api/v1"
  set_env "$app" NEXT_PUBLIC_WS_URL "$WS_BASE/ws"
  [ "$app" = "admin" ] && set_env "$app" NEXT_PUBLIC_GPS_WS_URL "$WS_BASE/ws-gps"
  "${VERCEL[@]}" deploy --prod --yes --cwd "$dir"
done

echo
echo "Siguiente paso: pon las URLs de Vercel en CORS del backend, por ejemplo:"
echo "  gcloud run services update afico-backend --region <region> --update-env-vars '^@^CORS_ALLOWED_ORIGINS=https://mi-app.vercel.app,https://mi-app.vercel.app,https://mi-app.vercel.app'"
