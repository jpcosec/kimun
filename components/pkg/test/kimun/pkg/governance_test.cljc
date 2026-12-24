(ns kimun.pkg.governance-test
  "Tests for declarative `:governance` manifest validation, AST ring/docstring
   linting, forbidden source pattern checks, Lean 4 static & build checks,
   and the `kimun pkg init` plugin repository cookiecutter."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.pkg.manifest :as manifest]
            [kimun.pkg.resolver :as resolver]
            [kimun.test-util.interface :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (command/run (vec argv) {"USER" "tester"} (str cwd) test-sdk/base)))

(deftest validate-governance-manifest-rules
  (testing "rejects malformed :governance, bad regex, and incomplete :lean config"
    (is (some #(= :pkg/invalid-governance (:code %))
              (manifest/validate-manifest
               {:id 'a/b :ring 4 :version "0.1.0" :governance "bad"})))
    (is (some #(= :pkg/invalid-governance (:code %))
              (manifest/validate-manifest
               {:id 'a/b :ring 4 :version "0.1.0"
                :governance {:lint {:forbid-patterns ["[unclosed"]}}})))
    (is (some #(= :pkg/invalid-governance (:code %))
              (manifest/validate-manifest
               {:id 'a/b :ring 1 :version "0.1.0"
                :default-prefix "a" :iri "urn:a:b:"
                :governance {:lean {:required? true :project "formal/lean" :modules []}}})))
    (is (empty?
         (manifest/validate-manifest
          {:id 'a/b :ring 1 :version "0.1.0"
           :default-prefix "a" :iri "urn:a:b:"
           :governance {:lint {:rings? true :docstrings? true}
                        :lean {:required? true :project "formal/lean" :modules ["A/B.lean"]}}})))))

(deftest governance-ast-rings-docstrings-patterns-and-lean-static
  (testing "rejects forbidden ring forms, missing docstrings, forbidden patterns, and sorrys"
    (let [root (ktu/temp-dir "kimun-gov-fail-")
          r1-dir (fs/path root "packages" "bad" "onto")
          r4-dir (fs/path root "packages" "bad" "ui")
          lean-dir (fs/path root "formal" "lean" "Bad")]
      (fs/create-dirs (fs/path r1-dir "src" "bad"))
      (fs/create-dirs (fs/path r4-dir "src" "bad"))
      (fs/create-dirs (fs/path root "src"))
      (fs/create-dirs lean-dir)
      (spit (str (fs/path root "formal" "lean" "lean-toolchain")) "leanprover/lean4:v4.36.0\n")
      (spit (str (fs/path root "formal" "lean" "lakefile.toml")) "name = \"bad\"\n")
      (spit (str (fs/path lean-dir "Oops.lean"))
            "theorem t : True := by sorry\n")
      (let [r1-src (str "(ns bad.onto)\n"
                        "(defn public-fn [x] x)\n"
                        "(reading (files \"*.md\") (fn [d] nil))\n")
            ui-src (str "(ns bad.ui \"Governed UI.\")\n")
            r1-sha (host/sha256-str r1-src)
            ui-sha (host/sha256-str ui-src)]
        (spit (str (fs/path r1-dir "src" "bad" "onto.clj")) r1-src)
        (spit (str (fs/path r4-dir "src" "bad" "ui.clj")) ui-src)
        (spit (str (fs/path root "src" "legacy.ts")) "import x from 'htm'\n")
        (spit (str (fs/path r1-dir "pkg.edn"))
              (pr-str {:id 'bad/onto :ring 1 :version "0.1.0"
                       :default-prefix "bad" :iri "urn:bad:onto:"
                       :governance {:lint {:rings? true :docstrings? true}
                                    :lean {:required? true :project "formal/lean" :modules ["Bad/Oops.lean"]}}
                       :entry "src/bad/onto.clj" :sha256 r1-sha}))
        (spit (str (fs/path r4-dir "pkg.edn"))
              (pr-str {:id 'bad/ui :ring 4 :version "0.1.0"
                       :governance {:lint {:scan-paths ["src"] :forbid-patterns ["from 'htm'"]}}
                       :entry "src/bad/ui.clj" :sha256 ui-sha}))
        (spit (str (fs/path root "kimun.lock.edn"))
              "[ {:id bad/onto :path \"packages/bad/onto\"} {:id bad/ui :path \"packages/bad/ui\"} ]\n")
        (let [res (resolver/check-project (str root))
              codes (set (map :code (:findings res)))]
          (is (false? (:ok res)))
          (is (contains? codes :pkg/ring-forbidden-form) (pr-str (:findings res)))
          (is (contains? codes :pkg/missing-docstring) (pr-str (:findings res)))
          (is (contains? codes :pkg/forbidden-pattern) (pr-str (:findings res)))
          (is (contains? codes :pkg/lean-sorry) (pr-str (:findings res))))))))

(deftest cli-pkg-init-clj-and-ui-pass-check-and-lean
  (let [tmp (ktu/temp-dir "kimun-pkg-init-")
        clj-dir (fs/path tmp "demo-domain")
        ui-dir (fs/path tmp "demo-ui")]
    (testing "pkg init clj builds valid multi-ring repo with Lean proof"
      (let [res (run-cli tmp "pkg" "init" "demo-domain" "--kind" "clj" "--dir" (str clj-dir))]
        (is (true? (:ok res)) (pr-str res))
        (is (true? (get-in res [:data :check :ok])))
        (let [chk (run-cli clj-dir "pkg" "check" "--lean")]
          (is (true? (:ok chk)) (pr-str chk))
          (is (= [] (get-in chk [:data :findings])))
          (is (seq (get-in chk [:data :governance :lean-builds]))))))
    (testing "pkg init ui builds valid Ring 4 UI repo with pattern guard and Lean proof"
      (let [res (run-cli tmp "pkg" "init" "demo-ui" "--kind" "ui" "--dir" (str ui-dir))]
        (is (true? (:ok res)) (pr-str res))
        (is (true? (get-in res [:data :check :ok])))
        (let [chk (run-cli ui-dir "pkg" "check" "--lean")]
          (is (true? (:ok chk)) (pr-str chk))
          (is (= [] (get-in chk [:data :findings]))))))))
