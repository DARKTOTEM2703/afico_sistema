#!/bin/bash
set -e

# =============================================================================
# Script para actualizar credenciales débiles con valores seguros
# =============================================================================

echo "🔐 AFICO - Actualización de Credenciales de Seguridad"
echo "======================================================"
echo ""

# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Verificar que estamos en el directorio raíz del proyecto
if [ ! -f "docker-compose.yml" ]; then
    echo -e "${RED}Error: Este script debe ejecutarse desde el directorio raíz del proyecto${NC}"
    exit 1
fi

# Generar credenciales seguras
echo "📝 Generando credenciales seguras..."
JWT_SECRET=$(openssl rand -base64 48)
ADMIN_PASSWORD=$(openssl rand -base64 32)
DB_PASSWORD=$(openssl rand -base64 24)
REDIS_PASSWORD=$(openssl rand -base64 24)
MINIO_ACCESS_KEY=$(openssl rand -hex 16)
MINIO_SECRET_KEY=$(openssl rand -hex 32)
PGADMIN_PASSWORD=$(openssl rand -base64 16)

echo -e "${GREEN}✅ Credenciales generadas${NC}"
echo ""

# ============================================================================
# Actualizar .env principal (Docker Compose)
# ============================================================================
echo "📄 Actualizando .env principal (Docker Compose)..."

if [ ! -f ".env" ]; then
    echo -e "${YELLOW}⚠️  Archivo .env no existe, creando desde .env.example...${NC}"
    cp .env.example .env
fi

# Actualizar PostgreSQL password
sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=${DB_PASSWORD}|" .env

# Actualizar MinIO credentials
sed -i "s|^MINIO_ROOT_USER=.*|MINIO_ROOT_USER=${MINIO_ACCESS_KEY}|" .env
sed -i "s|^MINIO_ROOT_PASSWORD=.*|MINIO_ROOT_PASSWORD=${MINIO_SECRET_KEY}|" .env

# Actualizar pgAdmin password
sed -i "s|^PGADMIN_DEFAULT_PASSWORD=.*|PGADMIN_DEFAULT_PASSWORD=${PGADMIN_PASSWORD}|" .env

echo -e "${GREEN}✅ .env actualizado${NC}"

# ============================================================================
# Actualizar backend/.env (Spring Boot)
# ============================================================================
echo "📄 Actualizando backend/.env (Spring Boot)..."

if [ ! -f "backend/.env" ]; then
    echo -e "${YELLOW}⚠️  Archivo backend/.env no existe, creando desde backend/.env.example...${NC}"
    cp backend/.env.example backend/.env
fi

# Actualizar JWT Secret
sed -i "s|^JWT_SECRET=.*|JWT_SECRET=${JWT_SECRET}|" backend/.env

# Actualizar DB Password (debe coincidir con Docker)
sed -i "s|^DB_PASSWORD=.*|DB_PASSWORD=${DB_PASSWORD}|" backend/.env

# Actualizar Admin Password
sed -i "s|^ADMIN_INITIAL_PASSWORD=.*|ADMIN_INITIAL_PASSWORD=${ADMIN_PASSWORD}|" backend/.env

# Actualizar Redis Password
sed -i "s|^REDIS_PASSWORD=.*|REDIS_PASSWORD=${REDIS_PASSWORD}|" backend/.env

# Actualizar MinIO (debe coincidir con Docker)
sed -i "s|^MINIO_ACCESS_KEY=.*|MINIO_ACCESS_KEY=${MINIO_ACCESS_KEY}|" backend/.env
sed -i "s|^MINIO_SECRET_KEY=.*|MINIO_SECRET_KEY=${MINIO_SECRET_KEY}|" backend/.env

echo -e "${GREEN}✅ backend/.env actualizado${NC}"
echo ""

# ============================================================================
# Guardar credenciales en archivo seguro
# ============================================================================
CREDENTIALS_FILE="credentials-$(date +%Y%m%d-%H%M%S).txt"

