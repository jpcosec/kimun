(ns kimun.session.engine-multiprocess-test
  "Two processes on one durable Datalevin store, as the resident and a cold `kimun` on
   the same repo: A opens it, B rebuilds it, then A writes a delta on its open
   connection; a third process must see A's write. With the old rebuild (a sibling
   directory swapped by rename) A wrote into the moved environment and the write was
   lost (C saw 1 proposition), or the store was left unreadable (`MDB_PROBLEM`)."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(defn- role [r store sig]
  (p/process ["bb" "-cp" "resources:bases/cli/src:bases/http/src:bases/mcp/src:components/action/src:components/analysis/src:components/anchoring/src:components/base/src:components/clojure/src:components/code-mode/src:components/code/src:components/declare/src:components/errors/src:components/graph/src:components/languages/src:components/links/src:components/markdown/src:components/models/src:components/notation/src:components/ops/src:components/out/src:components/pdf/src:components/pkg/src:components/ports/src:components/projection/src:components/query/src:components/rdf/src:components/scxml/src:components/session/src:components/support/src:components/trees/src:components/typing/src:components/views/src:components/yaml/src" "-f" "test/fixtures/engine/two_processes.clj" r store sig]
             {:out :string :err :string}))

(deftest a-write-after-another-process-rebuilt-the-store-is-kept
  (let [tmp (str (fs/create-temp-dir {:prefix "kimun-two-proc-"}))
        store (str tmp "/store")]
    (try
      (let [a (role "a" store tmp)
            b (role "b" store tmp)
            out-b (:out @b)
            out-a (:out @a)
            out-c (:out @(role "c" store tmp))]
        (is (str/includes? out-b "B rebuilt") out-b)
        (is (not (str/includes? out-a "FAILED")) out-a)
        (is (str/includes? out-c "C sees 2 propositions") out-c)
        (is (= ["store"] (map fs/file-name (filter fs/directory? (fs/list-dir tmp "store*"))))
            "no sibling store directories are left behind"))
      (finally (fs/delete-tree tmp)))))

(deftest processes-creating-the-store-at-once-all-succeed
  ;; Three processes open a store that does not exist yet. Without the open lock one
  ;; created it and the others failed with "Database requires migration" (2026-12-10).
  (let [tmp (str (fs/create-temp-dir {:prefix "kimun-create-race-"}))
        store (str tmp "/store")]
    (try
      (let [outs (mapv deref (mapv (fn [_] (role "w" store tmp)) (range 3)))]
        (doseq [o outs]
          (is (str/includes? (:out o) "W ok") (str (:out o) (:err o)))))
      (finally (fs/delete-tree tmp)))))
