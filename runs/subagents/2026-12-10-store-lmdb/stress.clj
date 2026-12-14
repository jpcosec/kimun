(require '[kimun.lib.session.engine :as engine] '[kimun.kernel.graph.db :as db] '[kimun.kernel.ports.default :as host] '[kimun.lib.pkg.contracts :as contracts])
(let [[who sdir n] *command-line-args*
      e (engine/make-datalevin-engine {:dir sdir})
      files (mapv #(str "f" % ".md") (range 40))
      base (reduce (fn [d f] (db/transact d host/host [{:op :assert :r "isa" :a (str f "-a") :b "y" :how :observed :by "t" :at {:file f :line 1}}])) (db/empty-db) files)]
  (when (= who "init") (contracts/sync! e base))
  (try
    (dotimes [i (parse-long n)]
      (let [fs (set (take 3 (shuffle files)))
            d2 (reduce (fn [d f] (db/transact d host/host [{:op :assert :r "isa" :a (str f "-" who i) :b "y" :how :observed :by "t" :at {:file f :line 2}}])) base fs)]
        (engine/apply-delta! e {:retract-sources fs :db-after d2})))
    (println who "ok")
    (catch Throwable t (println who "FAILED" (subs (str (ex-message t)) 0 (min 90 (count (str (ex-message t)))))))))
