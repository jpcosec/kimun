#!/usr/bin/env bash
# correr.sh SCRIPT.clj [args]: corre un script de esta carpeta en Babashka, con el candado,
# el tope de memoria y el entorno de docs/operacion-agentes.md.
set -euo pipefail
aqui="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$aqui/../../../.." && pwd)"
export LC_ALL=C.UTF-8
export KIMUN_POD="${KIMUN_POD:-/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter}"
export KIMUN_SEMANTIC_PYTHON="${KIMUN_SEMANTIC_PYTHON:-/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python}"
script="$1"; shift
cd "$repo"
exec timeout "${TOPE_S:-900}" flock /tmp/kimun-bb.lock "$HOME/bin/memcap" "${MEM_GB:-3}" bb --config "$repo/bb.edn" "$aqui/$script" "$@"
