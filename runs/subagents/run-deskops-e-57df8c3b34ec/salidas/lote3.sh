#!/usr/bin/env bash
# verificación final: cada llamada toma el candado por su cuenta (KIMUN_PREFIJO) y detiene el residente
W=/home/jp/proyectos/kimun/.worktrees/deskops-e-57df8c3b34ec
O=/tmp/kz0-out
export KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter
export KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python
export KIMUN_PREFIJO="timeout 900 flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3"
export KIMUN_UNA_JVM=1
cd "$W"
{ time docs/v2/tests/agente-nuevo/armar.sh ; echo "[rc=$?]"; } > $O/b3-armar.txt 2>&1
D=$(sed -n 's/^kimun: *//p' $O/b3-armar.txt | xargs dirname); echo "$D" > $O/dir3
cat "$D/kimun" >> $O/b3-armar.txt
cd /tmp
run() { echo; echo "\$ (cwd $(pwd)) DIR/kimun $*"; "$D/kimun" "$@" 2>&1; echo "[rc=$?]"; }
{
  run declare about --path README.md --format text
  run eval '(validate-shapes)' --format text
  run sparql 'SELECT ?g ?modo WHERE { GRAPH ?g { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo } }' --format text
  run eval --memory '(do (assert-prop "despliegue/modo-de-autenticacion" api-de-pagos OAuth) (validate-shapes))' --format text
  run resident status --format text
  echo; echo '$ git status --short; git log'; git -C "$D/proyecto" status --short; git -C "$D/proyecto" log --format='%h %d %s'
  echo; echo '$ armar.sh --avanzar DIR'; "$W/docs/v2/tests/agente-nuevo/armar.sh" --avanzar "$D"; echo "[rc=$?]"
  echo; echo '$ sin KIMUN_SEMANTIC_PYTHON: eval (validate-shapes)'
  ( cd "$D/proyecto" && env -u KIMUN_SEMANTIC_PYTHON XDG_CACHE_HOME="$D/cache" LC_ALL=C.UTF-8 timeout 900 flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 sh -c '"$0" "$@"; rc=$?; "$0" resident stop >/dev/null 2>&1; exit $rc' "$W/bin/kimun" eval '(validate-shapes)' --format text 2>&1 | cut -c1-700; echo "[rc=$?]" )
} > $O/b3-uso.txt 2>&1
cd "$W"
{ timeout 900 flock /tmp/kimun-bb.lock env KIMUN_POD=$KIMUN_POD /home/jp/bin/memcap 3 bb lint; echo "[rc=$?]"; } > $O/b3-lint.txt 2>&1
pgrep -af "kimun-agente-nuevo" > $O/b3-procs.txt
echo FIN > $O/b3-fin.txt
