(ns sldb.migrate-test
  "Ring 4 contract verification test for quarantined `sldb/migrate`."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [kimun.lib.pkg.contracts :as contracts]
            [sldb.migrate :as migrate]))

(deftest ring-4-contract-test
  (let [manifest (edn/read-string (slurp "kimun/packages/sldb/migrate/pkg.edn"))
        sample {"contract" {"name" "sldb_kgdb_semantic_export" "version" 2}
                "models" [{"name" "WorkItemDoc" "path" "models.py"}]
                "documents" []
                "sections" []
                "semantic_dag" {"nodes" []}}
        ok-res (migrate/migrate-semantic-export sample)
        err-res (migrate/migrate-semantic-export {"contract" {"name" "other" "version" 9}})
        res (contracts/verify-ring4-face
             {:manifest manifest
              :ok-response ok-res
              :error-response err-res})]
    (is (true? (:ok res)) (pr-str (:findings res)))))
