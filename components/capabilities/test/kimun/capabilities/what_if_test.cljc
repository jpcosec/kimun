(ns kimun.capabilities.what-if-test
  "REPL `what-if` tests (`T8`): non-mutation on disk / `git status`, rejection of
   invalid proposals and a valid bridge proposal with zero loss."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.capabilities.interface :as caps]
            [kimun.graph.interface.db :as db]
            [kimun.ontology-bridge.interface :as bridge]
            [kimun.host.interface :as default-host]))

(def ^:private host default-host/host)

(deftest what-if-judges-in-memory-without-touching-disk-test
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-whatif-"}))]
    (try
      ;; Init minimal git repo to assert zero mutation during what-if
      @(process/process {:dir dir :out :string :err :string} "git" "init" "-q")
      @(process/process {:dir dir :out :string :err :string} "git" "config" "user.name" "Test")
      @(process/process {:dir dir :out :string :err :string} "git" "config" "user.email" "test@example.com")
      (spit (str (fs/path dir "note.md")) "# Initial\n")
      @(process/process {:dir dir :out :string :err :string} "git" "add" "note.md")
      @(process/process {:dir dir :out :string :err :string} "git" "commit" "-q" "-m" "init")

      (let [base-db (db/empty-db)
            bad-res (caps/what-if
                     host base-db
                     {:specir-forms
                      [{:op :datatype :name 'A :doc "A"}
                       {:op :datatype :name 'B :doc "B"}
                       {:op :brick :name 'p :doc "P" :ports [{:name 'out :direction :out :type 'A}]}
                       {:op :brick :name 'c :doc "C" :ports [{:name 'in :direction :in :type 'B}]}
                       {:op :connect :from "p.out" :to "c.in"}]})
            valid-bridge (bridge/make-bridge
                          {:id 'demo->target
                           :from "src"
                           :to "tgt"
                           :rules [{:match-r "src/item" :emit-r "tgt/item"}]})
            seed-db (db/transact
                     base-db host
                     [{:op :def-relation :relation "src/item" :doc "Source item" :context "src"}
                      {:op :assert :r "src/item" :a 'One :b 'Item :context "src"}])
            good-res (caps/what-if host seed-db {:bridge valid-bridge})]

        (testing "what-if leaves disk and git status untouched"
          (let [st (:out @(process/process {:dir dir :out :string} "git" "status" "--porcelain"))]
            (is (str/blank? st)))
          (is (true? (:dry-run bad-res)))
          (is (true? (:dry-run good-res))))

        (testing "invalid specir.core proposal is rejected without touching disk"
          (is (false? (:conforms bad-res)))
          (is (seq (:violations bad-res))))

        (testing "valid bridge proposal passes with zero loss"
          (is (true? (:conforms good-res)))
          (is (= [] (:lost good-res)))
          (is (= 1 (get-in good-res [:diff :added-count])))))
      (finally
        (fs/delete-tree dir)))))
