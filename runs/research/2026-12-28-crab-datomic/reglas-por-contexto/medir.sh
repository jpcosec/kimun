#!/usr/bin/env bash
# medir.sh PROYECTO [opciones de medir.clj]: corre medir.clj con el candado y el tope de memoria.
set -euo pipefail
aqui="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$aqui/../../../.." && pwd)"
export LC_ALL=C.UTF-8
exec timeout 900 flock /tmp/kimun-bb.lock "$HOME/bin/memcap" 3 bb --config "$repo/bb.edn" "$aqui/medir.clj" "$@"
