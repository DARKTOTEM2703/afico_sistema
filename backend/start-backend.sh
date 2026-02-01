#!/bin/bash
# Load environment variables from .env file
if [ -f .env ]; then
    export $(cat .env | grep -v '^#' | xargs)
fi

# Default values for development (override with .env)
export ADMIN_INITIAL_EMAIL=${ADMIN_INITIAL_EMAIL:-admin@example.com}
export ADMIN_INITIAL_PASSWORD=${ADMIN_INITIAL_PASSWORD:-ChangeMe123!}
export ADMIN_INITIAL_NAME=${ADMIN_INITIAL_NAME:-"System Administrator"}
export ADMIN_INITIAL_USERNAME=${ADMIN_INITIAL_USERNAME:-admin}
export SEED_ENABLED=${SEED_ENABLED:-true}

java -jar target/afico-core-banking-1.0.0-SNAPSHOT.jar
