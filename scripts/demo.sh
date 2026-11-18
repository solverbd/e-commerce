#!/usr/bin/env bash
# Developer preview only: the demo profile intentionally allows passwordless staff access.
set -euo pipefail
cd "$(dirname "$0")/.."
command -v mvn >/dev/null || { echo 'Install Maven 3.9+ and JDK 17/21 first.' >&2; exit 1; }
npm ci --no-audit --no-fund
npm run build
exec mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=demo \
  "-Dspring-boot.run.arguments=--spring.web.resources.static-locations=file:$PWD/frontend/dist/"
