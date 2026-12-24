;; sdk_catalog_baseline.edn is `(sdk-catalog)` as it was when `sdk` held every function.
(ns kimun.service.sdk.catalog-test
  "The catalog the CLI offers, composed from the group of each component."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [kimun.service.sdk :as service-sdk]))

(def ^:private baseline
  (edn/read-string (slurp (io/resource "kimun/service/sdk_catalog_baseline.edn"))))

(deftest the-cli-catalog-keeps-every-name-signature-and-help
  (let [answer ((get (service-sdk/fns {:root "." :session-box (atom nil)}) 'sdk-catalog))]
    (is (= (:repl baseline) (:repl answer)))
    (is (= (sort-by :name (:sdk baseline)) (sort-by :name (:sdk answer))))))
