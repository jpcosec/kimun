#!/usr/bin/env bash
# Qué contesta hoy `kimun doctor`, y qué otros comandos hablan de la instalación.
#   doctor.sh DIR [VACIO]
# DIR: un ejemplo armado con docs/v2/tests/agente-nuevo/armar.sh (usa DIR/kimun, que ya trae el
# candado, el tope de memoria y la detención del residente). VACIO: un directorio vacío, fuera de
# todo repo git, donde se corre el mismo kimun sin proyecto (por defecto no se corre).
# Imprime cada comando, su salida y su código de salida.
set -uo pipefail
dir="$(cd "$1" && pwd)"; vacio="${2:-}"
k="$dir/kimun"
echo "# revisión: $(git -C "$dir/proyecto" describe --tags) $(git -C "$dir/proyecto" log -1 --format=%s)"
correr() { echo; echo "\$ kimun $*"; "$k" "$@" 2>&1; echo "[código $?]"; }
correr help doctor
correr doctor --format text
correr doctor --format edn
correr doctor --full --format text
correr help pod
correr help resident
correr pod status --format text
correr resident status --format text
correr --version
if [ -n "$vacio" ]; then
  vacio="$(cd "$vacio" && pwd)"
  # el mismo lanzador, parado en el directorio vacío y con su propia caché
  sed -e "s|^cd .*|cd $vacio \|\| exit 5|" -e "s|^export XDG_CACHE_HOME=.*|export XDG_CACHE_HOME=$vacio/.cache|" "$k" > "$vacio/kimun.sh"
  chmod +x "$vacio/kimun.sh"; k="$vacio/kimun.sh"
  echo; echo "# sin proyecto: $vacio (vacío, sin git, sin kimun/)"
  correr doctor --format text
  correr doctor --format edn
  echo; echo "# sin el pod de tree-sitter ni el Python del motor semántico (variables apuntando a nada)"
  sed -i -e 's|^export KIMUN_POD=.*|export KIMUN_POD=/no/existe/pod|' -e 's|^export KIMUN_SEMANTIC_PYTHON=.*|export KIMUN_SEMANTIC_PYTHON=/no/existe/python|' "$k"
  correr doctor --format text
  sed -e 's|^export KIMUN_POD=.*|export KIMUN_POD=/no/existe/pod|' -e 's|^export KIMUN_SEMANTIC_PYTHON=.*|export KIMUN_SEMANTIC_PYTHON=/no/existe/python|' "$dir/kimun" > "$vacio/kimun-roto.sh"
  chmod +x "$vacio/kimun-roto.sh"; k="$vacio/kimun-roto.sh"
  echo; echo "# el proyecto de ejemplo, con las dos variables apuntando a nada"
  correr doctor --format text
fi
