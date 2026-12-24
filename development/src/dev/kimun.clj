(ns dev.kimun
  "A REPL over the whole codebase: `clojure -M:dev:test`, then
   `(require 'dev.kimun) (in-ns 'dev.kimun)`. Nothing here is shipped."
  (:require [clojure.test :as t]
            [kimun.cli.main :as cli]))

(defn kimun
  "Runs a CLI command in this process and returns its envelope:
   `(kimun \"declare\" \"read\")`."
  [& argv]
  (:envelope (cli/run (vec argv) (into {} (System/getenv)) (System/getProperty "user.dir"))))

(defn retest
  "Reloads the test namespace `ns-sym` and runs it: `(retest 'kimun.yaml.anchors-test)`."
  [ns-sym]
  (require ns-sym :reload)
  (t/run-tests ns-sym))
