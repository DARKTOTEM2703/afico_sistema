#!/usr/bin/env bash
# Activa el correo o Mercado Pago en la API ya publicada, sin reconstruirla. Las claves se piden por teclado.
# Uso: bash deploy/configurar.sh correo | mercadopago
set -euo pipefail

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"; REGION="${REGION:-us-east1}"; SERVICE="${SERVICE:-afico-backend}"
# Si existe la configuración "afico" de gcloud se usa esa, sin cambiar la activa
if [ -z "${CLOUDSDK_ACTIVE_CONFIG_NAME:-}" ] && gcloud config configurations describe afico >/dev/null 2>&1; then
  export CLOUDSDK_ACTIVE_CONFIG_NAME=afico
fi
export CLOUDSDK_CORE_PROJECT="$PROJECT_ID"

save_secret() { # nombre valor
  gcloud secrets describe "afico-$1" >/dev/null 2>&1 || gcloud secrets create "afico-$1" --replication-policy=automatic >/dev/null
  printf '%s' "$2" | gcloud secrets versions add "afico-$1" --data-file=- >/dev/null
}
secret_ref() { printf '%s=afico-%s:latest' "$1" "$1"; } # variable de la API -> secreto guardado
ask_hidden() { read -r -s -p "$1: " REPLY; echo; REPLY="${REPLY//[[:space:]]/}"; [ -n "$REPLY" ] || { echo "Dato obligatorio"; exit 1; }; }

case "${1:-}" in
  correo)
    HOST="${MAIL_HOST:-smtp.gmail.com}"
    read -r -p "Cuenta de Gmail que enviará los correos: " MAIL_USER
    [[ "$MAIL_USER" =~ ^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+$ ]] || { echo "Correo no válido"; exit 1; }
    ask_hidden "Contraseña de aplicación (16 letras, no se ve al escribir)"; PASS="$REPLY"
    echo "Enviando un correo de prueba a $MAIL_USER..."
    HOST="$HOST" MAIL_USER="$MAIL_USER" PASS="$PASS" python3 - <<'PY' || { echo "No se cambió nada en la app."; exit 1; }
import os, smtplib, ssl, sys
from email.message import EmailMessage
user = os.environ["MAIL_USER"]
m = EmailMessage(); m["From"] = m["To"] = user; m["Subject"] = "Prueba de correo de AFICO"
m.set_content("El correo de AFICO quedó bien configurado.")
try:
    with smtplib.SMTP(os.environ["HOST"], 587, timeout=20) as s:
        s.starttls(context=ssl.create_default_context()); s.login(user, os.environ["PASS"]); s.send_message(m)
except (smtplib.SMTPAuthenticationError, smtplib.SMTPServerDisconnected):  # Gmail a veces corta en vez de responder
    sys.exit("El servidor rechazó la cuenta o la contraseña de aplicación.")
except (OSError, smtplib.SMTPException) as e:
    sys.exit(f"No se pudo enviar: {type(e).__name__}")
PY
    save_secret MAIL_PASSWORD "$PASS"
    gcloud run services update "$SERVICE" --region "$REGION" --quiet \
      --update-env-vars "MAIL_HOST=$HOST,MAIL_USERNAME=$MAIL_USER,APP_EMAIL_FROM=$MAIL_USER" \
      --update-secrets "$(secret_ref MAIL_PASSWORD)"
    echo "Listo: la app ya envía correos desde $MAIL_USER." ;;
  mercadopago)
    ask_hidden "Access token de Mercado Pago"; TOKEN="$REPLY"
    ask_hidden "Clave secreta del webhook"; KEY="$REPLY"
    save_secret MERCADOPAGO_ACCESS_TOKEN "$TOKEN"; save_secret MERCADOPAGO_WEBHOOK_SECRET_KEY "$KEY"
    gcloud run services update "$SERVICE" --region "$REGION" --quiet --update-secrets \
      "$(secret_ref MERCADOPAGO_ACCESS_TOKEN),$(secret_ref MERCADOPAGO_WEBHOOK_SECRET_KEY)"
    echo "Listo. Falta probar un cobro." ;;
  *) echo "Uso: bash deploy/configurar.sh correo | mercadopago"; exit 1 ;;
esac
