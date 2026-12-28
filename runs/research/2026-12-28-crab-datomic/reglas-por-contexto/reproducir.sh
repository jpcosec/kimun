#!/usr/bin/env bash
# Reproduce el hallazgo D9 sobre el proyecto de ejemplo en la revisión en que esté DIR.
#   reproducir.sh DIR   (DIR armado con docs/v2/tests/agente-nuevo/armar.sh; usa DIR/kimun)
# Imprime cada comando, su salida y su código de salida.
set -uo pipefail
dir="$1"
k="$dir/kimun"
echo "# revisión: $(git -C "$dir/proyecto" describe --tags) $(git -C "$dir/proyecto" log -1 --format=%s)"
correr() { echo; echo "\$ kimun $*"; "$k" "$@" 2>&1; echo "[código $?]"; }
correr eval '(validate-shapes)' --format text
correr eval '(mapv (juxt :context (comp :term :b)) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
correr check api-de-pagos --context qa --format text
correr doctor --format text
