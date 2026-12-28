(ns kimun.cli.main-test
  "The CLI entry point: version, usage, formats and the not-yet-available
   evaluator surface (docs/v2/06 §1)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.cli.main :as cli]
            [kimun.service.in-process :as main]
            [kimun.envelope.interface :as env]
            [kimun.out.interface.out :as out]
            [kimun.command.interface :as command]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})
(def cwd (System/getProperty "user.dir"))

(defn- run [& argv] (main/run argv env cwd))

(deftest version-matches-resources-VERSION
  (let [{:keys [envelope]} (run "--version")
        expected (str/trim (slurp (io/resource "VERSION")))]
    (is (true? (:ok envelope)))
    (is (= "version" (:command envelope)))
    (is (= expected (get-in envelope [:data :version])))
    (is (= "sldb-v2" (get-in envelope [:data :kernel])))
    (is (string? (get-in envelope [:data :bb])))
    (is (string? (get-in envelope [:data :git])))
    (is (= envelope (:envelope (run "version"))) "the bare token is an alias of --version")))

(deftest the-client-answers-help-and-version-as-the-commands-do
  (doseq [argv [[] ["--help"] ["help"] ["declare" "--help"] ["help" "graph" "edges-to"] ["--help" "--format" "json"]
                ["--version"] ["version"] ["version" "--format" "edn"] ["--format" "text" "--version"]
                ["graph" "data" "--limit" "2" "--version"]]]
    (is (= (select-keys (main/run argv env cwd) [:envelope :fmt])
           (cli/answered-here argv env cwd))
        (pr-str argv))))

(deftest the-client-leaves-to-the-service-what-it-cannot-answer
  (doseq [argv [["declare" "read"] ["stores" "health"] ["(q)"] ["--bogus" "--help"]
                ["--version" "--format" "xml"] ["stores" "changed" "--since"]
                ["graph" "find" "--" "--help"] ["pod" "install" "--version" "1.0.0"]]]
    (is (nil? (cli/answered-here argv env cwd)) (pr-str argv))))

(deftest usage-lists-every-group-and-option
  ;; --help is the surface list (README): every dispatched group and every
  ;; option a group spec accepts must appear there
  (doseq [g (sort (main/group-names))]
    (is (str/includes? command/usage (str g " ")) (str "group " g " missing from --help")))
  (doseq [k (sort (keys command/group-specs))]
    (is (str/includes? command/usage (str "--" (name k))) (str "option --" (name k) " missing from --help"))))

(deftest unknown-first-token-is-the-evaluator-stub
  (let [{:keys [envelope]} (run "no-such-group" "task")]
    (is (false? (:ok envelope)))
    (is (= 6 (:exit envelope)))
    (is (= 6 (env/exit-code envelope)))
    (is (= "eval/not-available" (get-in envelope [:error :type])))
    (is (str/includes? (get-in envelope [:error :message]) "kimun no-such-group task"))
    (is (= ["no-such-group" "task"] (get-in envelope [:error :data :tokens])))))

(deftest edn-format-round-trips-the-envelope
  (let [{:keys [envelope fmt]} (run "--version" "--format" "edn")]
    (is (= "edn" fmt))
    (is (= envelope (edn/read-string (out/emit envelope fmt))))))

(deftest text-format-is-human-readable
  (let [{:keys [envelope fmt]} (run "--version" "--format" "text")
        s (out/emit envelope fmt)]
    (is (= "text" fmt))
    (is (not (str/blank? s)))
    (is (str/includes? s "version"))
    (testing "a failure renders its type and message"
      (let [{:keys [envelope fmt]} (run "no-such-group" "x" "--format" "text")
            s (out/emit envelope fmt)]
        (is (str/starts-with? s "✗ eval/not-available:"))))))

