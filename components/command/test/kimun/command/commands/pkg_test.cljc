(ns kimun.command.commands.pkg-test
  "Direct tests of the `kimun pkg` command namespace (`kimun.face.cli.commands.pkg`): the
   envelopes of `check`, `list`, `new` and `init`, the usage errors they raise, and the dispatch
   of subcommands, without going through `main/run`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.pkg :as cmd]
            [kimun.test-util.interface :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- ctx [dir] {:cwd dir :env {}})
(defn- err-of [f] (try (f) nil (catch Exception e (:type (ex-data e)))))

(deftest dispatch-routes-and-refuses-unknown-subcommands
  (let [c (ctx repo)]
    (testing "an unknown subcommand names the known ones and exits 6"
      (let [e (cmd/dispatch "nope" [] {} c)]
        (is (false? (:ok e)))
        (is (= 6 (:exit e)))
        (is (= ["check" "init" "list" "new"] (get-in e [:error :data :known])))
        (is (str/includes? (get-in e [:error :message]) "unknown subcommand `pkg nope`"))))
    (testing "no subcommand says one is missing"
      (let [e (cmd/dispatch nil [] {} c)]
        (is (= 6 (:exit e)))
        (is (str/includes? (get-in e [:error :message]) "missing subcommand"))))))

(deftest check-and-list-answer-the-packages-of-the-project
  (let [c (ctx repo)]
    (testing "check: ok envelope over the repo's packages, no findings"
      (let [e (cmd/dispatch "check" [] {} c)]
        (is (true? (:ok e)))
        (is (= "pkg check" (:command e)))
        (is (pos? (get-in e [:data :checked])))
        (is (= [] (get-in e [:data :findings])))))
    (testing "list: ok envelope with the ring filter and the order"
      (let [e (cmd/dispatch "list" [] {:ring "1"} c)]
        (is (true? (:ok e)))
        (is (= "pkg list" (:command e)))
        (is (= 1 (get-in e [:data :ring-filter])))
        (is (pos? (get-in e [:data :count])))
        (is (vector? (get-in e [:data :order])))))
    (testing "an invalid --ring is a usage error (raised, not answered)"
      (is (= :cli/usage (err-of #(cmd/dispatch "check" [] {:ring "0"} c)))))
    (testing "`list` takes no positional arguments"
      (is (= :cli/usage (err-of #(cmd/dispatch "list" ["extra"] {} c)))))))

(deftest check-fails-with-pkg-check-failed-on-a-ring-violation
  (let [dir (ktu/temp-dir "kimun-pkg-cmd-fail-")]
    (fs/create-dirs (fs/path dir "kimun" "packages" "bad-r1"))
    (fs/create-dirs (fs/path dir "kimun" "packages" "ok-r3"))
    (spit (str (fs/path dir "kimun" "packages" "ok-r3" "pkg.edn"))
          (pr-str {:id 'demo/proj :ring 3 :version "0.1.0"}))
    (spit (str (fs/path dir "kimun" "packages" "bad-r1" "pkg.edn"))
          (pr-str {:id 'demo/onto :ring 1 :version "0.1.0"
                   :default-prefix "demo" :iri "https://example.org/demo#"
                   :requires {'demo/proj "0.1.0"}}))
    (let [e (cmd/dispatch "check" [] {} (ctx dir))]
      (is (false? (:ok e)))
      (is (= "pkg/check-failed" (get-in e [:error :type])))
      (is (= 1 (:exit e)))
      (is (some #(= :pkg/ring-violation (:code %)) (get-in e [:error :data :findings]))))))

(deftest new-and-init-require-their-arguments-and-scaffold
  (let [dir (ktu/temp-dir "kimun-pkg-cmd-")]
    (testing "new: --ring and one id are required"
      (is (= :cli/usage (err-of #(cmd/dispatch "new" ["demo/onto"] {} (ctx dir)))))
      (is (= :cli/usage (err-of #(cmd/dispatch "new" [] {:ring "1"} (ctx dir)))))
      (is (= :cli/usage (err-of #(cmd/dispatch "new" ["a/b" "c/d"] {:ring "1"} (ctx dir))))))
    (testing "new: a ring 1 package is scaffolded under --dir"
      (let [e (cmd/dispatch "new" ["demo/onto"] {:ring "1" :dir "packages" :prefix "demo"
                                                :iri "https://example.org/demo#"} (ctx dir))]
        (is (true? (:ok e)) (pr-str e))
        (is (= "pkg new" (:command e)))
        (is (fs/exists? (fs/path dir "packages")) "the skeleton is on disk")))
    (testing "init: a name is required, one only"
      (is (= :cli/usage (err-of #(cmd/dispatch "init" [] {} (ctx dir)))))
      (is (= :cli/usage (err-of #(cmd/dispatch "init" ["a" "b"] {} (ctx dir))))))
    (testing "init: a plugin repository is scaffolded without lean"
      (let [e (cmd/dispatch "init" ["my-plugin"] {:dir "plug" :no-lean true} (ctx dir))]
        (is (true? (:ok e)) (pr-str e))
        (is (= "pkg init" (:command e)))
        (is (fs/exists? (fs/path dir "plug")) "the plugin repository is on disk")))))
