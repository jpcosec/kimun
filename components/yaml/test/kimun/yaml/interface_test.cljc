(ns kimun.yaml.interface-test
  "Direct tests of the `yaml` component interface: language registration and YAML
   locator validation re-exported from `kimun.yaml.anchors`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.yaml.interface :as yaml]
            [kimun.yaml.anchors :as anchors]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest language-identifies-yaml-files
  (is (= :yaml (:id yaml/language)))
  (is (true? ((:accepts? yaml/language) "docs/nota.yaml")))
  (is (true? ((:accepts? yaml/language) "docs/nota.YML")))
  (is (false? ((:accepts? yaml/language) "docs/nota.md"))))

(deftest read-locator-accepts-key-paths-and-rejects-bad-locators
  (is (= {:kind :key :locator {:key ["status"]}}
         (anchors/read-locator "at" "docs/x.yaml" [{:key ["status"]}])))
  (is (= {:kind :key :locator {:key ["items" 0 "name"]}}
         (anchors/read-locator "at" "docs/x.yaml" [{:key ["items" 0 "name"]}])))
  (is (nil? (anchors/read-locator "at" "docs/x.yaml" [["status"]]))
      "a vector first element is not a YAML locator")
  (is (= :declare/bad-locator
         (err-type #(anchors/read-locator "at" "docs/x.yaml" [{:nope 1}])))))
