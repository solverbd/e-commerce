#!/usr/bin/env bash
# Local UI + API using the same MySQL store and credentials as the normal application.
set -euo pipefail
cd "$(dirname "$0")/.."
command -v mvn >/dev/null || { echo 'Install Maven 3.9+ and JDK 17/21 first.' >&2; exit 1; }
: "${DB_URL:?Export the JDBC URL of the existing MySQL store}" "${DB_PASSWORD:?Export the store DB_PASSWORD}" "${ADMIN_PASSWORD:?Export the store ADMIN_PASSWORD}"
echo "Starting the normal store, not a disposable demo. Changes persist in your configured MySQL." >&2
npm ci --no-audit --no-fund
npm run build
exec mvn -f backend/pom.xml spring-boot:run \
  "-Dspring-boot.run.arguments=--spring.web.resources.static-locations=file:$PWD/frontend/dist/ --app.admin-ui=file:$PWD/admin/dist/"
