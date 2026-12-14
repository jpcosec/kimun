(ns kimun.face.cli.repl-test
  "Direct tests of `kimun.face.cli.repl/dispatch`: unknown subcommands fail with cli/usage."
  (:require [clojure.test :refer [deftest is]]
            [kimun.face.cli.repl :as repl]))

(deftest dispatch-rejects-unknown-subcommands
  (let [e (repl/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type])))
    (is (= ["start"] (get-in e [:error :data :known])))))
