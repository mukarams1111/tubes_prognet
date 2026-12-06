#!/usr/bin/env bash
set -e

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

JAR="target/KantinQueue-1.0.jar"
if [ ! -f "$JAR" ]; then
    echo "[ERROR] Fat jar belum dibangun. Jalankan: mvn clean package"
    exit 1
fi

echo "[*] Menjalankan KantinQueue Client..."
exec java -jar "$JAR"