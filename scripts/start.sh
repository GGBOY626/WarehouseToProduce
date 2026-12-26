#!/usr/bin/env bash
set -euo pipefail
PROJECT_DIR="${PROJECT_DIR:-/opt/warehouse-system/compose}"
cd "$PROJECT_DIR"
if [ ! -f .env ]; then
  echo "Missing $PROJECT_DIR/.env. Copy .env.example to .env and set strong passwords first." >&2
  exit 1
fi
docker compose up -d --build
printf '\nWarehouse stack started. Grafana: http://127.0.0.1:3000  Prometheus: http://127.0.0.1:9090\n'
