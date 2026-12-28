#!/usr/bin/env bash
# ¿Se puede escribir HOY la forma de datos propuesta (propiedades sobre un hecho, sobre un
# contexto, vigencia, precedencia) sin cambiar ningún identificador?
#   escribir.sh DIR
# DIR: un ejemplo armado hasta la segunda revisión (armar.sh --hasta 2 DIR). El script agrega
# DIR/proyecto/kimun/contextos.clj (sale de contextos.clj.plantilla, con los identificadores de
# DIR puestos) y compara antes y después. Imprime cada comando, su salida y su código.
set -uo pipefail
aqui="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
dir="$(cd "$1" && pwd)"; k="$dir/kimun"
correr() { echo; echo "\$ kimun $*"; "$k" "$@" 2>&1; echo "[código $?]"; }
valor() { "$k" eval "$1" --format edn 2>/dev/null | bb -e '(println (get-in (clojure.edn/read-string (slurp *in*)) [:data :value]))'; }
datos() { "$k" eval "$1" --format edn 2>/dev/null | bb -e '(prn (get-in (clojure.edn/read-string (slurp *in*)) [:data :value]))'; }
echo "# revisión: $(git -C "$dir/proyecto" describe --tags)"
[ -e "$dir/proyecto/kimun/contextos.clj" ] && { echo "ya está escrito; se parte de un DIR limpio" >&2; exit 6; }
oauth=$(valor '(:id (first (filter (fn [p] (= "OAuth" (get-in p [:b :term]))) (q {:r "despliegue/modo-de-autenticacion" :context "qa"}))))')
saml=$(valor '(:id (first (filter (fn [p] (= "SAML" (get-in p [:b :term]))) (q {:r "despliegue/modo-de-autenticacion" :context "qa"}))))')
servicio=$(valor '(:id (first (filter (fn [p] (= "api-de-pagos" (get-in p [:a :term]))) (q {:r "vocab.rdf/type" :context "despliegue"}))))')
regla=$(valor '(:id (first (filter (fn [p] (and (= "qa/ModoUnico" (get-in p [:a :term])) (= "vocab.sh/NodeShape" (get-in p [:b :term])))) (q {:r "vocab.rdf/type" :context "qa"}))))')
echo "la regla qa/ModoUnico (la proposición que la dice): $regla"
echo "OAuth en QA: $oauth"; echo "SAML en QA:  $saml"; echo "api-de-pagos es un Servicio (despliegue): $servicio"
datos '(vec (sort (map (juxt :id :context) (q {}))))' > "$dir/ids-antes.edn"
sed -e "s/@OAUTH_QA@/$oauth/g" -e "s/@SAML_QA@/$saml/g" -e "s/@SERVICIO@/$servicio/g" -e "s/@REGLA@/$regla/g" "$aqui/contextos.clj.plantilla" > "$dir/proyecto/kimun/contextos.clj"
correr eval '(summary)' --format text
datos '(vec (sort (map (juxt :id :context) (q {}))))' > "$dir/ids-despues.edn"
echo; echo "# identificadores antes y después"
bb -e '(let [leer (fn [f] (clojure.edn/read-string (slurp f)))
               antes (leer (first *command-line-args*)) despues (leer (second *command-line-args*))
               a (set (map first antes)) d (set (map first despues))
               nuevos (remove (comp a first) despues)]
           (println "antes:" (count a) "| después:" (count d)
                    "| de antes que ya no están (cambiaron o se fueron):" (count (clojure.set/difference a d))
                    "| nuevos:" (count nuevos))
           (println "nuevos por contexto:" (pr-str (into (sorted-map) (frequencies (map second nuevos))))))' "$dir/ids-antes.edn" "$dir/ids-despues.edn"
# lo escrito, tal como queda guardado
correr eval '(mapv (fn [p] (dissoc p :id)) (q {:context "contextos"}))' --format edn
# de un contexto ya se predica
correr declare about qa --format text
# lo que kimun contesta de un hecho con propiedades escritas
correr declare about --proposition "$oauth" --format text
correr eval "(mapv (juxt :r :b :by :how) (q {:a {:proposition \"$oauth\"}}))" --format text
# nada lo lee al juzgar: el veredicto es el mismo que sin el archivo
correr eval '(validate-shapes)' --format text
correr check api-de-pagos --context qa --format text
correr doctor --format text
# cuándo: lo que kimun sabe de la fecha es de la publicación, no del hecho
correr publications --format text
# los hechos del proyecto, para metodologia.clj
if [ -n "${HECHOS:-}" ]; then
  datos '(vec (filter (fn [p] (contains? #{"qa" "produccion" "despliegue" "contextos"} (:context p))) (q {})))' > "$HECHOS"
  echo; echo "hechos del proyecto guardados en $HECHOS: $(bb -e '(println (count (clojure.edn/read-string (slurp (first *command-line-args*)))))' "$HECHOS")"
fi
