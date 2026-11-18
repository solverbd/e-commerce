#!/usr/bin/env bash
# Exercise the gating / rollback logic without a registry, daemon, network or deployment credentials.
set -euo pipefail
cd "$(dirname "$0")/.."
scratch=$(mktemp -d); trap 'rm -rf "$scratch"' EXIT
export DEPLOY_TRACE="$scratch/trace" COMPOSE_ENV_FILE="$scratch/fake.env" MARKET_COMPOSE_PROJECT=fixture
export MARKET_IMAGE="ghcr.io/fixture/fruitpop@sha256:$(printf '%064d' 1)"
touch "$COMPOSE_ENV_FILE"
cat > "$scratch/docker" <<'STUB'
#!/bin/sh
printf '%s %s\n' "$MARKET_IMAGE" "$*" >> "$DEPLOY_TRACE"
case "$*" in
  *'ps -q market') echo fixture-container;;
  'inspect '*) echo sha256:previous;;
  *'port market 8080') echo 127.0.0.1:8080;;
esac
STUB
cat > "$scratch/curl" <<'STUB'
#!/bin/sh
printf '{"products":[],"demo":%s}\n' "$PROBE_DEMO"
STUB
printf '#!/bin/sh\nexit 0\n' > "$scratch/sleep"
chmod +x "$scratch/docker" "$scratch/curl" "$scratch/sleep"; export PATH="$scratch:$PATH"
PROBE_DEMO=false bash scripts/deploy.sh
grep -Fq 'pull market' "$DEPLOY_TRACE"
if grep -q rollback "$DEPLOY_TRACE"; then exit 1; fi
if PROBE_DEMO=true bash scripts/deploy.sh; then echo 'Demo deployment should have been rejected'; exit 1; fi
grep -Fq 'tag sha256:previous fruitpop-market:rollback' "$DEPLOY_TRACE"
grep -Eq '^fruitpop-market:rollback .*up -d --no-build --no-deps market' "$DEPLOY_TRACE"
echo 'Verified readiness gate and rollback behavior with isolated stubs.'
