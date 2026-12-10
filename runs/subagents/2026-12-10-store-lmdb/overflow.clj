(require '[kimun.kernel.ports.datalevin :as d])
(def c (d/open-conn (first *command-line-args*) {}))
(def kv (d/datalog-kv c))
(d/open-dbi! kv "t")
(def ks (vec (for [a ["src/kimun/ops/" "src/kimun/lib/" "desk/tasks/task-"] i (range 120)] (str a "file-" i ".cljc"))))
(defn val-of [i] {:direct-datoms (vec (repeat (+ 5 (mod (* i 37) 90)) ["entity-id-long-string" :prop/r "some value text"]))})
(def fails (atom 0))
(dotimes [round 30]
  (d/transact-kv! kv (mapv (fn [k] [:put "t" k (val-of (+ round (hash k)))]) ks))
  (doseq [k (take 12 (shuffle ks))]
    (try (d/transact-kv! kv [[:del "t" k] [:put "t" k (val-of round)]])
         (catch Throwable _ (swap! fails inc)))))
(println "failures" @fails)
