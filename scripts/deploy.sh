#!/usr/bin/env bash
# Trusted, dedicated production runner; secrets stay in an existing host-owned file.
set -euo pipefail
: "${MARKET_IMAGE:?CI must pass an immutable image digest}" "${COMPOSE_ENV_FILE:?Set production env file path}"
: "${MARKET_COMPOSE_PROJECT:?Set the existing Compose project name}"
[[ $MARKET_IMAGE =~ ^ghcr\.io/[a-z0-9._/-]+@sha256:[0-9a-f]{64}$ && -r $COMPOSE_ENV_FILE ]]
compose=(docker compose -p "$MARKET_COMPOSE_PROJECT" --env-file "$COMPOSE_ENV_FILE" -f compose.yaml)
current=$("${compose[@]}" ps -q market)
old=''
if [[ -n $current ]]; then old=$(docker inspect --format '{{.Image}}' "$current"); fi
"${compose[@]}" pull market
if "${compose[@]}" up -d --no-build market && bindings=$("${compose[@]}" port market 8080) && [[ -n $bindings ]]; then
  first=${bindings%%$'\n'*}; port=${first##*:}
  for _ in {1..24}; do
    if curl --silent --fail --max-time 5 "http://127.0.0.1:$port/api/store" | python3 -c 'import sys,json; d=json.load(sys.stdin); assert isinstance(d.get("products"),list) and d.get("demo") is False' 2>/dev/null; then
      echo 'Live market ready.'
      exit 0
    fi
    sleep 5
  done
fi
if [[ -n $old ]]; then
  docker tag "$old" fruitpop-market:rollback
  MARKET_IMAGE=fruitpop-market:rollback "${compose[@]}" up -d --no-build --no-deps market
else
  "${compose[@]}" stop market
fi
exit 1
