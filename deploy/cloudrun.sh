#!/usr/bin/env bash
# Despliega el backend en Cloud Run con costo acotado (1 instancia max, escala a 0).
# Uso: PROJECT_ID=mi-proyecto APP_FRONTEND_URL=https://mi-app.vercel.app ADMIN_INITIAL_EMAIL=... bash deploy/cloudrun.sh
# Los secretos se piden por teclado y se guardan en Secret Manager; nunca se escriben en disco.
# Opcionales: ENABLE_AI=si (resumen con Gemini en Agent Platform; tiene costo por uso); MAIL_HOST, MAIL_USERNAME y APP_EMAIL_FROM (correo); CORS_ALLOWED_ORIGINS si hay más de un origen.
set -euo pipefail

: "${PROJECT_ID:?Define PROJECT_ID (proyecto GCP con facturacion activa)}"
: "${APP_FRONTEND_URL:?Define APP_FRONTEND_URL (URL publica de la app web, sin diagonal final)}"
: "${ADMIN_INITIAL_EMAIL:?Define ADMIN_INITIAL_EMAIL (correo del primer administrador)}"
CORS_ALLOWED_ORIGINS="${CORS_ALLOWED_ORIGINS:-$APP_FRONTEND_URL}"
REGION="${REGION:-us-east1}"
SERVICE="${SERVICE:-afico-backend}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="$ROOT/backend/.env"

public() { grep -E "^$1=" "$ENV_FILE" | head -1 | cut -d= -f2-; }
DB_URL="$(public DB_URL)"; DB_USERNAME="$(public DB_USERNAME)"
STORAGE_URL="${STORAGE_URL:-$(public STORAGE_URL)}"; STORAGE_URL="${STORAGE_URL:-$(public MINIO_URL)}"
STORAGE_BUCKET="${STORAGE_BUCKET:-$(public STORAGE_BUCKET)}"; STORAGE_BUCKET="${STORAGE_BUCKET:-$(public MINIO_BUCKET)}"
STORAGE_REGION="${STORAGE_REGION:-$(public STORAGE_REGION)}"; STORAGE_REGION="${STORAGE_REGION:-$(public MINIO_REGION)}"

echo "Proyecto: $PROJECT_ID | Region: $REGION | Servicio: $SERVICE"
echo "Esto habilita APIs, crea secretos y despliega (puede generar costo). "
read -r -p "Escribe SI para continuar: " ok
[ "$ok" = "SI" ] || { echo "Cancelado."; exit 1; }

gcloud config set project "$PROJECT_ID" >/dev/null
gcloud services enable run.googleapis.com cloudbuild.googleapis.com \
  secretmanager.googleapis.com artifactregistry.googleapis.com aiplatform.googleapis.com

put_secret() { # nombre valor
  if gcloud secrets describe "$1" >/dev/null 2>&1; then
    printf '%s' "$2" | gcloud secrets versions add "$1" --data-file=- >/dev/null
  else
    printf '%s' "$2" | gcloud secrets create "$1" --data-file=- --replication-policy=automatic >/dev/null
  fi
}
has_secret() { gcloud secrets describe "afico-$1" >/dev/null 2>&1; }
SECRET_MAP=""
use_secret() { SECRET_MAP="${SECRET_MAP:+$SECRET_MAP,}$1=afico-$1:latest"; }
ask_secret() { # nombre que_pasa_sin_el (vacio = obligatorio)
  local v hint="${2:-obligatorio}"
  if has_secret "$1"; then hint="Enter conserva el actual"; fi
  read -r -s -p "$1 ($hint): " v; echo
  if [ -n "$v" ]; then
    put_secret "afico-$1" "$v"
  elif ! has_secret "$1"; then
    [ -n "${2:-}" ] && return
    echo "$1 es obligatorio"; exit 1
  fi
  use_secret "$1"
}

# --set-env-vars reemplaza todo: se conservan el correo y la IA que ya estaban activos
current_env() {
  gcloud run services describe "$SERVICE" --region "$REGION" --format=json 2>/dev/null |
    python3 -c 'import json,sys; e=json.load(sys.stdin)["spec"]["template"]["spec"]["containers"][0].get("env",[]); print(next((x.get("value","") for x in e if x["name"]==sys.argv[1]),""))' "$1" 2>/dev/null || true
}
for v in MAIL_HOST MAIL_USERNAME APP_EMAIL_FROM AI_MODEL; do
  [ -n "${!v:-}" ] || printf -v "$v" '%s' "$(current_env "$v")"
