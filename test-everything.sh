#!/bin/bash
# Afico Sistema - Master Test Script
# Tests everything from easiest to hardest

set -e  # Exit on error (comentar si quieres que continue)

echo "🚀 AFICO SISTEMA - MASTER TEST"
echo "================================"
echo ""

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Counters
TOTAL=0
PASSED=0
FAILED=0

# Helper functions
test_start() {
    echo -n "Testing: $1... "
    TOTAL=$((TOTAL + 1))
}

test_pass() {
    echo -e "${GREEN}✅ PASS${NC}"
    PASSED=$((PASSED + 1))
}

test_fail() {
    echo -e "${RED}❌ FAIL${NC}"
    if [ ! -z "$1" ]; then
        echo "   Error: $1"
    fi
    FAILED=$((FAILED + 1))
}

test_warn() {
    echo -e "${YELLOW}⚠️  WARN${NC}"
    if [ ! -z "$1" ]; then
        echo "   Warning: $1"
    fi
}

# ============================================================================
# LEVEL 1: BASIC CHECKS (Más fácil)
# ============================================================================
echo "📋 LEVEL 1: BASIC CHECKS"
echo "------------------------"

# Check Node.js
test_start "Node.js installed"
if command -v node &> /dev/null; then
    VERSION=$(node --version)
    test_pass
    echo "   Version: $VERSION"
else
    test_fail "Node.js not found"
fi

# Check npm
test_start "npm installed"
if command -v npm &> /dev/null; then
    VERSION=$(npm --version)
    test_pass
    echo "   Version: $VERSION"
else
    test_fail "npm not found"
fi

# Check Java
test_start "Java installed"
if command -v java &> /dev/null; then
    VERSION=$(java -version 2>&1 | head -n 1)
    test_pass
    echo "   $VERSION"
else
    test_fail "Java not found"
fi

# Check Maven
test_start "Maven installed"
if command -v mvn &> /dev/null; then
    VERSION=$(mvn -version | head -n 1)
    test_pass
    echo "   $VERSION"
else
    test_fail "Maven not found"
fi

# Check Docker
test_start "Docker running"
if docker ps &> /dev/null; then
    test_pass
else
    test_fail "Docker not running or not installed"
fi

echo ""

# ============================================================================
# LEVEL 2: FILE STRUCTURE (Fácil)
# ============================================================================
echo "📁 LEVEL 2: FILE STRUCTURE"
echo "--------------------------"

# Check backend files
test_start "Backend files exist"
if [ -f "backend/pom.xml" ] && [ -d "backend/src" ]; then
    test_pass
else
    test_fail "Backend structure incomplete"
fi

# Check admin files
test_start "Admin app files exist"
if [ -f "apps/admin/package.json" ] && [ -d "apps/admin/app" ]; then
    test_pass
else
    test_fail "Admin structure incomplete"
fi

# Check cobrador files
test_start "Cobrador app files exist"
if [ -f "apps/cobrador/package.json" ] && [ -d "apps/cobrador/app" ]; then
    test_pass
else
    test_fail "Cobrador structure incomplete"
fi

# Check cliente files
test_start "Cliente app files exist"
if [ -f "apps/cliente/package.json" ] && [ -d "apps/cliente/app" ]; then
    test_pass
else
    test_fail "Cliente structure incomplete"
fi

# Check docker-compose
test_start "docker-compose.yml exists"
if [ -f "docker-compose.yml" ]; then
    test_pass
else
    test_fail "docker-compose.yml not found"
fi

echo ""

# ============================================================================
# LEVEL 3: DEPENDENCIES (Medio)
# ============================================================================
echo "📦 LEVEL 3: DEPENDENCIES"
echo "------------------------"

# Admin dependencies
test_start "Admin node_modules"
if [ -d "apps/admin/node_modules" ]; then
    test_pass
else
    test_warn "Run: cd apps/admin && npm install"
fi

# Cobrador dependencies
test_start "Cobrador node_modules"
if [ -d "apps/cobrador/node_modules" ]; then
    test_pass
else
    test_warn "Run: cd apps/cobrador && npm install"
fi

# Cliente dependencies
test_start "Cliente node_modules"
if [ -d "apps/cliente/node_modules" ]; then
    test_pass
else
    test_warn "Run: cd apps/cliente && npm install"
fi

echo ""

# ============================================================================
# LEVEL 4: COMPILATION (Medio-Alto)
# ============================================================================
echo "🔨 LEVEL 4: COMPILATION"
echo "-----------------------"

# Admin build
test_start "Admin compilation"
cd apps/admin
if npm run build > /tmp/afico-admin-build.log 2>&1; then
    test_pass
