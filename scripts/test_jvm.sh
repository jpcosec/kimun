#!/usr/bin/env bash
# The test suite on the JVM, split among parallel processes.
#   scripts/test_jvm.sh [FILTER…]     PARTS=2 processes by default
#   ON=bb scripts/test_jvm.sh [FILTER…]     what `bb test` runs, on Babashka
# Prints failures and one TOTAL per part; exits 1 when any part is red.
set -uo pipefail
cd "$(dirname "$0")/.."
parts=${PARTS:-2}
logs=$(mktemp -d)
run=(clojure -J-Xmx1500m -M:dev:test)
if [ "${ON:-jvm}" = bb ]; then run=(bb); else clojure -P -M:dev:test >/dev/null || exit 1; fi
# what the tests read is cached here, never in the cache of the user
export XDG_CACHE_HOME="$logs/cache"
pids=()
for ((i = 0; i < parts; i++)); do
  "${run[@]}" scripts/test_jvm.clj "$i" "$parts" "$@" >"$logs/$i.log" 2>&1 &
  pids+=($!)
done
status=0
for pid in "${pids[@]}"; do wait "$pid" || status=1; done
grep -hE -A8 '^(FAIL|ERROR) in|^CRASH' "$logs"/*.log | cut -c1-400
for ((i = 0; i < parts; i++)); do
  grep -hE '^(RED|TOTAL|  *[0-9]+ ms)' "$logs/$i.log" || tail -n 20 "$logs/$i.log"
done
rm -rf "$logs"
exit $status
