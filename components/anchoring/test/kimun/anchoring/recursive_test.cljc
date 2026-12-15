(ns kimun.anchoring.recursive-test
  "Recursive anchors (`{:in id}` steps, Web Annotation `refinedBy`) through
   `kimun.kernel.anchoring.declared` with the default registry: a Python function
   inside a Markdown fence, a Markdown section inside a Python docstring and a
   chain Markdown → Python → Markdown → Python, a frontmatter field through
   `{:in :yaml}`, a key of a `.yaml` file, a table cell through `{:in :table}`;
   their lines are lines of the FILE, they become unresolved when the inner part
   goes and mutated when its text changes while the outer block stays, and a
   badly written chain is `declare/bad-locator`."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.declared :as da]
            [kimun.base.interface.canon :as canon]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.declare.interface.declare :as declare]
            [kimun.languages.interface.languages :as languages]
            [kimun.markdown.interface.tables :as tables]
            [kimun.yaml.interface :as yaml]))

(defmacro ^:private with-pod
  "Runs `body` only when the pod parses Python and YAML; otherwise says it skipped."
  [name & body]
  `(if (and (ts/available?)
            (try (ts/parse-lang "" "python") (ts/parse-lang "" "yaml") true (catch Exception _# false)))
     (do ~@body)
     (println (str "SKIPPED (no tree-sitter pod with python and yaml): " ~name))))

(defn- props
  "The propositions of a declaration file that anchors each of the `ats`."
  [ats]
  (:propositions
   (declare/read-declarations
    (str "(ns t.d)\n(relation anchors \"A is in B.\")\n"
         (apply str (map-indexed (fn [i a] (str "(anchors x" i " " a ")\n")) ats)))
    "d.clj")))

(defn- rows
  "The rows of `ats` over `now` (path → text), compared with `then` when `changed`."
  [ats now then changed]
  (da/states host/host (props ats) {:languages languages/default :read-now #(get now %)
                                    :read-then #(get then %) :changed changed}))

(defn- one [at now & [then changed]] (first (rows [at] now then changed)))

(def md
  "A Markdown file with a frontmatter, a Python fence whose docstring is Markdown
   holding another Python fence, and a pipe table."
  (str "---\n"                       ; 0
       "status: draft\n"             ; 1
       "tags: [a, b]\n"              ; 2
       "---\n"                       ; 3
       "\n"                          ; 4
       "# Intro\n"                   ; 5
       "\n"                          ; 6
       "Texto.\n"                    ; 7
       "\n"                          ; 8
       "````python\n"                ; 9
       "import os\n"                 ; 10
       "\n"                          ; 11
       "def f(x):\n"                 ; 12
       "    \"\"\"\n"                ; 13
       "    # Uso\n"                 ; 14
       "\n"                          ; 15
       "    Llama a f.\n"            ; 16
       "\n"                          ; 17
       "    ```python\n"             ; 18
       "    def g():\n"              ; 19
       "        pass\n"              ; 20
       "    ```\n"                   ; 21
       "    \"\"\"\n"                ; 22
       "    return x\n"              ; 23
       "````\n"                      ; 24
       "\n"                          ; 25
       "| A | B |\n"                 ; 26
       "|---|---|\n"                 ; 27
       "| 1 | 2 |\n"                 ; 28
       "| 3 | 4 |\n"))               ; 29

(def fence "(at \"a.md\" [\"Intro\"] {:type :code :n 1}")
(def py-f (str fence " {:in :python} {:symbol \"f\"})"))
(def uso (str fence " {:in :python} {:docstring \"f\"} {:in :markdown} [\"Uso\"])"))
(def py-g (str fence " {:in :python} {:docstring \"f\"} {:in :markdown} [\"Uso\"] {:type :code :n 1} {:in :python} {:symbol \"g\"})"))
(def status "(at \"a.md\" [] {:type :opaque :n 1} {:in :yaml} {:key [\"status\"]})")
(def cell "(at \"a.md\" [\"Intro\"] {:type :opaque :n 1} {:in :table} {:row 2 :col \"B\"})")