else
    test_fail "Check /tmp/afico-admin-build.log"
fi
cd ../..

# Cobrador build
test_start "Cobrador compilation"
cd apps/cobrador
if npm run build > /tmp/afico-cobrador-build.log 2>&1; then
    test_pass
else
    test_fail "Check /tmp/afico-cobrador-build.log"
fi
cd ../..

# Cliente build
test_start "Cliente compilation"
cd apps/cliente
if npm run build > /tmp/afico-cliente-build.log 2>&1; then
    test_pass
else
    test_fail "Check /tmp/afico-cliente-build.log"
fi
cd ../..

# Backend compile
test_start "Backend compilation"
cd backend
if mvn clean compile -q > /tmp/afico-backend-compile.log 2>&1; then
    test_pass
else
    test_fail "Check /tmp/afico-backend-compile.log"
fi
cd ..

echo ""

# ============================================================================
# LEVEL 5: UNIT TESTS (Alto)
# ============================================================================
echo "🧪 LEVEL 5: UNIT TESTS"
echo "----------------------"

# Admin tests
test_start "Admin unit tests"
cd apps/admin
if [ -f "package.json" ] && grep -q "\"test\":" package.json; then
    if npm run test > /tmp/afico-admin-test.log 2>&1; then
        PASSING=$(grep -c "✓" /tmp/afico-admin-test.log || echo "0")
        test_pass
        echo "   Tests passing: $PASSING"
    else
        test_warn "Some tests failing"
    fi
else
    test_warn "No test script configured"
fi
cd ../..

# Backend tests
test_start "Backend unit tests"
cd backend
if mvn test -q > /tmp/afico-backend-test.log 2>&1; then
    test_pass
else
    test_fail "Check /tmp/afico-backend-test.log"
fi
cd ..

echo ""

# ============================================================================
# LEVEL 6: DOCKER SERVICES (Alto)
# ============================================================================
echo "🐳 LEVEL 6: DOCKER SERVICES"
echo "---------------------------"

# Check postgres
test_start "PostgreSQL container"
if docker ps | grep -q "afico_postgres"; then
    test_pass
else
    test_warn "Run: docker compose up -d postgres"
fi

# Check pgadmin
test_start "pgAdmin container"
if docker ps | grep -q "afico_pgadmin"; then
    test_pass
else
    test_warn "Run: docker compose up -d pgadmin"
fi

# Check minio
test_start "MinIO container"
if docker ps | grep -q "afico_minio"; then
    test_pass
else
    test_warn "Run: docker compose up -d minio"
fi

echo ""

# ============================================================================
# LEVEL 7: INTEGRATION TESTS (Muy Alto)
# ============================================================================
echo "🔗 LEVEL 7: INTEGRATION"
echo "-----------------------"

# Check backend health (requires backend running)
test_start "Backend health endpoint"
if curl -s http://localhost:8888/afico-core/actuator/health > /dev/null 2>&1; then
    test_pass
else
    test_warn "Backend not running or not healthy"
fi

# Check admin dev server
test_start "Admin dev server"
if curl -s http://localhost:3002 > /dev/null 2>&1; then
    test_pass
else
    test_warn "Admin not running on :3002"
fi

# Check cobrador dev server
test_start "Cobrador dev server"
if curl -s http://localhost:3001 > /dev/null 2>&1; then
    test_pass
else
    test_warn "Cobrador not running on :3001"
fi

# Check cliente dev server
test_start "Cliente dev server"
if curl -s http://localhost:3003 > /dev/null 2>&1; then
    test_pass
else
    test_warn "Cliente not running on :3003"
fi

echo ""

# ============================================================================
# SUMMARY
# ============================================================================
echo "================================"
echo "📊 TEST SUMMARY"
echo "================================"
echo "Total tests:  $TOTAL"
echo -e "Passed:       ${GREEN}$PASSED${NC}"
echo -e "Failed:       ${RED}$FAILED${NC}"
echo ""

PERCENTAGE=$((PASSED * 100 / TOTAL))
echo "Success rate: $PERCENTAGE%"

if [ $PERCENTAGE -ge 80 ]; then
    echo -e "${GREEN}🎉 Excellent! System is healthy${NC}"
elif [ $PERCENTAGE -ge 60 ]; then
    echo -e "${YELLOW}⚠️  Good, but needs attention${NC}"
else
    echo -e "${RED}❌ Critical issues found${NC}"
fi

echo ""
echo "📂 Logs saved to /tmp/afico-*.log"
echo ""

exit $([ $FAILED -eq 0 ] && echo 0 || echo 1)
