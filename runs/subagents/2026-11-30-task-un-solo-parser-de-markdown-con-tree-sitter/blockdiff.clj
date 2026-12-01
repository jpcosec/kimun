(require '[clojure.edn :as edn] '[clojure.string :as str])
(def bf (first *command-line-args*)) (def af (second *command-line-args*))
(defn load-sel [f files] (with-open [r (clojure.java.io/reader f)]
  (into {} (for [l (line-seq r) :let [[p _ a] (edn/read-string l)] :when (files p)] [p (edn/read-string a)]))))
(def files #{"runs/research/2026-11-16/sldb-features/01-capa-de-texto.md" "test/fixtures/markdown/freeform_divergences.md"})
(def b (load-sel bf files)) (def a (load-sel af files))
(defn short [n] (let [s (pr-str (case (:type n) (:paragraph :heading :code) [(:type n) (:attrs n) (:text n)] :opaque [(:type n) (:format n) (:blob n)] [(:type n) (:attrs n) (count (:children n)) 'children])) ]
  (if (> (count s) 160) (str (subs s 0 160) "…") s)))
(doseq [f (sort files)]
  (let [bc (:children (b f)) ac (:children (a f))
        pre (count (take-while true? (map = bc ac)))
        suf (count (take-while true? (map = (reverse (drop pre bc)) (reverse (drop pre ac)))))]
    (println "FILE" f "| top-level blocks before" (count bc) "after" (count ac) "| equal prefix" pre "equal suffix" suf)
    (println "  BEFORE (blocks" (inc pre) "to" (- (count bc) suf) ")")
    (doseq [[k n] (map vector (range) (subvec (vec bc) pre (- (count bc) suf)))] (println "   " (+ pre k 1) (short n)))
    (println "  AFTER (blocks" (inc pre) "to" (- (count ac) suf) ")")
    (doseq [[k n] (map vector (range) (subvec (vec ac) pre (- (count ac) suf)))] (println "   " (+ pre k 1) (short n)))))
