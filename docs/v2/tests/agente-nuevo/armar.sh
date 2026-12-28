#!/usr/bin/env bash
# Arma el proyecto de ejemplo del agente nuevo en un directorio temporal y lo lleva de una
# revisión a la siguiente. Las fuentes de cada revisión están en proyecto/r1, r2 y r3.
#
#   armar.sh [--hasta N] [DIR]   arma DIR desde cero hasta la revisión N (1 a 3; por defecto 3)
#   armar.sh --avanzar DIR       aplica en DIR la revisión que sigue a la última aplicada
#
# DIR por defecto: uno nuevo de `mktemp -d /tmp/kimun-agente-nuevo-XXXXXX`. Queda así:
#   DIR/proyecto   el proyecto (un repo git, un commit y una etiqueta r1, r2, r3 por revisión)
#   DIR/cache      la caché de kimun de este proyecto (su base vive ahí, no en ~/.cache)
#   DIR/kimun      cómo se invoca kimun sobre el proyecto desde cualquier directorio
#   DIR/encargo.md el encargo del agente, con DIR ya puesto (sale de encargo.md)
#
# Variables:
#   KIMUN_BIN       el kimun que se prueba (por defecto, bin/kimun de este checkout)
#   KIMUN_PREFIJO   comando que antecede a cada llamada (candado, tope de memoria, timeout); vacío por defecto
#   KIMUN_UNA_JVM   1: cada llamada detiene el servicio residente al terminar (máquina compartida)
#   KIMUN_POD, KIMUN_SEMANTIC_PYTHON   si están definidas, quedan fijadas en DIR/kimun
#   SIN_PUBLICAR    1: no llama a kimun después de cada revisión
set -euo pipefail

aqui="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$aqui/../../../.." && pwd)"
fuentes="$aqui/proyecto"
ultima=3

uso() { sed -n '2,19p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 6; }

hasta=$ultima; avanzar=0; dir=""
while [ $# -gt 0 ]; do
  case "$1" in
    --hasta) hasta="${2:-}"; shift 2 ;;
    --avanzar) avanzar=1; shift ;;
    -h|--help) uso ;;
    -*) echo "armar.sh: opción desconocida: $1" >&2; exit 6 ;;
    *) dir="$1"; shift ;;
  esac
done
case "$hasta" in 1|2|3) ;; *) echo "armar.sh: --hasta va de 1 a $ultima" >&2; exit 6 ;; esac

en_git() { git -C "$dir/proyecto" -c user.name="agente-nuevo" -c user.email="agente-nuevo@example.invalid" "$@"; }

aplicada() { # la última revisión aplicada en DIR (0 si ninguna)
  local n=0 r
  for r in 1 2 3; do en_git rev-parse -q --verify "refs/tags/r$r" >/dev/null 2>&1 && n=$r; done
  echo "$n"
}

mensaje() {
  case "$1" in
    1) echo "r1: el README y la configuración dicen OAuth en QA" ;;
    2) echo "r2: la configuración de QA pasa a SAML; el README sigue diciendo OAuth" ;;
    3) echo "r3: el README se corrige: QA usa SAML" ;;
  esac
}

aplicar() { # copia las fuentes de la revisión, hace su commit con fecha fija y la publica
  local n="$1" fecha="2026-12-0${1}T12:00:00Z"
  cp -r "$fuentes/r$n/." "$dir/proyecto/"
  en_git add -A
  GIT_AUTHOR_DATE="$fecha" GIT_COMMITTER_DATE="$fecha" en_git commit -q -m "$(mensaje "$n")"
  en_git tag "r$n"
  echo "r$n $(en_git rev-parse --short HEAD) $(mensaje "$n")"
  if [ "${SIN_PUBLICAR:-0}" != 1 ]; then
    # Hoy kimun no tiene un comando «publicar»: cualquier comando que abre el proyecto deja
    # en su base lo que las fuentes dicen en ese momento. Se usa uno que solo cuenta.
    "$dir/kimun" eval '(summary)' --format text | sed 's/^/   /'
  fi
}

escribir_lanzador() {
  local bin="${KIMUN_BIN:-$repo/bin/kimun}"
  {
    echo '#!/bin/sh'
    echo '# kimun sobre el proyecto de ejemplo, desde cualquier directorio (lo escribe armar.sh).'
    printf 'cd %q || exit 5\n' "$dir/proyecto"
    printf 'export XDG_CACHE_HOME=%q\n' "$dir/cache"
    [ -n "${KIMUN_POD:-}" ] && printf 'export KIMUN_POD=%q\n' "$KIMUN_POD"
    [ -n "${KIMUN_SEMANTIC_PYTHON:-}" ] && printf 'export KIMUN_SEMANTIC_PYTHON=%q\n' "$KIMUN_SEMANTIC_PYTHON"
    echo 'export LC_ALL=C.UTF-8'
    if [ "${KIMUN_UNA_JVM:-0}" = 1 ]; then
      # la llamada y, dentro del mismo prefijo (el candado), la detención del residente
      printf "exec %s sh -c '%s' %q \"\$@\"\n" "${KIMUN_PREFIJO:-}" \
        '"$0" "$@"; rc=$?; "$0" resident stop >/dev/null 2>&1; exit $rc' "$bin"
    else
      printf 'exec %s %q "$@"\n' "${KIMUN_PREFIJO:-}" "$bin"
    fi
  } > "$dir/kimun"
  chmod +x "$dir/kimun"
}

if [ "$avanzar" = 1 ]; then
  [ -n "$dir" ] && [ -d "$dir/proyecto/.git" ] || { echo "armar.sh: --avanzar necesita un DIR ya armado" >&2; exit 6; }
  dir="$(cd "$dir" && pwd)"
  n=$(aplicada)
  [ "$n" -lt "$ultima" ] || { echo "armar.sh: $dir ya está en r$ultima" >&2; exit 1; }
  aplicar $((n + 1))
  exit 0
fi

if [ -z "$dir" ]; then
  dir="$(mktemp -d /tmp/kimun-agente-nuevo-XXXXXX)"
else
  mkdir -p "$dir"
  [ -z "$(ls -A "$dir")" ] || { echo "armar.sh: $dir no está vacío" >&2; exit 6; }
  dir="$(cd "$dir" && pwd)"
fi
mkdir -p "$dir/proyecto" "$dir/cache"
git -C "$dir/proyecto" init -q -b main .
escribir_lanzador
# El encargo sin su cabecera y con el directorio puesto: es lo que se le pasa al agente.
awk 'f; /^# Encargo$/ {f=1}' "$aqui/encargo.md" | sed "s|{{DIR}}|$dir|g" > "$dir/encargo.md"
for n in $(seq 1 "$hasta"); do aplicar "$n"; done
echo "proyecto: $dir/proyecto"
echo "kimun:    $dir/kimun"
echo "encargo:  $dir/encargo.md"
