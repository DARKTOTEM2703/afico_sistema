#!/bin/bash

# Script de verificación del sistema de rastreo GPS
# Uso: bash check-gps.sh

echo "🔍 Verificando Sistema de Rastreo GPS"
echo "=================================="

# Colores
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Verificar que el servidor esté corriendo
echo -e "\n${YELLOW}1. Verificando servidores...${NC}"

# Cobrador app
if curl -s http://localhost:3000 > /dev/null; then
    echo -e "${GREEN}✅${NC} Cobrador app corriendo en http://localhost:3000"
else
    echo -e "${RED}❌${NC} Cobrador app NO está corriendo"
    echo "   Inicia con: cd apps/cobrador && npm run dev"
fi

# Admin app
if curl -s http://localhost:3001 > /dev/null; then
    echo -e "${GREEN}✅${NC} Admin app corriendo en http://localhost:3001"
else
    echo -e "${RED}❌${NC} Admin app NO está corriendo"
    echo "   Inicia con: cd apps/admin && npm run dev"
fi

# Backend
if curl -s http://localhost:8888 > /dev/null; then
    echo -e "${GREEN}✅${NC} Backend corriendo en http://localhost:8888"
else
    echo -e "${RED}❌${NC} Backend NO está corriendo"
    echo "   Inicia con: cd backend && ./mvnw spring-boot:run"
fi

# Verificar endpoints API
echo -e "\n${YELLOW}2. Verificando endpoints API...${NC}"

# GET /api/collectors/location
echo -n "   GET /api/collectors/location ... "
if curl -s http://localhost:3000/api/collectors/location > /dev/null 2>&1; then
    echo -e "${GREEN}✅${NC}"
    echo "   Respuesta actual:"
    curl -s http://localhost:3000/api/collectors/location | head -c 200
    echo ""
else
    echo -e "${RED}❌${NC}"
fi

# POST /api/collectors/location (prueba)
echo -n "   POST /api/collectors/location ... "
RESPONSE=$(curl -s -X POST http://localhost:3000/api/collectors/location \
  -H "Content-Type: application/json" \
  -d '{
    "collectorId": "test-collector",
    "latitude": 19.4326,
    "longitude": -99.1332,
    "accuracy": 10,
    "timestamp": '$(date +%s000)'
  }')

if echo "$RESPONSE" | grep -q "success"; then
    echo -e "${GREEN}✅${NC}"
else
    echo -e "${RED}❌${NC}"
    echo "   Respuesta: $RESPONSE"
fi

# GET test-location
echo -n "   GET /api/test-location ... "
if curl -s http://localhost:3000/api/test-location > /dev/null 2>&1; then
    echo -e "${GREEN}✅${NC}"
    echo "   Creando datos de prueba..."
    curl -s http://localhost:3000/api/test-location > /dev/null
    sleep 1
    echo "   Datos creados. Ver en admin con:"
    echo "   → http://localhost:3001/app/collectors-tracking"
else
    echo -e "${RED}❌${NC}"
fi

# Verificar archivos clave
echo -e "\n${YELLOW}3. Verificando archivos clave...${NC}"

FILES=(
    "apps/cobrador/app/api/collectors/location/route.ts"
    "apps/cobrador/app/api/test-location/route.ts"
    "apps/cobrador/lib/services/geolocation.service.ts"
    "apps/cobrador/components/afico/views/map-view.tsx"
    "apps/admin/components/views/collectors-map.tsx"
)

for file in "${FILES[@]}"; do
    if [ -f "$file" ]; then
        echo -e "${GREEN}✅${NC} $file"
    else
        echo -e "${RED}❌${NC} $file"
    fi
done

echo -e "\n${YELLOW}Resumen:${NC}"
echo "=================================="
echo "📱 Cobrador: Envía GPS cada 30 segundos"
echo "🔄 Polling: Admin obtiene datos cada 10 segundos"
echo "📍 Mapas: OpenStreetMap + Leaflet"
echo "🟢 Estado: Active (<5min) | 🟡 Inactive (5-15min) | 🔴 Offline (>15min)"
echo ""
echo "🧪 Para pruebas rápidas:"
echo "   curl http://localhost:3000/api/test-location"
echo ""
echo "🎯 Acceso:"
echo "   Cobrador: http://localhost:3000"
echo "   Admin:    http://localhost:3001/app/collectors-tracking"
