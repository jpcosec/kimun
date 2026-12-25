#!/usr/bin/env bash
# Downloads the libraries that bb, poly, the tests and the service use, trying again when a
# repository refuses (Maven Central answers 429 to a machine that asks too much).
cd "$(dirname "$0")/.." || exit 1
fetch() {
  local wait
  for wait in 15 45 0; do
    "$@" >/dev/null && return
    [ "$wait" = 0 ] || sleep "$wait"
  done
  echo "could not download: $*" >&2
  exit 1
}
fetch bb prepare
fetch clojure -P -M:poly
fetch clojure -P -M:dev:test
for project in projects/*/deps.edn; do
  (cd "$(dirname "$project")" && fetch clojure -P) || exit 1
done
