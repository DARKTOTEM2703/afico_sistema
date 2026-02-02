.PHONY: help install start stop restart clean logs test health build deploy

# =============================================================================
# AFICO System - Makefile
# Comandos comunes para desarrollo y deployment
# =============================================================================

help: ## Muestra esta ayuda
	@echo "╔════════════════════════════════════════════════════════════════╗"
	@echo "║                                                                ║"
	@echo "║              AFICO - Comandos Disponibles                     ║"
	@echo "║                                                                ║"
	@echo "╚════════════════════════════════════════════════════════════════╝"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-20s\033[0m %s\n", $$1, $$2}'
	@echo ""

# =============================================================================
# DOCKER COMMANDS
# =============================================================================

docker-up: ## Iniciar servicios Docker
	@echo "🐳 Iniciando servicios Docker..."
	docker-compose up -d
	@echo "✅ Servicios iniciados"

docker-down: ## Detener servicios Docker
	@echo "🛑 Deteniendo servicios Docker..."
	docker-compose down
	@echo "✅ Servicios detenidos"

docker-restart: ## Reiniciar servicios Docker
	@echo "🔄 Reiniciando servicios Docker..."
	docker-compose restart
	@echo "✅ Servicios reiniciados"

docker-logs: ## Ver logs de Docker
	docker-compose logs -f

docker-ps: ## Ver estado de containers
	docker-compose ps

docker-clean: ## Limpiar containers, volumes y networks
	@echo "🧹 Limpiando Docker..."
	docker-compose down -v
	docker system prune -f
	@echo "✅ Limpieza completada"

# =============================================================================
# DATABASE COMMANDS
# =============================================================================

db-migrate: ## Ejecutar migraciones de base de datos
	@echo "🗄️  Ejecutando migraciones..."
	cd backend && mvn flyway:migrate
	@echo "✅ Migraciones completadas"

db-info: ## Ver info de migraciones
	cd backend && mvn flyway:info

db-backup: ## Hacer backup de la base de datos
	@echo "💾 Creando backup..."
	docker exec afico_postgres pg_dump -U afico_user afico_core_db > backup-$(shell date +%Y%m%d-%H%M%S).sql
	@echo "✅ Backup creado"

db-restore: ## Restaurar backup (usar: make db-restore FILE=backup.sql)
	@echo "📥 Restaurando backup..."
	docker exec -i afico_postgres psql -U afico_user afico_core_db < $(FILE)
	@echo "✅ Backup restaurado"

# =============================================================================
# BACKEND COMMANDS
# =============================================================================

backend-install: ## Instalar dependencias del backend
	@echo "📦 Instalando dependencias del backend..."
	cd backend && mvn clean install -DskipTests
	@echo "✅ Dependencias instaladas"

backend-compile: ## Compilar backend
	@echo "🔨 Compilando backend..."
	cd backend && mvn clean compile
	@echo "✅ Backend compilado"

backend-test: ## Ejecutar tests del backend
	@echo "🧪 Ejecutando tests..."
	cd backend && mvn test
	@echo "✅ Tests completados"

backend-start: ## Iniciar backend
	@echo "🚀 Iniciando backend..."
	cd backend && ./start-backend.sh

backend-package: ## Empaquetar backend (JAR)
	@echo "📦 Empaquetando backend..."
	cd backend && mvn clean package -DskipTests
	@echo "✅ Backend empaquetado"

# =============================================================================
# FRONTEND COMMANDS
# =============================================================================

frontend-install: ## Instalar dependencias del frontend
	@echo "📦 Instalando dependencias del frontend..."
	cd apps/admin && npm install
	cd apps/cobrador && npm install
	cd apps/cliente && npm install
	@echo "✅ Dependencias instaladas"

frontend-dev: ## Iniciar frontend en modo desarrollo
	@echo "🚀 Iniciando frontend..."
	@echo "Admin:    http://localhost:3002"
	@echo "Cobrador: http://localhost:3001"
	@echo "Cliente:  http://localhost:3003"

admin-dev: ## Iniciar solo Admin app
	cd apps/admin && npm run dev

cobrador-dev: ## Iniciar solo Cobrador app
	cd apps/cobrador && npm run dev

cliente-dev: ## Iniciar solo Cliente app
	cd apps/cliente && npm run dev

frontend-build: ## Build producción del frontend
	@echo "🔨 Building frontend..."
	cd apps/admin && npm run build
	cd apps/cobrador && npm run build
	cd apps/cliente && npm run build
	@echo "✅ Frontend built"

frontend-test: ## Ejecutar tests del frontend
	@echo "🧪 Ejecutando tests..."
	cd apps/admin && npm test
	@echo "✅ Tests completados"

# =============================================================================
# FULL SYSTEM COMMANDS
# =============================================================================

install: docker-up backend-install frontend-install ## Instalar todo el sistema
	@echo "✅ Sistema instalado completamente"

start: docker-up ## Iniciar todo el sistema
	@echo "🚀 Sistema iniciado"
	@echo ""
	@echo "Backend:  http://localhost:8888/afico-core/swagger-ui.html"
	@echo "Admin:    http://localhost:3002"
	@echo "Cobrador: http://localhost:3001"
	@echo "Cliente:  http://localhost:3003"
	@echo "pgAdmin:  http://localhost:8081"
	@echo "MinIO:    http://localhost:9011"

stop: docker-down ## Detener todo el sistema
	@echo "✅ Sistema detenido"

restart: stop start ## Reiniciar todo el sistema
	@echo "✅ Sistema reiniciado"

logs: docker-logs ## Ver logs del sistema

clean: docker-clean ## Limpiar todo (node_modules, target, etc)
	@echo "🧹 Limpiando archivos compilados..."
	rm -rf backend/target
	rm -rf apps/*/node_modules
	rm -rf apps/*/.next
	rm -rf node_modules
	@echo "✅ Limpieza completada"

# =============================================================================
# TESTING & MONITORING
# =============================================================================

health: ## Verificar salud del sistema
	@./scripts/health-check.sh

test: backend-test frontend-test ## Ejecutar todos los tests
	@echo "✅ Todos los tests completados"

# =============================================================================
# SECURITY & CREDENTIALS
# =============================================================================

update-credentials: ## Actualizar credenciales
	@./scripts/update-credentials.sh

# =============================================================================
# DEPLOYMENT
# =============================================================================

deploy-dev: clean install db-migrate start health ## Deploy completo (dev)
	@echo "✅ Deploy development completado"

deploy-prod: ## Deploy a producción (requiere configuración)
	@echo "⚠️  Deploy a producción requiere configuración adicional"
	@echo "Ver: PERFORMANCE_TUNING.md"

# =============================================================================
# UTILITIES
# =============================================================================

stats: ## Ver estadísticas del sistema
	@echo "📊 Estadísticas del sistema:"
	@echo ""
	@echo "Backend:"
	@find backend/src -name "*.java" | wc -l | xargs echo "  Archivos Java:"
	@find backend/src -name "*.java" -exec wc -l {} + | tail -1 | awk '{print "  Líneas de código: " $$1}'
	@echo ""
	@echo "Frontend:"
	@find apps -name "*.tsx" -o -name "*.ts" | wc -l | xargs echo "  Archivos TypeScript:"
	@find apps -name "*.tsx" -o -name "*.ts" -exec wc -l {} + | tail -1 | awk '{print "  Líneas de código: " $$1}'
	@echo ""
	@echo "Docker:"
	@docker ps --filter "name=afico" --format "  {{.Names}}: {{.Status}}"

version: ## Ver versión del sistema
	@echo "AFICO Core Banking System"
	@echo "Version: 1.0.0-SNAPSHOT"
	@echo "Build: $(shell date +%Y%m%d)"
