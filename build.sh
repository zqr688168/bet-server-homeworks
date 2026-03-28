#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SRC="$ROOT/src/main/java"
BIN="$ROOT/bin"
JAR="$ROOT/bet-server-homeworks.jar"

rm -rf "$BIN"
mkdir -p "$BIN"

echo "Compiling..."
javac -encoding UTF-8 -d "$BIN" -sourcepath "$SRC" "$SRC/betserver/BetServer.java"

echo "Creating jar..."
rm -f "$JAR"
jar cfe "$JAR" betserver.BetServer -C "$BIN" .

echo "Build complete: $JAR"
