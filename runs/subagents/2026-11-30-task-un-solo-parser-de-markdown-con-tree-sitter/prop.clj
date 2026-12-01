(require '[clojure.test.check :as tc] '[clojure.test.check.properties :as prop]
         '[kimun.legacy.kernel.generators :as g] '[kimun.lib.markdown.ast :as ast]
         '[kimun.lib.markdown.render :as r] '[kimun.kernel.ports.default :as d])
(def n (parse-long (first *command-line-args*)))
(defn parse [s] (ast/parse d/host s)) (defn render [a] (r/render d/host a))
(let [res (tc/quick-check n (prop/for-all [a g/gen-ast] (= a (parse (render a)))))]
  (println "identity" (:pass? res) (:num-tests res)) (when-not (:pass? res) (spit "/tmp/kimun-md-probe/fail-id.edn" (pr-str (first (get-in res [:shrunk :smallest]))))))
(let [res (tc/quick-check (quot n 2) (prop/for-all [a g/gen-ast] (let [s (render a)] (= s (render (parse s))))))]
  (println "idempotent" (:pass? res) (:num-tests res)) (when-not (:pass? res) (spit "/tmp/kimun-md-probe/fail-idem.edn" (pr-str (first (get-in res [:shrunk :smallest]))))))