(deftest a-part-of-a-part-resolves-with-the-lines-of-the-file
  (with-pod "a-part-of-a-part-resolves-with-the-lines-of-the-file"
    (let [now {"a.md" md}
          r #(one % now)]
      (testing "a Python function inside a Markdown fence"
        (let [x (r py-f)]
          (is (= [:resolved :definition [:python] [12 24]] ((juxt :status :kind :in :lines) x)))
          (is (str/starts-with? (:text x) "def f(x):"))
          (is (= (canon/digest host/host (:text x)) (:hash x)) "the hash is the innermost part's")))
      (testing "the Markdown docstring of that function, and a section of it"
        (is (= [:resolved :docstring [13 23]] ((juxt :status :kind :lines) (r (str fence " {:in :python} {:docstring \"f\"})")))))
        (is (= [:resolved :section [:python :markdown] [14 22]] ((juxt :status :kind :in :lines) (r uso)))))
      (testing "two levels down and back: Markdown → Python → Markdown → Python"
        (let [x (r py-g)]
          (is (= [:resolved :definition [:python :markdown :python] [19 21]] ((juxt :status :kind :in :lines) x)))
          (is (= "def g():\n    pass" (:text x)))))
      (testing "a frontmatter field through {:in :yaml}"
        (is (= [:resolved :key [1 2] "status: draft"] ((juxt :status :kind :lines :text) (r status))))
        (is (= [:resolved "b" [2 3]] ((juxt :status :text :lines)
                                       (r "(at \"a.md\" [] {:type :opaque :n 1} {:in :yaml} {:key [\"tags\" 1]})")))
            "an integer is the 0-based index of a sequence item"))
      (testing "a table cell and a table row through {:in :table}"
        (is (= [:resolved :cell [29 30] "4"] ((juxt :status :kind :lines :text) (r cell))))
        (is (= [:resolved :row "| 1 | 2 |"] ((juxt :status :kind :text)
                                              (r "(at \"a.md\" [\"Intro\"] {:type :opaque :n 1} {:in :table} {:row 1})"))))
        (is (= :unresolved (:status (r "(at \"a.md\" [\"Intro\"] {:type :opaque :n 1} {:in :table} {:row 3})")))
            "the header is not a data row: two rows only"))
      (testing "an anchor without {:in} keeps its row as it was (no :in key)"
        (let [x (r "(at \"a.md\" [\"Intro\"] {:type :code :n 1})")]
          (is (= [:resolved :block [9 25]] ((juxt :status :kind :lines) x)))
          (is (not (contains? x :in))))))))

(deftest the-inner-part-is-watched-like-any-part
  (with-pod "the-inner-part-is-watched-like-any-part"
    (let [changed-g (str/replace md "        pass\n" "        return 1\n")
          no-g (str/replace md "def g():" "def h():")
          new-status (str/replace md "status: draft" "status: done")]
      (testing "the inner part disappears: unresolved now, missing against a commit"
        (is (= :unresolved (:status (one py-g {"a.md" no-g}))))
        (is (= :missing (:status (one py-g {"a.md" no-g} {"a.md" md} #{"a.md"})))))
      (testing "its text changes while the outer fence stays where it was: mutated"
        (let [x (one py-g {"a.md" changed-g} {"a.md" md} #{"a.md"})]
          (is (= [:mutated [19 21]] ((juxt :status :lines) x)))
          (is (not= (:before x) (:hash x))))
        (is (= :mutated (:status (one status {"a.md" new-status} {"a.md" md} #{"a.md"}))))
        (is (= :anchored (:status (one cell {"a.md" new-status} {"a.md" md} #{"a.md"})))
            "a change elsewhere in the file leaves the cell anchored"))
      (testing "an unchanged file is not opened"
        (is (= [:anchored false] ((juxt :status :opened) (one py-g {"a.md" md} {"a.md" md} #{}))))))))

(deftest a-part-without-inner-text-or-an-ambiguous-outer-part
  (with-pod "a-part-without-inner-text-or-an-ambiguous-outer-part"
    (let [x (one "(at \"a.md\" [\"Intro\"] {:type :paragraph :n 1} {:in :python} {:symbol \"f\"})" {"a.md" md})]
      (is (= :unresolved (:status x)))
      (is (re-find #"no inner text" (:why x))))
    (is (= :unresolved (:status (one "(at \"a.md\" [\"Intro\"] {:type :code :n 2} {:in :python} {:symbol \"f\"})" {"a.md" md})))
        "no such outer part")
    (let [two "````python\ndef f(): pass\ndef f(): pass\n````\n"]
      (is (= :ambiguous (:status (one "(at \"b.md\" [] {:type :code :n 1} {:in :python} {:symbol \"f\"})" {"b.md" two})))
          "two inner parts match"))))

(deftest markdown-inside-a-clojure-docstring
  (with-pod "markdown-inside-a-clojure-docstring"
    (let [clj "(ns a)\n\n(defn f\n  \"Hace f.\n\n# Ejemplo\n\nUso.\"\n  [])\n"
          x (one "(at \"a.clj\" {:docstring \"f\"} {:in :markdown} [\"Ejemplo\"])" {"a.clj" clj})]
      (is (= [:resolved :section [:markdown] [5 8]] ((juxt :status :kind :in :lines) x))
          "the docstring starts on the line of its opening quote"))))

(deftest a-key-of-a-yaml-file
  (with-pod "a-key-of-a-yaml-file"
    (let [y "name: kimun\ndeps:\n  - id: a\n    v: 1\n  - id: b\n\"quoted key\": {x: 1}\n"
          now {"c.yaml" y}]
      (is (= [:resolved :key [0 1] "name: kimun"] ((juxt :status :kind :lines :text) (one "(at \"c.yaml\" {:key [\"name\"]})" now))))
      (is (= [:resolved "v: 1" [3 4]] ((juxt :status :text :lines) (one "(at \"c.yaml\" {:key [\"deps\" 0 \"v\"]})" now))))
      (is (= [:resolved "x: 1"] ((juxt :status :text) (one "(at \"c.yaml\" {:key [\"quoted key\" \"x\"]})" now))))
      (is (= :unresolved (:status (one "(at \"c.yaml\" {:key [\"deps\" 2]})" now))))
      (is (= :ambiguous (:status (one "(at \"d.yml\" {:key [\"a\"]})" {"d.yml" "a: 1\na: 2\n"})))
          "a repeated key is ambiguous")
      (is (= [{:key ["name"]} {:key ["deps"]} {:key ["deps" 0]} {:key ["deps" 0 "id"]} {:key ["deps" 0 "v"]}
              {:key ["deps" 1]} {:key ["deps" 1 "id"]} {:key ["quoted key"]} {:key ["quoted key" "x"]}]
             (mapv :locator (yaml/parts host/host y)))))))

(deftest the-table-reader
  (with-pod "the-table-reader"
    (is (= {:header ["A" "B"] :rows [{:cells ["1" "2"] :line 2 :text "| 1 | 2 |"}
                                     {:cells ["x \\| y" "z"] :line 3 :text "| x \\| y | z |"}]}
           (tables/read-table "| A | B |\n|---|---|\n| 1 | 2 |\n| x \\| y | z |")))
    (is (nil? (tables/read-table "no table here\n")))))

(deftest a-badly-written-chain-is-a-bad-locator
  (let [err (fn [at]
              (try (rows [at] {"a.md" md} nil nil) nil
                   (catch clojure.lang.ExceptionInfo e (ex-data e))))]
    (doseq [at [(str fence " {:in :cobol} {:symbol \"f\"})")              ; unknown language
                (str fence " {:in :python})")                             ; nothing after the step
                (str fence " {:in \"python\"} {:symbol \"f\"})")          ; not a keyword
                "(at \"a.md\" {:in :yaml} {:key [\"status\"]})"             ; {:in} on the whole file
                "(at \"a.yaml\" {:key [\"a\"]} {:in :markdown} [\"T\"])"     ; YAML parts have no inner text
                "(at \"a.md\" [\"Intro\"] {:type :opaque :n 1} {:in :table} {:row 0})"
                "(at \"c.yaml\" {:key []})"]]
      (let [e (err at)]
        (is (= :declare/bad-locator (:type e)) at)
        (is (= "d.clj" (:file e)) at)))))
