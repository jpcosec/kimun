(ns sldb.onto-test
  "Ring 1 contract verification test for `sldb/onto`."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [kimun.package-contract.interface :as contracts]))

(deftest ring-1-contract-test
  (let [pkg-root "kimun/packages/sldb/onto"
        manifest (edn/read-string (slurp (str (fs/path pkg-root "pkg.edn"))))
        src (slurp (str (fs/path pkg-root "src/sldb/onto.clj")))
        res (contracts/verify-ring1-package
             {:manifest manifest
              :sources [{:file (str (fs/path pkg-root "src/sldb/onto.clj"))
                         :text src}]})]
    (is (true? (:ok res)) (pr-str (:findings res)))))
