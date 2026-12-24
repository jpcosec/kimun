(ns code.symbols-test
  "Ring 1 contract verification test for `code/symbols`."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [kimun.package-contract.interface :as contracts]))

(deftest ring-1-contract-test
  (let [pkg-root "kimun/packages/code/symbols"
        manifest (edn/read-string (slurp (str (fs/path pkg-root "pkg.edn"))))
        file (str (fs/path pkg-root "src/code/symbols.clj"))
        res (contracts/verify-ring1-package {:manifest manifest :sources [{:file file :text (slurp file)}]})]
    (is (true? (:ok res)) (pr-str (:findings res)))))
