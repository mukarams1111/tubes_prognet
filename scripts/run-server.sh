#!/usr/bin/env bash
# ================================================
#  KantinQueue - Server Launcher (Unix)
#  Jalankan dari root project:
#    scripts/run-server.sh [port]
# ================================================
set -e

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

JAR="target/KantinQueue-1.0.jar"
if [ ! -f "$JAR" ]; then
    echo "[ERROR] Fat jar belum dibangun. Jalankan: mvn clean package"
    exit 1
fi

PORT="${1:-5555}"
echo "[*] Menjalankan KantinQueue Server di port $PORT..."
exec java -cp "$JAR" kantinqueue.server.KantinServer "$PORT"