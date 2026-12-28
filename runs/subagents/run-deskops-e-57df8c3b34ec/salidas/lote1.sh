#!/usr/bin/env bash
# lote de exploración Z0 (corre entero bajo el candado)
A=/home/jp/proyectos/kimun/.worktrees/deskops-e-57df8c3b34ec/docs/v2/tests/agente-nuevo
export KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter
export KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python
export KIMUN_PREFIJO="timeout 200 /home/jp/bin/memcap 3"
export KIMUN_RESIDENT_IDLE_MS=120000
D=$(mktemp -d /tmp/kimun-agente-nuevo-XXXXXX); echo "$D" > /tmp/kz0-out/dir
K="$D/kimun"
run() { echo; echo "\$ kimun $*"; "$K" "$@" 2>&1; echo "[rc=$?]"; }
consultas() {
  run declare about --path README.md --format text
  run declare about --path config/qa.yaml --format text
  run declare about api-de-pagos --format text
  run eval '(q {:r "despliegue/modo-de-autenticacion"})' --format text
  run eval '(validate-shapes)' --format text
  run check api-de-pagos --context qa --format text
  run check api-de-pagos --context produccion --format text
  run declare anchors --format text
  run eval '(certainty)' --format text
  run history list --format text
  run stores health --format text
  run doctor --format text
}
{
"$A/armar.sh" --hasta 1 "$D/x" 2>&1; rmdir "$D" 2>/dev/null
} > /tmp/kz0-out/00-armar.txt 2>&1
D="$D/x"; K="$D/kimun"; echo "$D" > /tmp/kz0-out/dir
cat "$K" >> /tmp/kz0-out/00-armar.txt
( cd / && run eval '(map (juxt :name :signature :category) (sdk-catalog))' --format edn ) > /tmp/kz0-out/01-catalogo.txt 2>&1
consultas > /tmp/kz0-out/r1.txt 2>&1
"$A/armar.sh" --avanzar "$D" >> /tmp/kz0-out/00-armar.txt 2>&1
{ consultas
  run stores changed --since r1 --format text
  run declare anchors --since r1 --format text
  run eval '(consequences)' --format text
} > /tmp/kz0-out/r2.txt 2>&1
"$A/armar.sh" --avanzar "$D" >> /tmp/kz0-out/00-armar.txt 2>&1
{ consultas
  run stores changed --since r2 --format text
  run stores changed --since r1 --format text
  run sparql 'SELECT ?a ?r ?b WHERE { ?a ?r ?b } LIMIT 40' --format text
  run sparql 'SELECT ?a ?r ?b WHERE { ?a ?r ?b } LIMIT 40' --context qa --format text
  run eval '(export-rdf {:format :trig})' --format text
  run eval '(export-rdf-check {:format :trig})' --format text
  run eval '(d-q (quote [:find ?id ?t :where [?p :prop/id ?id ?t]]))' --format text
  run eval '(d-schema)' --format text
  run eval '(activities)' --format text
  run vocab check --format text
  run eval '(reason)' --format text
} > /tmp/kz0-out/r3.txt 2>&1
"$K" resident stop > /tmp/kz0-out/99-stop.txt 2>&1
find "$D/cache" -maxdepth 4 >> /tmp/kz0-out/99-stop.txt
