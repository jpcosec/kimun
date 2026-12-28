#!/usr/bin/env bash
# Qué contesta kimun hoy sobre el proyecto de ejemplo, en la revisión en que esté DIR.
#   hoy.sh DIR   (DIR armado con docs/v2/tests/agente-nuevo/armar.sh; usa DIR/kimun)
# Imprime cada comando, su salida y su código de salida.
set -uo pipefail
dir="$1"
k="$dir/kimun"
echo "# revisión: $(git -C "$dir/proyecto" describe --tags) $(git -C "$dir/proyecto" log -1 --format=%s)"
correr() { echo; echo "\$ kimun $*"; "$k" "$@" 2>&1; echo "[código $?]"; }
# los hechos, con el contexto y el id de cada uno
correr eval '(mapv (juxt :context (comp :term :b) (fn [p] (subs (:id p) 0 8)) (fn [p] (mapv :path (or (:sources p) [(:source p)])))) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
# los cuatro comandos que juzgan
correr eval '(validate-shapes)' --format text
correr check api-de-pagos --context qa --format text
correr check api-de-pagos --context produccion --format text
correr eval '(mapv (fn [p] [(:context p) (get-in p [:b :term]) (select-keys (operational-value (:id p) {:context "qa"}) [:value :shapes :context])]) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
correr doctor --format text
# el contexto: un nombre por el que se filtra, y nada que se diga de él
correr eval '{:dichas-en-qa (count (q {:context "qa"})) :sobre-qa-como-a (count (q {:a "qa"})) :sobre-qa-como-b (count (q {:b "qa"}))}' --format text
correr declare about qa --format text
# lo que queda guardado de un veredicto
correr publications --format text
correr history list --format text