(deftest unknown-option-is-a-usage-error
  (let [{:keys [envelope fmt]} (run "stores" "health" "--bogus")]
    (is (false? (:ok envelope)))
    (is (= 6 (:exit envelope)))
    (is (contains? #{"org.babashka/cli" "cli/usage"} (get-in envelope [:error :type])))
    (is (str/includes? (get-in envelope [:error :message]) "--bogus"))
    (is (= "json" fmt))
    (testing "the requested format survives a parse error"
      (is (= "text" (:fmt (run "--bogus" "--format" "text")))))
    (testing "an invalid --format value is a usage error"
      (is (= 6 (:exit (:envelope (run "--version" "--format" "xml"))))))
    (testing "a value-taking option without its value is a usage error"
      (let [e (:envelope (run "stores" "changed" "--since"))]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e)))))))

(deftest no-args-and-help-print-usage-as-text
  (doseq [argv [[] ["--help"] ["help"]]]
    (let [{:keys [envelope fmt]} (main/run argv env cwd)]
      (is (true? (:ok envelope)))
      (is (= "text" fmt))
      (is (str/includes? (get-in envelope [:data :usage]) "stores health"))
      (is (str/includes? (out/emit envelope fmt) "usage: kimun")))))

(deftest json-format-renders-namespaced-types-as-strings
  (let [{:keys [envelope]} (run "no-such-group" "x")
        s (out/emit envelope "json")]
    (is (str/includes? s "\"eval/not-available\""))
    (is (not (str/includes? s "Exception")))))

