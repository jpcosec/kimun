(ns kimun.degraded-mode-test
  "kimun starts without its optional backends (tree-sitter pod, embeddings)."
  (:require [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(deftest degraded-mode-without-optional-backends-test
  (let [res @(process/process
              {:out :string :err :string :continue true
               :extra-env {"KIMUN_POD" "/nonexistent/pod-kimun-treesitter"
                           "KIMUN_EMBEDDINGS" "0"}}
              "bb" "-e"
              (str "(require '[kimun.ports.interface.treesitter :as ts] "
                   "'[kimun.ports.interface.default :as host] "
                   "'[kimun.specir-core.interface :as specir]) "
                   "(let [d (specir/compile-spec host/host [{:op :brick :name 'x :doc \"ok\"}])] "
                   "(println :avail (ts/available?) :ok (:ok? (specir/check-spec d))))"))]
    (is (= 0 (:exit res)) (:err res))
    (is (str/includes? (:out res) ":ok true"))))
