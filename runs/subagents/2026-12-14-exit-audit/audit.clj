;; Audits every error type `src/` raises/gives out against `kimun.face.errors/exit-for`.
;; Run: bb runs/subagents/2026-12-14-exit-audit/audit.clj
(require '[clojure.string :as str]
         '[kimun.face.errors :as e])

(def files (->> (file-seq (java.io.File. "src"))
                (filter #(and (.isFile %) (re-find #"\.clj[cs]?$" (.getName %))))
                (map #(str %))))

(def pattern #"(?:fail|raise|failure|err/raise|err/fail|out/failure)\s+(:[a-z-]+/[a-z-]+)")

(def types
  (->> files
       (mapcat (fn [f]
                 (let [s (slurp f)]
                   (map second (re-seq pattern s)))))
       (map #(keyword (subs % 1)))
       (remove #(= 'kimun.face.errors (symbol (str (namespace %)))))
       sort
       distinct))

(let [by (group-by #(e/exit-for %) types)]
  (println "types:" (count types))
  (doseq [k (sort (keys by))]
    (println (format "  exit %-3s %3d" k (count (get by k))))))
(println)
(println "== exit 70 (unexpected) by namespace ==")
(let [m (group-by (comp namespace) (filter #(= 70 (e/exit-for %)) types))]
  (doseq [[ns v] (sort-by (comp count val) > m)]
    (println (format "  %-14s %2d  %s" ns (count v) (str/join " " (map name v))))))

(def dead-namespaces #{"edges" "find" "index" "links" "query" "route" "sections" "store"})
(let [hits (filter (comp dead-namespaces namespace) types)]
  (println)
  (println "== raised types in the retired namespaces ==" (if (seq hits) (pr-str hits) "none")))