cat > "$CREDENTIALS_FILE" << EOF
╔════════════════════════════════════════════════════════════════════════╗
║                                                                        ║
║               AFICO - CREDENCIALES SEGURAS GENERADAS                  ║
║                                                                        ║
║  ⚠️  IMPORTANTE: Guarda este archivo en un lugar seguro               ║
║  ⚠️  NO lo subas a Git o lo compartas públicamente                    ║
║  ⚠️  Elimínalo después de guardar las credenciales                    ║
║                                                                        ║
╚════════════════════════════════════════════════════════════════════════╝

Generado: $(date)

══════════════════════════════════════════════════════════════════════════
 BACKEND (Spring Boot)
══════════════════════════════════════════════════════════════════════════

JWT_SECRET:
${JWT_SECRET}

ADMIN_INITIAL_PASSWORD:
${ADMIN_PASSWORD}

DB_PASSWORD:
${DB_PASSWORD}

REDIS_PASSWORD:
${REDIS_PASSWORD}

══════════════════════════════════════════════════════════════════════════
 DOCKER SERVICES
══════════════════════════════════════════════════════════════════════════

PostgreSQL:
  Usuario: afico_user
  Contraseña: ${DB_PASSWORD}
  Base de Datos: afico_core_db

MinIO (S3):
  Access Key: ${MINIO_ACCESS_KEY}
  Secret Key: ${MINIO_SECRET_KEY}

pgAdmin:
  Email: admin@afico.local
  Contraseña: ${PGADMIN_PASSWORD}

══════════════════════════════════════════════════════════════════════════
 PRIMER LOGIN ADMIN
══════════════════════════════════════════════════════════════════════════

Email: admin@example.com
Contraseña temporal: ${ADMIN_PASSWORD}

⚠️  IMPORTANTE: El administrador DEBE cambiar su contraseña después del
   primer login por seguridad.

══════════════════════════════════════════════════════════════════════════
 INSTRUCCIONES
══════════════════════════════════════════════════════════════════════════

1. Reiniciar servicios Docker:
   docker-compose down
   docker-compose up -d

2. Reiniciar backend Spring Boot:
   cd backend
   ./start-backend.sh

3. Iniciar sesión como admin y cambiar contraseña inmediatamente

4. Guardar estas credenciales en:
   - Un gestor de contraseñas (1Password, Bitwarden, etc.)
   - Un archivo encriptado
   - Un almacenamiento seguro

5. Eliminar este archivo:
   rm $CREDENTIALS_FILE

══════════════════════════════════════════════════════════════════════════
EOF

chmod 600 "$CREDENTIALS_FILE"

echo -e "${GREEN}✅ Credenciales guardadas en: ${CREDENTIALS_FILE}${NC}"
echo ""
echo "╔════════════════════════════════════════════════════════════════════════╗"
echo "║                                                                        ║"
echo "║                    ✅ ACTUALIZACIÓN COMPLETADA                        ║"
echo "║                                                                        ║"
echo "╚════════════════════════════════════════════════════════════════════════╝"
echo ""
echo "📋 Próximos pasos:"
echo ""
echo "1️⃣  Revisa las credenciales en: ${CREDENTIALS_FILE}"
echo "2️⃣  Reinicia los servicios Docker:"
echo "    ${YELLOW}docker-compose down && docker-compose up -d${NC}"
echo "3️⃣  Reinicia el backend:"
echo "    ${YELLOW}cd backend && ./start-backend.sh${NC}"
echo "4️⃣  Guarda las credenciales en un lugar seguro"
echo "5️⃣  Elimina el archivo de credenciales:"
echo "    ${YELLOW}rm ${CREDENTIALS_FILE}${NC}"
echo ""
echo -e "${YELLOW}⚠️  IMPORTANTE:${NC} El primer administrador DEBE cambiar su contraseña"
echo "   después del primer login."
echo ""
