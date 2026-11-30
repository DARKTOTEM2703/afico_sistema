#!/bin/bash
set -e

# =============================================================================
# Script de Health Check para sistema AFICO
# Verifica el estado de todos los servicios
# =============================================================================

# Colores
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Contadores
TOTAL_CHECKS=0
PASSED_CHECKS=0
FAILED_CHECKS=0

echo "╔════════════════════════════════════════════════════════════════════════╗"
echo "║                                                                        ║"
echo "║                   AFICO - SYSTEM HEALTH CHECK                         ║"
echo "║                                                                        ║"
echo "╚════════════════════════════════════════════════════════════════════════╝"
echo ""

# Función para verificar servicios
check_service() {
    local service_name=$1
    local url=$2
    local expected_status=$3
    
    TOTAL_CHECKS=$((TOTAL_CHECKS + 1))
    
    echo -n "Checking ${service_name}... "
    
    if response=$(curl -s -o /dev/null -w "%{http_code}" --connect-timeout 5 "$url" 2>/dev/null); then
        if [ "$response" -eq "$expected_status" ]; then
            echo -e "${GREEN}✓ OK${NC} (HTTP $response)"
            PASSED_CHECKS=$((PASSED_CHECKS + 1))
            return 0
        else
            echo -e "${YELLOW}⚠ WARNING${NC} (HTTP $response, expected $expected_status)"
            FAILED_CHECKS=$((FAILED_CHECKS + 1))
            return 1
        fi
    else
        echo -e "${RED}✗ FAILED${NC} (Connection refused)"
        FAILED_CHECKS=$((FAILED_CHECKS + 1))
        return 1
    fi
}

# Función para verificar puertos
check_port() {
    local service_name=$1
    local host=$2
    local port=$3
    
    TOTAL_CHECKS=$((TOTAL_CHECKS + 1))
    
    echo -n "Checking ${service_name} port... "
    
    if nc -z -w5 "$host" "$port" 2>/dev/null; then
        echo -e "${GREEN}✓ OK${NC} (Port $port open)"
        PASSED_CHECKS=$((PASSED_CHECKS + 1))
        return 0
    else
        echo -e "${RED}✗ FAILED${NC} (Port $port closed)"
        FAILED_CHECKS=$((FAILED_CHECKS + 1))
        return 1
    fi
}

# Función para verificar Docker containers
check_docker() {
    local container_name=$1
    
    TOTAL_CHECKS=$((TOTAL_CHECKS + 1))
    
    echo -n "Checking Docker container: ${container_name}... "
    
    if docker ps --filter "name=${container_name}" --filter "status=running" | grep -q "${container_name}"; then
        echo -e "${GREEN}✓ RUNNING${NC}"
        PASSED_CHECKS=$((PASSED_CHECKS + 1))
        return 0
    else
        echo -e "${RED}✗ NOT RUNNING${NC}"
        FAILED_CHECKS=$((FAILED_CHECKS + 1))
        return 1
    fi
}

echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  DOCKER CONTAINERS"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

check_docker "afico_postgres"
check_docker "afico_redis"
check_docker "afico_minio"
check_docker "afico_pgadmin"

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  DATABASE & CACHE"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

check_port "PostgreSQL" "localhost" 5433
check_port "Redis" "localhost" 6379
check_port "MinIO" "localhost" 9010
check_port "MinIO Console" "localhost" 9011
check_port "pgAdmin" "localhost" 8081

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  BACKEND API"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

check_service "Backend Health" "http://localhost:8888/afico-core/actuator/health" 200
check_service "Backend Info" "http://localhost:8888/afico-core/actuator/info" 200
check_service "Swagger UI" "http://localhost:8888/afico-core/swagger-ui.html" 200
check_service "API Docs" "http://localhost:8888/afico-core/v3/api-docs" 200

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  FRONTEND APPS"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

check_service "Admin App" "http://localhost:3002" 200
check_service "Cobrador App" "http://localhost:3001" 200
check_service "Cliente App" "http://localhost:3003" 200

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  SUMMARY"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

echo ""
echo "Total Checks: $TOTAL_CHECKS"
echo -e "${GREEN}Passed: $PASSED_CHECKS${NC}"
echo -e "${RED}Failed: $FAILED_CHECKS${NC}"

HEALTH_PERCENTAGE=$((PASSED_CHECKS * 100 / TOTAL_CHECKS))

echo ""
if [ $HEALTH_PERCENTAGE -ge 90 ]; then
    echo -e "Overall Health: ${GREEN}${HEALTH_PERCENTAGE}% - EXCELLENT ✓${NC}"
    exit 0
elif [ $HEALTH_PERCENTAGE -ge 70 ]; then
    echo -e "Overall Health: ${YELLOW}${HEALTH_PERCENTAGE}% - GOOD ⚠${NC}"
    exit 0
elif [ $HEALTH_PERCENTAGE -ge 50 ]; then
    echo -e "Overall Health: ${YELLOW}${HEALTH_PERCENTAGE}% - DEGRADED ⚠${NC}"
    exit 1
else
    echo -e "Overall Health: ${RED}${HEALTH_PERCENTAGE}% - CRITICAL ✗${NC}"
    exit 1
fi
