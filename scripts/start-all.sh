#!/usr/bin/env bash

# Start all frontend Next.js apps on specified ports and backend (Spring Boot)
# Usage: ./scripts/start-all.sh

set -e

ROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)

# Los secretos viven en .env (ignorado por git); el backend ya no trae valores por defecto.
if [ -f "$ROOT_DIR/.env" ]; then set -a; . "$ROOT_DIR/.env"; set +a; fi

# Start cobrador (port 3001)
echo "Starting cobrador on http://localhost:3001"
(cd "$ROOT_DIR/apps/cobrador" && npm run dev > ../../logs/cobrador.log 2>&1 &) 

# Start admin (port 3002)
echo "Starting admin on http://localhost:3002"
(cd "$ROOT_DIR/apps/admin" && npm run dev > ../../logs/admin.log 2>&1 &) 

# Start cliente (port 3003)
echo "Starting cliente on http://localhost:3003"
(cd "$ROOT_DIR/apps/cliente" && npm run dev > ../../logs/cliente.log 2>&1 &) 

echo "Starting backend (Spring Boot) on http://localhost:8888/afico-core"
# Start backend (Spring Boot) on port 8888
echo "Starting backend (Spring Boot) on http://localhost:8888/afico-core"
if [ -f "$ROOT_DIR/backend/mvnw" ]; then
	echo "Using project wrapper ./mvnw"
	(cd "$ROOT_DIR/backend" && ./mvnw spring-boot:run > ../logs/backend.log 2>&1 &)
else
	if command -v mvn >/dev/null 2>&1; then
		echo "Using system mvn"
		(cd "$ROOT_DIR/backend" && mvn spring-boot:run > ../logs/backend.log 2>&1 &)
	else
		echo "Maven not found; backend not started" > "$ROOT_DIR/logs/backend.log"
		echo "Maven not found; backend not started"
	fi
fi

echo "All services started. Check logs in /scripts/../logs/"
