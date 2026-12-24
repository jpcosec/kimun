(ns sldb.cli-test
  "Ring 4 contract verification test for `sldb/cli`."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [kimun.graph.interface.db :as db]
            [kimun.package-contract.interface :as contracts]
            [sldb.cli :as sldb-cli]))

(deftest ring-4-contract-test
  (let [manifest (edn/read-string (slurp "kimun/packages/sldb/cli/pkg.edn"))
        ok-res (sldb-cli/export-cmd {:db (db/empty-db)})
        err-res (sldb-cli/export-cmd {:db nil})
        res (contracts/verify-ring4-face
             {:manifest manifest
              :ok-response ok-res
              :error-response err-res})]
    (is (true? (:ok res)) (pr-str (:findings res)))))
