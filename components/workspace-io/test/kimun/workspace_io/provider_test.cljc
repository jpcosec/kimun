(ns kimun.workspace-io.provider-test
  "Conformance and confinement tests for `kimun.workspace-io.provider` (`WorkspaceIO`)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.pkg.interface.contracts :as contracts]
            [kimun.ports.interface.contracts :as port-contracts]
            [kimun.workspace-io.interface.provider :as provider]))

(deftest workspace-io-conformance-test
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-wsio-"}))]
    (try
      (spit (str (fs/path dir "hello.txt")) "alpha\nbeta\ngamma\n")
      (let [ws (provider/make-workspace-io dir {:actor "test"})
            res (contracts/check-workspace-io-contract ws {:read-path "hello.txt"})]
        (is (true? (:ok res)) (pr-str res))
        (is (empty? (:failures res)))
        (testing "confinement rejects traversal outside project root"
          (is (nil? (port-contracts/io-read-file ws "../etc/passwd"))))
        (testing "grep finds matching line"
          (let [g (port-contracts/io-grep ws "beta" {})]
            (is (= 1 (count (:matches g)))))))
      (finally
        (fs/delete-tree dir)))))
