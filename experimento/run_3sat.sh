#!/usr/bin/env bash
# Execução local do 3SAT. Ex.: ./run_3sat.sh v3_slice --distinct --limit 3     |     ./run_3sat.sh v3_slice --dry-run
# Java 17+ é necessário só para o Slice.java (prompts com {slice}); aponte com JAVA_BIN se o `java` padrão for 8.
set -euo pipefail
cd "$(dirname "$0")"
variant="${1:-v3_slice}"; shift || true
[ -d node_modules ] || npm install
if [ -z "${JAVA_BIN:-}" ]; then
  for j in "$HOME"/.sdkman/candidates/java/{21,17}*/bin/java; do [ -x "$j" ] && JAVA_BIN="$j" && break; done
fi
export JAVA_BIN="${JAVA_BIN:-java}"
[ -f .env ] && exec npx tsx --env-file=.env run_3sat.ts --variant "$variant" "$@" || exec npx tsx run_3sat.ts --variant "$variant" "$@"
