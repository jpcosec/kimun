(ns kimun.lint-test
  "scripts/check_code.clj as a process: what it rejects and that the real tree is clean."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.test-util.interface :as ktu]))

(def repo (System/getProperty "user.dir"))
(def script (str (fs/path repo "scripts" "check_code.clj")))

(defn- lint-of
  "Result of the lint over a temporary root holding `files` (`{relative-path source}`)."
  [files]
  (let [root (ktu/temp-dir "kimun-lint-")]
    (doseq [[rel source] files
            :let [file (fs/path root rel)]]
      (fs/create-dirs (fs/parent file))
      (spit (str file) source))
    (p/shell {:out :string :err :string :continue true :dir repo} "bb" script root)))

(defn- brick-file [brick source]
  {(str "components/" brick "/src/kimun/" brick "/x.cljc")
   (str "(ns kimun." brick ".x\n  \"A documented namespace.\"" source)})

(defn- rejected? [files text]
  (let [{:keys [exit out]} (lint-of files)]
    (is (= 1 exit) out)
    (is (str/includes? out text) out)))

(defn- accepted? [files]
  (let [{:keys [exit out]} (lint-of files)]
    (is (= 0 exit) out)))

(deftest docstrings-are-required
  (rejected? {"kimun/yaml/x.cljc" "(ns kimun.yaml.x)\n"} "kimun.yaml.x: ns without docstring")
  (rejected? (brick-file "yaml" ")\n(defn f [x] x)\n") "missing docstring on defn f")
  (rejected? (brick-file "yaml" ")\n(defprotocol P \"Doc.\" (m [this]))\n") "missing docstring on defprotocol P / m")
  (accepted? (brick-file "yaml" ")\n(defn f \"Doc.\" [x] x)\n")))

(deftest pure-bricks-keep-no-state-and-no-host-branches
  (let [state ")\n(def cache \"Memo.\" (atom {}))\n"
        branch ")\n(def x \"Doc.\" #?(:clj 1 :cljs 2))\n"]
    (rejected? (brick-file "graph" state) "global mutable def")
    (rejected? (brick-file "trees" branch) "reader conditional")
    (accepted? (brick-file "ports" state))
    (accepted? (brick-file "ports" branch))))

(deftest a-brick-declares-the-libraries-it-uses
  (let [files (brick-file "yaml" "\n  (:require [babashka.fs :as fs]))\n")
        deps (fn [m] (assoc files "components/yaml/deps.edn" (pr-str {:paths ["src"] :deps m})))]
    (rejected? files "uses babashka/fs")
    (rejected? (deps {}) "uses babashka/fs")
    (accepted? (deps '{babashka/fs {:mvn/version "0"}}))))

(deftest dynamic-requires-and-the-incremental-sync-have-owners
  (rejected? (brick-file "yaml" ")\n(defn f \"Doc.\" [] (requiring-resolve 'kimun.cli.main/run))\n")
             "requiring-resolve outside the allowlist")
  (rejected? (brick-file "yaml" ")\n(defn f \"Doc.\" [d] (db/retract-source-files d []))\n")
             "incremental sync primitive db/retract-source-files"))

(deftest a-quoted-symbol-of-another-brick-names-its-interface
  (let [quoting (fn [sym] (brick-file "yaml" (str ")\n(def x \"Doc.\" '[" sym "])\n")))]
    (rejected? (quoting "kimun.cli.main/run") "quoted symbol kimun.cli.main/run of another brick")
    (rejected? (quoting "kimun.http.serve") "quoted symbol kimun.http.serve of another brick")
    (accepted? (quoting "kimun.git.interface/now-iso kimun.git.interface.sdk/group"))
    (accepted? (quoting "kimun.yaml.core/x kimun.declare.impl/emit kimun.session.impl/q kimun.code"))))

(deftest a-cited-name-exists
  (let [citing (fn [cited] (brick-file "yaml" (str ")\n;; see `" cited "`\n(defn f \"Doc.\" [x] x)\n")))]
    (rejected? (citing "kimun.yaml.gone") "cites `kimun.yaml.gone`, which does not exist")
    (rejected? (citing "kimun.yaml.x/gone") "cites `kimun.yaml.x/gone`, which does not exist")
    (accepted? (citing "kimun.yaml.x"))
    (accepted? (citing "kimun.yaml.x/f"))
    (accepted? (citing "kimun.<brick>.interface"))))

(deftest ontology-terms-come-from-a-required-package
  (load-file script)
  (let [check @(resolve 'check-code/check-ontology-terms)
        errs (check [{:id 'demo/base :provides {:ontologies [:demo/Foo]} :requires {}}
                     {:id 'demo/app :provides {} :requires {'demo/base "1"} :uses-terms [:demo/Foo :demo/Missing]}])]
    (is (= 1 (count errs)))
    (is (str/includes? (first errs) "Missing"))))

(deftest the-real-tree-is-clean
  (let [{:keys [exit out]} (p/shell {:out :string :err :string :continue true :dir repo} "bb" script)]
    (testing out
      (is (= 0 exit))
      (is (str/includes? out "code ok")))))
