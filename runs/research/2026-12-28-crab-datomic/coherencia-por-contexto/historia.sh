#!/usr/bin/env bash
# Qué guarda kimun hoy de la corrección del README (r2 -> r3): la resolución «corregir, con historia».
#   historia.sh DIR   (DIR en r3)
set -uo pipefail
dir="$1"
k="$dir/kimun"
echo "# revisión: $(git -C "$dir/proyecto" describe --tags) $(git -C "$dir/proyecto" log -1 --format=%s)"
correr() { echo; echo "\$ kimun $*"; "$k" "$@" 2>&1; echo "[código $?]"; }
correr publications diff 2 3 --format text
correr publications show 2 --context qa --format text
correr eval '(certainty "prop:b2db2b87")' --format text
correr declare about --proposition b2db2b87 --format text
