(ns kimun.face.cli.pkg-test
  "CLI and SDK tests for `kimun pkg check`, `kimun pkg list`, and `(pkg-check)`."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.pkg.interface.manifest :as manifest]
            [kimun.test-util :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(deftest cli-pkg-check-and-list-on-repo
  (let [chk (run-cli repo "pkg" "check")]
    (is (true? (:ok chk)) (pr-str chk))
    (is (= 27 (get-in chk [:data :checked])))
    (is (= [] (get-in chk [:data :findings]))))

  (let [lst (run-cli repo "pkg" "list" "--ring" "1")]
    (is (true? (:ok lst)) (pr-str lst))
    (is (= 24 (get-in lst [:data :count])))
    (is (= 1 (get-in lst [:data :ring-filter]))))

  (let [one-r3 (run-cli repo "pkg" "list" "--ring" "3")]
    (is (true? (:ok one-r3)) (pr-str one-r3))
    (is (= 1 (get-in one-r3 [:data :count]))))

  (let [bad-flag (run-cli repo "pkg" "check" "--ring" "0")]
    (is (false? (:ok bad-flag)))
    (is (= "cli/usage" (get-in bad-flag [:error :type])))))

(deftest cli-pkg-check-fails-on-ring-violation
  (let [dir (ktu/temp-dir "kimun-pkg-cli-fail-")
        r1-dir (fs/path dir "kimun" "packages" "bad-r1")
        r3-dir (fs/path dir "kimun" "packages" "ok-r3")]
    (fs/create-dirs r1-dir)
    (fs/create-dirs r3-dir)
    (spit (str (fs/path r3-dir "pkg.edn"))
          (pr-str {:id 'demo/proj :ring 3 :version "0.1.0"}))
    (spit (str (fs/path r1-dir "pkg.edn"))
          (pr-str {:id 'demo/onto
                   :ring 1
                   :version "0.1.0"
                   :default-prefix "demo"
                   :iri "https://example.org/demo#"
                   :requires {'demo/proj "0.1.0"}}))
    (let [chk (run-cli dir "pkg" "check")]
      (is (false? (:ok chk)))
      (is (= "pkg/check-failed" (get-in chk [:error :type])))
      (is (some #(= :pkg/ring-violation (:code %))
                (get-in chk [:error :data :findings]))))))

(deftest sdk-pkg-check-eval
  (testing "`(pkg-check)` works in read-only eval"
    (let [res (run-cli repo "eval" "--read-only" "--memory" "--" "(pkg-check)")]
      (is (true? (:ok res)) (pr-str res))
      (is (true? (get-in res [:data :value :ok])))
      (is (= 27 (get-in res [:data :value :checked]))))))

(deftest cli-pkg-new-end-to-end
  (let [dir (ktu/temp-dir "kimun-pkg-new-cli-")
        r1 (run-cli dir "pkg" "new" "--ring" "1" "acme/onto" "--prefix" "acme" "--iri" "urn:kimun:acme:onto:")
        r3 (run-cli dir "pkg" "new" "--ring" "3" "acme/docs")
        r4 (run-cli dir "pkg" "new" "--ring" "4" "acme/migrate" "--quarantine" "--retire-when" "drop after cutover")
        chk (run-cli dir "pkg" "check")
        lst (run-cli dir "pkg" "list")
        bad (run-cli dir "pkg" "new" "--ring" "0" "acme/core")]
    (is (true? (:ok r1)) (pr-str r1))
    (is (true? (:ok r3)) (pr-str r3))
    (is (true? (:ok r4)) (pr-str r4))
    (is (true? (:ok chk)) (pr-str chk))
    (is (= 24 (get-in chk [:data :checked])))
    (is (= [] (get-in chk [:data :findings])))
    (is (true? (:ok lst)))
    (is (false? (:ok bad)))))

(deftest cli-locked-package-directory-and-declare-read-eval
  (testing "kimun.lock.edn with package directory :path passes pkg check and loads .clj entry in declare read + eval"
    (let [root (ktu/temp-dir "kimun-locked-use-")
          ext-pkg (ktu/temp-dir "kimun-locked-ext-")
          ext-src (fs/path ext-pkg "src" "ext")
          onto-clj (str "(ns ext.onto (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs]))\n"
                        "(rdf/type ext.onto/Widget rdfs/Class)\n"
                        "(relation widget-title \"Widget title\" {:kind :property})\n")
          _ (fs/create-dirs ext-src)
          _ (spit (str (fs/path ext-src "onto.clj")) onto-clj)
          ext-sha (manifest/sha256-str onto-clj)]
      (spit (str (fs/path ext-pkg "pkg.edn"))
            (pr-str {:id 'ext/onto
                     :ring 1
                     :version "0.1.0"
                     :default-prefix "ext"
                     :iri "urn:kimun:test:ext:onto:"
                     :entry "src/ext/onto.clj"
                     :sha256 ext-sha
                     :requires {'vocab/rdf "1.0.0" 'vocab/rdfs "1.0.0"}
                     :provides {:ontologies ['ext.onto]}}))
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'ext/onto :path (str ext-pkg)}]))
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "app.clj"))
            (str "(ns app.main (:require [ext.onto :as ext] [vocab.rdf :as rdf]))\n"
                 "(rdf/type btn-save ext/Widget)\n"
                 "(ext/widget-title btn-save \"Save\")\n"))
      (let [chk (run-cli root "pkg" "check")
            rd (run-cli root "declare" "read")
            rd-one (run-cli root "declare" "read" "kimun/app.clj")
            ev (run-cli root "eval" "--read-only" "--memory" "--" "(count (q {:r \"ext.onto/widget-title\"}))")
            vd (run-cli root "eval" "--read-only" "--memory" "--"
                        "(view-data {:query \"[:find ?n :where [?p :prop/r \\\"ext.onto/widget-title\\\"] [?p :prop/a ?a] [?a :term/name ?n]]\"})")]
        (is (true? (:ok chk)) (pr-str chk))
        (is (= {:bundled 21 :project 0 :locked 1} (get-in chk [:data :by-origin])))
        (is (true? (:ok rd)) (pr-str rd))
        (is (= #{"ext.onto" "app.main"} (set (map :context (get-in rd [:data :files])))))
        (is (true? (:ok rd-one)) (pr-str rd-one))
        (is (= ["locked:ext/onto/src/ext/onto.clj"] (get-in rd-one [:data :required])))
        (is (true? (:ok ev)) (pr-str ev))
        (is (= 1 (get-in ev [:data :value])))
        (is (true? (:ok vd)) (pr-str vd))
        (is (= [["btn-save"]] (get-in vd [:data :value :rows]))))))

  (testing "Ring 4 governed CLI plugin pinned solely via kimun.lock.edn dispatches CLI and lists in plugins"
    (let [root (ktu/temp-dir "kimun-locked-cli-use-")
          ext-cli (ktu/temp-dir "kimun-locked-cli-ext-")
          ext-src (fs/path ext-cli "src" "greeter")
          cli-clj (str "(ns greeter.cli)\n"
                       "(def-plugin greeter {:doc \"Locked greeter plugin\"})\n"
                       "(def-command greeter hello\n"
                       "  {:doc \"Greet caller\" :read-only true :mcp {:arg \"who\"}}\n"
                       "  (fn [args _opts _ctx] {:hello (or (first args) \"world\")}))\n")
          _ (fs/create-dirs ext-src)
          _ (spit (str (fs/path ext-src "cli.clj")) cli-clj)
          cli-sha (manifest/sha256-str cli-clj)]
      (spit (str (fs/path ext-cli "pkg.edn"))
            (pr-str {:id 'greeter/cli
                     :ring 4
                     :version "0.1.0"
                     :entry "src/greeter/cli.clj"
                     :sha256 cli-sha
                     :provides {:faces ['greeter/cli] :commands ['greeter/hello]}}))
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'greeter/cli :path (str ext-cli) :sha256 cli-sha}]))
      (let [chk (run-cli root "pkg" "check")
            lst (run-cli root "plugins" "list")
            cmd (run-cli root "greeter" "hello" "kimun")
            by-name (into {} (map (juxt :name identity)) (get-in lst [:data :plugins]))]
        (is (true? (:ok chk)) (pr-str chk))
        (is (true? (:ok lst)) (pr-str lst))
        (is (= :governed (get-in by-name ["greeter" :origin])))
        (is (true? (:ok cmd)) (pr-str cmd))
        (is (= {:hello "kimun"} (:data cmd)))))))
