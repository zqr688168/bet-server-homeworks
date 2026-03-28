#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
JAR="$ROOT/bet-server-homeworks.jar"

if [[ ! -f "$JAR" ]]; then
  echo "Jar not found. Run build.sh first."
  exit 1
fi

# Optional port as first argument (default 8001 in BetServer).
exec java -jar "$JAR" "$@"
