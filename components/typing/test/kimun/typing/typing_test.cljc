(ns kimun.typing.typing-test
  "Tests for `kimun.lib.typing.typing`: universal type validation across Markdown
   documents, sections, grapheme spans, Clojure definitions/namespaces,
   docstrings, symbolic nodes, dotted type inheritance, and missing/unresolved
   diagnostics."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.tree-sitter.interface :as ts]
            [kimun.graph.interface.db :as db]
            [kimun.typing.typing :as typing]))

(def h host/host)

(defn- build-db [ops]
  (db/transact (db/empty-db) h ops))

(def sample-task-md
  (str "---\n"
       "id: task-101\n"
       "summary: |\n"
       "  First paragraph.\n"
       "\n"
       "  Second paragraph.\n"
       "status: active\n"
       "---\n\n"
       "# Task 101\n\n"
       "## Goal\n\n"
       "Build universal typing cleanly.\n\n"
       "## Scope\n\n"
       "Covers documents, sections, spans, code, and docstrings.\n"))

(def sample-clj
  (str "(ns demo.core\n"
       "  \"Core namespace docstring with enough detail.\"\n"
       "  (:require [kimun.graph.interface.db :as kdb]))\n"
       "(def version \"Semantic version string.\" \"1.0.0\")\n"
       "(defn compute \"Computes result from input.\" [x] (+ x 1))\n"
       "(defn undocumented [x] x)\n"))

(deftest validates-all-five-target-kinds-valid-and-invalid
  (let [files {"desk/tasks/t1.md" sample-task-md
               "desk/tasks/bad.md" "---\nsummary: only\n---\n\n# Bad\n\n## Goal\n\n   \n"
               "src/demo/core.cljc" sample-clj}
        d-valid (build-db
                 [{:op :def-type :name "Doc"
                   :spec {:kind :document :required-keys ["id"] :non-blank? true}
                   :context "t"}
                  {:op :def-type :name "Doc.Task"
                   :spec {:kind :markdown :required-keys ["status"] :sections ["Goal" "Scope"]}
                   :context "t"}
                  {:op :def-type :name "GoalSection"
                   :spec {:kind :section :non-blank? true :must-include ["universal typing"] :min-length 10}
                   :context "t"}
                  {:op :def-type :name "Phrase"
                   :spec {:kind :span :pattern "^[A-Z].*" :min-length 5 :max-length 60}
                   :context "t"}
                  {:op :def-type :name "CoreFn"
                   :spec {:kind :definition :has-docstring? true :must-include "Computes"}
                   :context "t"}
                  {:op :def-type :name "CoreDef"
                   :spec {:kind :def :has-docstring? true :pattern "\\(def version"}
                   :context "t"}
                  {:op :def-type :name "CoreNs"
                   :spec {:kind :ns :has-docstring? true :pattern "^\\(ns demo\\.core"}
                   :context "t"}
                  {:op :def-type :name "GoodDocstring"
                   :spec {:kind :docstring :non-blank? true :min-length 15}
                   :context "t"}
                  {:op :def-type :name "ServiceTerm"
                   :spec {:kind :term :pattern "^svc\\."}
                   :context "t"}
                  {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator []}} :type "Doc.Task" :context "t"}
                  {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator [["Task 101" "Goal"]]}} :type "GoalSection" :context "t"}
                  {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator [["Task 101" "Goal"] {:type :paragraph :n 1} [0 22]]}} :type "Phrase" :context "t"}
                  {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:defn "compute"}]}} :type "CoreFn" :context "t"}
                  {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:def "version"}]}} :type "CoreDef" :context "t"}
                  {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:ns "demo.core"}]}} :type "CoreNs" :context "t"}
                  {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:docstring "compute"}]}} :type "GoodDocstring" :context "t"}
                  {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:ns-docstring "demo.core"}]}} :type "GoodDocstring" :context "t"}
                  {:op :bind-type :target 'svc.auth :type "ServiceTerm" :context "t"}])]
    (when (ts/available?)
      (let [res (typing/validate h d-valid {:read-now files})]
        (is (true? (:ok? res)) (pr-str (:results res)))
        (is (= 9 (:checked res)))
        (is (= 9 (:valid res)))
        (is (= 0 (:invalid res)))
        (is (every? :valid? (:results res)))))))

