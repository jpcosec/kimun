(ns kimun.session-command.repl-test
  "Direct tests of `kimun.session-command.repl/dispatch`: unknown subcommands fail with cli/usage."
  (:require [clojure.test :refer [deftest is]]
            [kimun.session-command.repl :as repl]))

(deftest dispatch-rejects-unknown-subcommands
  (let [e (repl/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type])))
    (is (= ["start"] (get-in e [:error :data :known])))))