(deftest specs-stay-in-sync-with-command-namespaces
  (let [nses ['kimun.command.commands.stores
              'kimun.http.serve
              'kimun.command.commands.code
              'kimun.mcp.command
              'kimun.command.commands.pkg
              'kimun.command.commands.sparql
              'kimun.command.commands.include
              'kimun.command.commands.doctor
              'kimun.command.commands.direct
              'kimun.command.commands.vocab
              'kimun.command.commands.fields
              'kimun.command.commands.declare
              'kimun.command.commands.publications]
        merged (merge (apply merge (for [n nses] @(requiring-resolve (symbol (name n) "spec"))))
                      @(requiring-resolve 'kimun.session-command.interface/spec))]
    (doseq [[k v] merged]
      (is (= v (get command/group-specs k)) (str "group-specs entry for " k)))))

(deftest extra-positional-arguments-are-usage-errors-everywhere
  ;; A command that takes no positional argument must say so instead of ignoring it
  ;; (2026-12-13: `stores health extra`, `pkg list extra`, `types list extra` and
  ;; `plugins list extra` answered as if nothing had been passed).
  (let [dir (ktu/temp-dir "kimun-extra-args-")]
    (doseq [argv [["stores" "health" "extra"]
                  ["pkg" "list" "extra"]
                  ["types" "list" "extra"]
                  ["plugins" "list" "extra"]
                  ["include" "check" "extra"]
                  ["code" "catalog" "extra"]
                  ["resident" "status" "extra"]
                  ["extract" "TaskDoc" "extra"]
                  ["render" "TaskDoc" "extra"]
                  ["validate" "TaskDoc" "extra"]]]
      (let [e (:envelope (main/run (conj argv "--format" "json") {"USER" "tester"} (str dir)))]
        (is (= "cli/usage" (get-in e [:error :type])) (str argv " " (pr-str e)))
        (is (= 6 (:exit e)) (str argv))))))

(deftest every-subcommand-is-in-the-usage-text
  ;; `kimun --help` is the only map of the CLI (docs/v2/06 §3). A subcommand the group knows and
  ;; the usage does not mention is invisible (`fields update` and `pkg init` were,
  ;; 2026-12-13). Asking each group for an unknown subcommand returns its `:known` list.
  (let [dir (ktu/temp-dir "kimun-usage-sync-")
        usage (str (:data (:envelope (main/run ["--help"] {} (str dir)))))
        groups (sort (main/group-names))]
    (is (seq groups))
    (doseq [g groups]
      (let [e (:envelope (main/run [g "__not-a-subcommand__" "--format" "json"] {} (str dir)))
            known (get-in e [:error :data :known])]
        (doseq [sub (or known [])]
          (is (str/includes? usage (str sub))
              (str "`" g " " sub "` is a subcommand and `kimun --help` does not name it")))))))

(deftest every-option-is-in-the-usage-text
  ;; An option the parser accepts and `kimun --help` never names is an option nobody finds
  ;; (2026-12-13: 17 of the 64 were in that state). The spec is the source, so the test reads it.
  (let [dir (ktu/temp-dir "kimun-usage-options-")
        usage (str (:data (:envelope (main/run ["--help"] {} (str dir)))))]
    (is (seq command/group-specs))
    (doseq [k (sort (keys command/group-specs))]
      (is (str/includes? usage (str "--" (name k)))
          (str "the option `--" (name k) "` parses and `kimun --help` does not name it")))))

(deftest a-path-that-cannot-be-written-is-the-callers-mistake
  ;; `path/forbidden` and `path/not-a-file` exited 70 ("anything else") when they first appeared
  ;; (2026-12-14): the caller's bad path is exit 6, as every usage error, not an internal failure.
  (let [dir (ktu/temp-dir "kimun-paths-")
        _ (fs/create-dirs (fs/path dir "kimun"))
        _ (spit (str (fs/path dir "kimun" "p.clj")) "(ns p)\n(relation isa \"d\")\n(isa a b)\n")
        _ (fs/create-dirs (fs/path dir "adir"))
        run (fn [& argv] (:envelope (main/run (into (vec argv) ["--format" "json"]) {"USER" "tester"} (str dir))))]
    (doseq [[argv type] [[["graph" "export" "-o" "../fuera.json"] "path/forbidden"]
                         [["graph" "export" "-o" "adir"] "path/not-a-file"]]]
      (let [e (apply run argv)]
        (is (= type (get-in e [:error :type])) (pr-str e))
        (is (= 7 (:exit e)) (str argv " → " (:exit e) " (7: cannot do that here, not 70)"))))))

(deftest a-value-that-starts-with-a-colon-is-a-value
  ;; A term written as a Clojure keyword is a value a command may want. babashka.cli took it for
  ;; an option and answered "Unknown option: :desk/goal" before the command saw it (2026-12-14).
  (let [dir (ktu/temp-dir "kimun-colon-")
        _ (fs/create-dirs (fs/path dir "kimun"))
        _ (spit (str (fs/path dir "kimun" "p.clj")) "(ns p)\n(relation isa \"d\")\n(isa a b)\n")
        run (fn [& argv] (:envelope (main/run (into (vec argv) ["--format" "json"]) {"USER" "tester"} (str dir))))]
    (testing "as a positional it reaches the command, colon and all"
      (let [e (run "graph" "node" ":a")]
        (is (= "graph/missing" (get-in e [:error :type])) (pr-str e))
        (is (= ":a" (get-in e [:error :data :node])) "the token arrives as it was written"))
      (let [e (run "graph" "find" ":a")]
        (is (true? (:ok e)) (pr-str e))))
    (testing "an unknown option is still an option error"
      (let [e (run "graph" "data" "--nope" "1")]
        (is (= "org.babashka/cli" (get-in e [:error :type])) (pr-str e))))
    (testing "the ordinary options still parse"
      (let [e (run "graph" "data" "--limit" "2")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 1 (get-in e [:data :stats :returned-edges])) (str "one proposition, one edge: " (pr-str e)))))))

(deftest the-double-dash-ends-the-options
  ;; `--` makes what follows positional, verbatim, `--format` included. A value with a leading dash
  ;; is only writable behind it; a value with a leading colon needs no help (2026-12-14).
  (let [dir (ktu/temp-dir "kimun-dashdash-")
        _ (fs/create-dirs (fs/path dir "kimun"))
        _ (spit (str (fs/path dir "kimun" "p.clj")) "(ns p)\n(relation isa \"d\")\n(isa a b)\n")
        run (fn [& argv] (:envelope (main/run (vec argv) {"USER" "tester"} (str dir))))]
    (testing "a text that starts with a dash is reachable behind it"
      (let [e (run "graph" "find" "--" "-x")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "-x" (get-in e [:data :query])))))
    (testing "an option after it is a positional, so the command sees an extra argument"
      (let [e (run "graph" "find" "--" "a" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])) (pr-str e)))
      (testing "and with the option before it, the same command answers"
        (let [e (run "graph" "find" "--format" "json" "--" "-x")]
          (is (true? (:ok e)) (pr-str e)))))))
