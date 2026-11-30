#!/usr/bin/env bash
# Despliega el backend en Cloud Run con costo acotado (1 instancia max, escala a 0).
# Uso: PROJECT_ID=mi-proyecto CORS_ALLOWED_ORIGINS=https://mi-app.vercel.app bash deploy/cloudrun.sh
# Los secretos se piden por teclado y se guardan en Secret Manager; nunca se escriben en disco.
set -euo pipefail

: "${PROJECT_ID:?Define PROJECT_ID (proyecto GCP con facturacion activa)}"
: "${CORS_ALLOWED_ORIGINS:?Define CORS_ALLOWED_ORIGINS (URLs de Vercel separadas por coma)}"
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
  secretmanager.googleapis.com artifactregistry.googleapis.com

put_secret() { # nombre valor
  if gcloud secrets describe "$1" >/dev/null 2>&1; then
    printf '%s' "$2" | gcloud secrets versions add "$1" --data-file=- >/dev/null
  else
    printf '%s' "$2" | gcloud secrets create "$1" --data-file=- --replication-policy=automatic >/dev/null
  fi
}
ask_secret() { # nombre
  local v; read -r -s -p "$1: " v; echo
  [ -n "$v" ] || { echo "$1 vacio"; exit 1; }
  put_secret "afico-$1" "$v"
}

for s in DB_PASSWORD STORAGE_ACCESS_KEY STORAGE_SECRET_KEY ADMIN_INITIAL_PASSWORD MERCADOPAGO_ACCESS_TOKEN MAIL_PASSWORD; do
  ask_secret "$s"
done
put_secret afico-JWT_SECRET "$(openssl rand -base64 72 | tr -d '\n')"
put_secret afico-REDIS_PASSWORD "$(openssl rand -hex 16)"

# La cuenta de ejecucion de Cloud Run debe leer los secretos
PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
SA="${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:$SA" --role=roles/secretmanager.secretAccessor >/dev/null

SECRET_MAP=""
for s in DB_PASSWORD STORAGE_ACCESS_KEY STORAGE_SECRET_KEY ADMIN_INITIAL_PASSWORD MERCADOPAGO_ACCESS_TOKEN MAIL_PASSWORD JWT_SECRET REDIS_PASSWORD; do
  SECRET_MAP="${SECRET_MAP:+$SECRET_MAP,}$s=afico-$s:latest"
done

gcloud run deploy "$SERVICE" \
  --source "$ROOT/backend" \
  --region "$REGION" \
  --port 8888 \
  --allow-unauthenticated \
  --min-instances 0 --max-instances 1 \
  --cpu 1 --memory 1Gi --timeout 60 \
  --set-env-vars "^|^DB_URL=$DB_URL|DB_USERNAME=$DB_USERNAME|STORAGE_URL=$STORAGE_URL|STORAGE_BUCKET=$STORAGE_BUCKET|STORAGE_REGION=$STORAGE_REGION|CORS_ALLOWED_ORIGINS=$CORS_ALLOWED_ORIGINS|JWT_EXPIRATION_MS=3600000|JWT_REFRESH_EXPIRATION_MS=604800000|MAIL_USERNAME=${MAIL_USERNAME:-noreply@localhost}" \
  --set-secrets "$SECRET_MAP"

URL="$(gcloud run services describe "$SERVICE" --region "$REGION" --format='value(status.url)')"
echo "Backend: $URL/afico-core  (usa $URL/afico-core/api/v1 como NEXT_PUBLIC_API_URL en Vercel)"

if [ -n "${BILLING_ACCOUNT:-}" ]; then
  gcloud billing budgets create --billing-account="$BILLING_ACCOUNT" \
    --display-name="afico-limite" --budget-amount="${BUDGET_USD:-5}USD" \
    --threshold-rule=percent=0.5 --threshold-rule=percent=1.0
  echo "Presupuesto de alerta creado (solo avisa, no corta el gasto)."
fi