done
if [ -z "${ENABLE_AI:-}" ] && [ -n "$(current_env AI_GOOGLE_PROJECT)" ]; then ENABLE_AI=si; fi

for s in DB_PASSWORD STORAGE_ACCESS_KEY STORAGE_SECRET_KEY ADMIN_INITIAL_PASSWORD; do
  ask_secret "$s"
done
ask_secret MERCADOPAGO_ACCESS_TOKEN "Enter = sin pagos en linea"
ask_secret MERCADOPAGO_WEBHOOK_SECRET_KEY "Enter = se rechazan los avisos de Mercado Pago"
[ -z "${MAIL_HOST:-}" ] || ask_secret MAIL_PASSWORD
# La llave de sesiones se crea una sola vez: cambiarla en cada despliegue cerraria todas las sesiones
has_secret JWT_SECRET || put_secret afico-JWT_SECRET "$(openssl rand -base64 72 | tr -d '\n')"
use_secret JWT_SECRET
# Llave con la que la web demuestra ser ella al informar la IP real; deploy/vercel.sh lee la misma
has_secret WEB_PROXY_KEY || put_secret afico-WEB_PROXY_KEY "$(openssl rand -hex 32)"
use_secret WEB_PROXY_KEY

# La cuenta de ejecucion de Cloud Run debe leer los secretos
PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
SA="${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:$SA" --role=roles/secretmanager.secretAccessor >/dev/null

# TRUSTED_PROXIES=1 supone que Cloud Run agrega la IP real al final de X-Forwarded-For.
# Si se pone un balanceador delante hay que subirlo a 2.
ENV_VARS="DB_URL=$DB_URL|DB_USERNAME=$DB_USERNAME|STORAGE_URL=$STORAGE_URL|STORAGE_BUCKET=$STORAGE_BUCKET|STORAGE_REGION=$STORAGE_REGION"
ENV_VARS="$ENV_VARS|CORS_ALLOWED_ORIGINS=$CORS_ALLOWED_ORIGINS|APP_FRONTEND_URL=$APP_FRONTEND_URL|ADMIN_INITIAL_EMAIL=$ADMIN_INITIAL_EMAIL|TRUSTED_PROXIES=1"
# Resumen con IA: Gemini por Agent Platform, con la identidad del servicio
if [ "${ENABLE_AI:-no}" = "si" ]; then
  gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:$SA" --role=roles/aiplatform.user >/dev/null
  ENV_VARS="$ENV_VARS|AI_GOOGLE_PROJECT=$PROJECT_ID|AI_MODEL=${AI_MODEL:-gemini-3.8-flash}"
fi
for v in MAIL_HOST MAIL_USERNAME APP_EMAIL_FROM; do
  [ -z "${!v:-}" ] || ENV_VARS="$ENV_VARS|$v=${!v}"
done

service_url() { gcloud run services describe "$SERVICE" --region "$REGION" --format='value(status.url)' 2>/dev/null; }
# Mercado Pago avisa los pagos a esta URL; en el primer despliegue todavia no existe y se agrega al final
KNOWN_URL="$(service_url || true)"
[ -z "$KNOWN_URL" ] || ENV_VARS="$ENV_VARS|APP_BACKEND_URL=$KNOWN_URL"

gcloud run deploy "$SERVICE" \
  --source "$ROOT/backend" \
  --region "$REGION" \
  --port 8888 \
  --allow-unauthenticated \
  --min-instances 0 --max-instances 1 \
  --cpu 1 --memory 1Gi --timeout 150 \
  --set-env-vars "^|^$ENV_VARS" \
  --set-secrets "$SECRET_MAP"

URL="$(service_url)"
[ "$URL" = "$KNOWN_URL" ] || gcloud run services update "$SERVICE" --region "$REGION" --update-env-vars "APP_BACKEND_URL=$URL" >/dev/null
echo "Backend: $URL/afico-core  (usa API_URL=$URL/afico-core con deploy/vercel.sh)"

if [ -n "${BILLING_ACCOUNT:-}" ]; then
  gcloud billing budgets create --billing-account="$BILLING_ACCOUNT" \
    --display-name="afico-limite" --budget-amount="${BUDGET_USD:-5}USD" \
    --threshold-rule=percent=0.5 --threshold-rule=percent=1.0
  echo "Presupuesto de alerta creado (solo avisa, no corta el gasto)."
fi
