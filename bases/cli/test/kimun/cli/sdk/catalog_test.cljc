;; sdk_catalog_baseline.edn is `(sdk-catalog)` as it was when `sdk` held every function.
(ns kimun.cli.sdk.catalog-test
  "The catalog the CLI offers, composed from the group of each component."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [kimun.capabilities.interface :as capabilities]
            [kimun.cli.sdk :as cli-sdk]
            [kimun.contract.interface :as port-contracts]
            [kimun.package-contract.interface :as pkg-contracts]
            [kimun.sdk.interface :as sdk]))

(def ^:private baseline
  (edn/read-string (slurp (io/resource "kimun/cli/sdk_catalog_baseline.edn"))))

(deftest the-cli-catalog-keeps-every-name-signature-and-help
  (let [answer ((get (cli-sdk/fns {:root "." :session-box (atom nil)}) 'sdk-catalog))]
    (is (= (:repl baseline) (:repl answer)))
    (is (= (sort-by :name (:sdk baseline)) (sort-by :name (:sdk answer))))))

(deftest default-catalog-conforms-to-capability-provider-test
  (let [prov (capabilities/make-catalog-provider (sdk/catalog cli-sdk/groups) {})
        res (pkg-contracts/check-capability-provider-contract prov)]
    (is (true? (:ok res)) (pr-str res))
    (is (empty? (:failures res)))
    (is (>= (count (port-contracts/provider-capabilities prov)) 30))))
