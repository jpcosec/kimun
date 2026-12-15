;; Driver of kimun.lib.session.engine-multiprocess-test: roles a, b and c on one store.
(require '[kimun.session.interface.engine :as engine] '[kimun.pkg.interface.contracts :as contracts] '[kimun.graph.interface.db :as db] '[kimun.ports.interface.default :as host] '[babashka.fs :as fs])
(let [[role sdir sig] *command-line-args*
      d (db/transact (db/empty-db) host/host [{:op :assert :r "isa" :a "x" :b "y" :how :declared :by "t"}])
      e (engine/make-datalevin-engine {:dir sdir})
      wait (fn [f] (loop [n 0] (when (and (< n 600) (not (fs/exists? f))) (Thread/sleep 100) (recur (inc n)))))]
  (case role
    "a" (do (contracts/sync! e d) (spit (str sig "/a-ready") "")
            (wait (str sig "/b-done"))
            (try (let [d2 (db/transact d host/host [{:op :assert :r "isa" :a "z" :b "y" :how :observed :by "t" :at {:file "f.md" :line 1}}])]
                   (engine/apply-delta! e {:retract-sources #{"f.md"} :db-after d2}))
                 (println "A second write:" (:ok (contracts/verify e d)))
                 (catch Throwable t (println "A second write FAILED:" (subs (str (ex-message t)) 0 (min 120 (count (str (ex-message t)))))))))
    "w" (try (contracts/sync! e d) (println "W ok")
             (catch Throwable t (println "W FAILED:" (ex-message t))))
    "c" (println "C sees" (count (engine/query-engine e '[:find ?p :where [?p :prop/r _]] [])) "propositions")
    "b" (do (wait (str sig "/a-ready")) (contracts/sync! e d) (spit (str sig "/b-done") "") (println "B rebuilt"))))
