#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"
PORT="${PORT:-8080}"

mkdir -p out/main
find src/main/java -name '*.java' > out/sources.txt
javac --release 17 -encoding UTF-8 -d out/main @out/sources.txt
cp -r src/main/resources/* out/main/

echo "Launching AetherKeep on http://localhost:${PORT} (demo mode enabled)..."
exec java -cp out/main io.aetherkeep.Main --port "${PORT}" --demo
