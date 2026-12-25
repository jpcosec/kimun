#!/usr/bin/env bash
# `poly check`, where a warning also fails: poly itself exits 0 with warnings.
set -uo pipefail
out=$(clojure -M:poly check color-mode:none 2>&1)
status=$?
printf '%s\n' "$out"
[ "$status" -eq 0 ] || exit "$status"
if grep -qE '^ *Warning [0-9]+:' <<<"$out"; then exit 1; fi