(deftest reports-descriptive-failures-across-all-kinds-and-missing-types
  (let [files {"desk/tasks/t1.md" sample-task-md
               "desk/tasks/bad.md" "---\nsummary: only\n---\n\n# Bad\n\n## Goal\n\n   \n"
               "src/demo/core.cljc" sample-clj}
        d-bad (build-db
               [{:op :def-type :name "Doc"
                 :spec {:kind :document :required-keys ["id"]}
                 :context "t"}
                {:op :def-type :name "Doc.Task"
                 :spec {:kind :markdown :required-keys ["status"] :sections ["Goal" "Scope"]}
                 :context "t"}
                {:op :def-type :name "GoalSection"
                 :spec {:kind :section :non-blank? true :must-include "mandatory-token"}
                 :context "t"}
                {:op :def-type :name "ShortSpan"
                 :spec {:kind :span :max-length 5 :pattern "^[0-9]+$"}
                 :context "t"}
                {:op :def-type :name "DocumentedDefn"
                 :spec {:kind :definition :has-docstring? true}
                 :context "t"}
                {:op :def-type :name "LongDocstring"
                 :spec {:kind :docstring :min-length 200}
                 :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/bad.md" :locator []}} :type "Doc.Task" :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/bad.md" :locator [["Bad" "Goal"]]}} :type "GoalSection" :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator [["Task 101" "Goal"] {:type :paragraph :n 1} [0 15]]}} :type "ShortSpan" :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/missing.md" :locator []}} :type "Doc" :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator []}} :type "NoSuchType" :context "t"}
                {:op :bind-type :target {:anchor {:path "desk/tasks/t1.md" :locator [["Nonexistent"]]}} :type "GoalSection" :context "t"}
                {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:defn "undocumented"}]}} :type "DocumentedDefn" :context "t"}
                {:op :bind-type :target {:anchor {:path "src/demo/core.cljc" :locator [{:docstring "compute"}]}} :type "LongDocstring" :context "t"}])]
    (when (ts/available?)
      (let [res (typing/validate h d-bad {:read-now files})
            by-target (into {} (map (juxt :target identity)) (:results res))]
        (is (false? (:ok? res)))
        (is (= 8 (:checked res)))
        (is (= 0 (:valid res)))
        (is (= 8 (:invalid res)))
        (testing "inherited Doc.Task catches parent's id + child's status and Scope"
          (let [errs (:errors (get by-target {:anchor {:path "desk/tasks/bad.md" :locator []}}))]
            (is (some #(re-find #"id" %) errs))
            (is (some #(re-find #"status" %) errs))
            (is (some #(re-find #"Scope" %) errs))))
        (testing "section, span, missing file, undefined type, unresolved section"
          (is (seq (:errors (get by-target {:anchor {:path "desk/tasks/bad.md" :locator [["Bad" "Goal"]]}}))))
          (is (= 2 (count (:errors (get by-target {:anchor {:path "desk/tasks/t1.md" :locator [["Task 101" "Goal"] {:type :paragraph :n 1} [0 15]]}})))))
          (is (some #(re-find #"file not found" %) (:errors (get by-target {:anchor {:path "desk/tasks/missing.md" :locator []}}))))
          (is (some #(re-find #"undefined type" %) (:errors (get by-target {:anchor {:path "desk/tasks/t1.md" :locator []}}))))
          (is (some #(re-find #"unresolved" %) (:errors (get by-target {:anchor {:path "desk/tasks/t1.md" :locator [["Nonexistent"]]}})))))
        (testing "Clojure definition missing docstring and docstring below min-length"
          (is (= ["missing required docstring"]
                 (:errors (get by-target {:anchor {:path "src/demo/core.cljc" :locator [{:defn "undocumented"}]}}))))
          (is (some #(re-find #"min-length" %)
                    (:errors (get by-target {:anchor {:path "src/demo/core.cljc" :locator [{:docstring "compute"}]}})))))))))

(deftest dotted-fallback-and-symbolic-targets-work-without-pod
  (let [d (build-db
           [{:op :def-type :name "Doc"
             :spec {:kind :markdown :required-keys ["id"]}
             :context "t"}
            {:op :def-type :name "Term.Api"
             :spec {:kind :term :pattern "^api\\."}
             :context "t"}
            {:op :def-type :name "SrcGlob"
             :spec {:kind :files :pattern "^src/"}
             :context "t"}
            {:op :bind-type :target {:anchor {:path "a.md" :locator []}} :type "Doc.Inherited" :context "t"}
            {:op :bind-type :target 'api.v1 :type "Term.Api.Users" :context "t"}
            {:op :bind-type :target {:files "src/**/*.cljc"} :type "SrcGlob" :context "t"}])
        res (typing/validate h d {:read-now {"a.md" "---\nid: a\n---\n# A\n"}})]
    (is (true? (:ok? res)) (pr-str (:results res)))
    (is (= 3 (:valid res)))))

(deftest a-class-only-isa-asserts-may-be-declared-by-nobody
  (let [res (typing/validate h (build-db [{:op :assert :r "isa" :a {:term "alpha"} :b {:term "Widget"}}
                                          {:op :bind-type :target {:term "beta"} :type "Gadget"}])
                             {:read-now (constantly nil)})
        by-type (into {} (map (juxt :type identity)) (:results res))]
    (is (= {:checked 2 :valid 0 :invalid 1 :undeclared 1}
           (select-keys res [:checked :valid :invalid :undeclared])))
    (is (false? (:ok? res)))
    (is (= {:valid? true :undeclared? true :errors []}
           (select-keys (by-type "Widget") [:valid? :undeclared? :errors])))
    (is (= ["undefined type `Gadget`"] (:errors (by-type "Gadget"))))))

(deftest a-files-pattern-is-judged-file-by-file
  (let [d (build-db [{:op :def-type :name "LongDoc" :spec {:kind :markdown :min-length 10} :context "t"}
                     {:op :assert :r "isa" :a {:files "docs/*.md"} :b {:term "LongDoc"}}
                     {:op :assert :r "isa" :a {:anchor {:path "docs/short.md" :locator []}} :b {:term "LongDoc"}}])
        texts {"docs/good.md" "# Good\n\nLong enough.\n" "docs/short.md" "tiny" "other.md" "x"}
        res (typing/validate h d {:read-now texts :paths (keys texts)})]
    (testing "each file once, also when a pattern and the file itself say the class; never the pattern"
      (is (= {{:anchor {:path "docs/good.md" :locator []}} []
              {:anchor {:path "docs/short.md" :locator []}} ["length 4 is below :min-length 10"]}
             (into {} (map (juxt :target :errors)) (:results res))))
      (is (= 2 (:checked res))))
    (testing "without the project files it does not answer as if there were none"
      (is (thrown? clojure.lang.ExceptionInfo (typing/validate h d {:read-now texts}))))))
