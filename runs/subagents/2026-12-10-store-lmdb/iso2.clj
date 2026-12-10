(require '[kimun.kernel.ports.datalevin :as d])
(def sdir (first *command-line-args*)) (def variant (second *command-line-args*))
(def c (d/open-conn sdir {}))
(def kv (d/datalog-kv c))
(doseq [dbi ["kimun-meta" "kimun-files" "kimun-acts"]] (d/open-dbi! kv dbi))
(def ks ["src/kimun/kernel/ports/git.cljc" "src/kimun/ops/workspace.cljc" "scripts/bench/desk_budget.py"])
(def vs (mapv #(d/get-kv kv "kimun-files" %) ks))
(def meta (d/get-kv kv "kimun-meta" "meta")) (def wm (d/get-kv kv "kimun-meta" "watermark")) (def acts (d/get-kv kv "kimun-acts" "list"))
(def small {:a 1})
(println "sizes" (mapv #(count (pr-str %)) vs))
(def ops
  (case variant
    "full" (concat [[:put "kimun-meta" "meta" meta] [:put "kimun-meta" "watermark" wm] [:put "kimun-acts" "list" acts]] (map (fn [k] [:del "kimun-files" k]) ks) (map (fn [k v] [:put "kimun-files" k v]) ks vs))
    "no-wm" (concat [[:put "kimun-meta" "meta" meta] [:put "kimun-acts" "list" acts]] (map (fn [k] [:del "kimun-files" k]) ks) (map (fn [k v] [:put "kimun-files" k v]) ks vs))
    "small-wm" (concat [[:put "kimun-meta" "meta" meta] [:put "kimun-meta" "watermark" small] [:put "kimun-acts" "list" acts]] (map (fn [k] [:del "kimun-files" k]) ks) (map (fn [k v] [:put "kimun-files" k v]) ks vs))
    "wm-dels" (concat [[:put "kimun-meta" "watermark" wm]] (map (fn [k] [:del "kimun-files" k]) ks))
    "wm-puts" (concat [[:put "kimun-meta" "watermark" wm]] (map (fn [k v] [:put "kimun-files" k v]) ks vs))
    "wm-del-put" (concat [[:put "kimun-meta" "watermark" wm]] [[:del "kimun-files" (first ks)] [:put "kimun-files" (first ks) (first vs)]])
    "dels" (map (fn [k] [:del "kimun-files" k]) ks)
    "del0" [[:del "kimun-files" (ks 0)]]
    "del1" [[:del "kimun-files" (ks 1)]]
    "del2" [[:del "kimun-files" (ks 2)]]
    "del01" [[:del "kimun-files" (ks 0)] [:del "kimun-files" (ks 1)]]
    "del12" [[:del "kimun-files" (ks 1)] [:del "kimun-files" (ks 2)]]
    "put2" [[:put "kimun-files" (ks 2) (vs 2)]]
    "dels-puts" (concat (map (fn [k] [:del "kimun-files" k]) ks) (map (fn [k v] [:put "kimun-files" k v]) ks vs))))
(try (d/transact-kv! kv ops) (println variant "ok")
     (catch Throwable t (println variant "FAILED")))
(d/close-conn c)
