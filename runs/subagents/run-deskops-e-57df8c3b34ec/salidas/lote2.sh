#!/usr/bin/env bash
A=/home/jp/proyectos/kimun/.worktrees/deskops-e-57df8c3b34ec/docs/v2/tests/agente-nuevo
export KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter
export KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python
export KIMUN_PREFIJO="timeout 200 /home/jp/bin/memcap 3"
export KIMUN_RESIDENT_IDLE_MS=120000
O=/tmp/kz0-out
D=$(mktemp -d /tmp/kimun-agente-nuevo-XXXXXX); rmdir "$D"; echo "$D" > $O/dir2
K="$D/kimun"
run() { echo; echo "\$ kimun $*"; "$K" "$@" 2>&1; echo "[rc=$?]"; }
gs() { echo; echo "\$ git status --short"; git -C "$D/proyecto" status --short; echo "[fin]"; }
"$A/armar.sh" --hasta 1 "$D" > $O/b2-armar.txt 2>&1
{ # especulación en r1
  run eval '(what-if (quote (despliegue/modo-de-autenticacion api-de-pagos SAML)))' --format text
  run eval --memory '(do (assert-prop despliegue/modo-de-autenticacion api-de-pagos SAML) (validate-shapes))' --format text
  run eval --memory '(do (assert-prop "despliegue/modo-de-autenticacion" api-de-pagos SAML) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
  run eval --memory --read-only '(do (assert-prop "despliegue/modo-de-autenticacion" api-de-pagos SAML) (validate-shapes))' --format text
  run eval '(q {:r "despliegue/modo-de-autenticacion" :context "qa"})' --format text
  run eval '(validate-shapes)' --format text
  gs
  run declare add --to kimun/qa.clj '(modo-de-autenticacion api-de-pagos SAML)' --format text
  gs
  run eval '(validate-shapes)' --format text
  echo '$ git checkout -- kimun/qa.clj'; git -C "$D/proyecto" checkout -- kimun/qa.clj; gs
  run declare add --to kimun/produccion.clj '(modo-de-autenticacion api-de-pagos SAML)' --format text
  run eval '(validate-shapes)' --format text
  echo '$ git checkout -- kimun/produccion.clj'; git -C "$D/proyecto" checkout -- kimun/produccion.clj; gs
  run history list --format text
} > $O/b2-r1.txt 2>&1
"$A/armar.sh" --avanzar "$D" >> $O/b2-armar.txt 2>&1
"$A/armar.sh" --avanzar "$D" >> $O/b2-armar.txt 2>&1
{
  ( cd / ; run eval '(sdk-catalog)' --format edn | cut -c1-3000 )
  run eval '(map :name (:functions (first (sdk-catalog))))' --format text
  run declare about --proposition 9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce --format text
  run eval '(certainty "prop:9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce")' --format text
  run eval '(operational-value "prop:9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce" {:context "qa"})' --format text
  run graph node prop:9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce --format text
  run eval '(q {:r "despliegue/modo-de-autenticacion" :context "qa"})' --format text
  run declare about --proposition b2db2b871cdeef8d2b6cf18e9967fc2d8b9611592bf6c0e1ac6c260792ce9add --format text
  run stores changed --since r2 --format text
  run declare anchors --since r2 --format text
  run stores seen --format text
  run eval '(d-q (quote [:find ?id :where [?p :prop/id ?id] [?p :prop/context "qa"]]))' --format text
  run eval '(d-q (quote [:find ?p ?a ?v :where [?p :prop/id "b2db2b871cdeef8d2b6cf18e9967fc2d8b9611592bf6c0e1ac6c260792ce9add"] [?p ?a ?v]]))' --format text
  run sparql 'SELECT ?modo WHERE { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo }' --context qa --format text
  run sparql 'SELECT ?modo WHERE { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo }' --context produccion --format text
  run sparql 'SELECT ?modo WHERE { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo }' --format text
  run sparql 'SELECT ?g ?modo WHERE { GRAPH ?g { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo } }' --format text
  run eval '(export-rdf {:format :trig :contexts ["qa"]})' --format edn -o /tmp/kz0-out/qa-export.edn
  run eval '(export-rdf {:format :turtle :contexts ["qa"]})' --format text
  run eval '(export-rdf-check {:format :trig :contexts ["qa"]})' --format text
  run help --format text
  gs
  ( cd /tmp ; echo; echo '$ (desde /tmp) kimun --store DIR/proyecto declare about --path README.md'; env LC_ALL=C.UTF-8 XDG_CACHE_HOME="$D/cache" KIMUN_POD=$KIMUN_POD timeout 200 /home/jp/bin/memcap 3 /home/jp/proyectos/kimun/.worktrees/deskops-e-57df8c3b34ec/bin/kimun --store "$D/proyecto" declare about --path README.md --format text 2>&1 | cut -c1-600; echo "[rc=$?]" )
} > $O/b2-r3.txt 2>&1
"$K" resident stop > $O/b2-stop.txt 2>&1
pgrep -af "kimun-agente-nuevo" >> $O/b2-stop.txt
echo FIN >> $O/b2-stop.txt
