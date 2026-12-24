(ns kimun.surface.core-test
  "The command line as data: the version comes from the resources and every option of a
   group is in the usage text."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.surface.interface :as surface]))

(deftest the-version-is-the-one-of-the-resources
  (is (= (str/trim (slurp (io/resource "VERSION"))) (:version (surface/version-data))))
  (is (= "sldb-v2" (:kernel (surface/version-data)))))

(deftest every-option-is-in-the-usage
  (doseq [k (keys (merge surface/group-specs surface/global-specs))]
    (is (str/includes? surface/usage (str "--" (name k))) (str "--" (name k)))))
