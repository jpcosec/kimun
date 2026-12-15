(ns kimun.code.anchors-test
  "The one generic tree-sitter adapter over the grammar tables (Python,
   JavaScript, TypeScript, TSX, SQL): symbols with qualified paths, docstrings,
   signatures and imports; the uniform `{:symbol …}`/`{:docstring …}` selector
   through `kimun.kernel.anchoring.declared`; the outline `reading/doc-of` gives."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as da]
            [kimun.base.interface.canon :as canon]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.analysis.interface.ast-compact :as ast-compact]
            [kimun.code.anchors :as ca]
            [kimun.code.grammars :as g]
            [kimun.declare.interface.declare :as declare]
            [kimun.declare.interface.reading :as reading]
            [kimun.languages.interface.languages :as languages]))

(defmacro ^:private with-pod
  "Runs `body` only when the pod parses `grammar`; otherwise says it skipped."
  [name grammar & body]
  `(if (and (ts/available?)
            (try (ts/parse-lang "" ~grammar) true (catch Exception _# false)))
     (do ~@body)
     (println (str "SKIPPED (no tree-sitter pod with " ~grammar "): " ~name))))

(def py
  (str "\"\"\"Module doc.\"\"\"\n"
       "import os\n"
       "from a.b import c as d, e\n"
       "\n"
       "@decor\n"
       "class Foo(Base):\n"
       "    \"\"\"Foo doc.\n"
       "\n"
       "        Indented.\n"
       "    \"\"\"\n"
       "    def m(self, a: int,\n"
       "          *args, **kw) -> str:\n"
       "        \"\"\"m doc.\"\"\"\n"
       "        return a\n"
       "\n"
       "    @property\n"
       "    async def n(self): pass\n"
       "\n"
       "def top(x):\n"
       "    # a comment first\n"
       "    \"top doc\"\n"
       "    def inner(): pass\n"
       "\n"
       "def dup(): pass\n"
       "def dup(): pass\n"))

(deftest python-symbols-paths-kinds-docstrings-signatures
  (with-pod "python-symbols" "python"
    (let [o (ca/code-outline g/python py)
          by (into {} (map (juxt :path identity)) (:symbols o))]
      (is (= :python (:language o)))
      (is (= "Module doc." (:docstring o)))
      (is (= ["os" "a.b"] (:imports o)))
      (is (= ["Foo" "Foo.m" "Foo.n" "top" "top.inner" "dup" "dup"] (mapv :path (:symbols o))))
      (is (= [:class :method :method :function :function :function :function] (mapv :kind (:symbols o))))
      (is (= "Foo" (:parent (by "Foo.m"))))
      (is (= "Foo doc.\n\nIndented." (:docstring (by "Foo"))) "indentation cleaned as inspect.cleandoc")
      (is (= "m doc." (:docstring (by "Foo.m"))))
      (is (= "top doc" (:docstring (by "top"))) "a comment before the docstring does not hide it")
      (is (= "m(self, a: int, *args, **kw) -> str" (:signature (by "Foo.m"))))
      (is (= "top(x)" (:signature (by "top"))))
      (is (nil? (:signature (by "Foo"))) "a class has no callable signature in Python's table")
      (is (= ["decor"] (:decorators (by "Foo"))))
      (is (= ["property"] (:decorators (by "Foo.n"))))
      (is (= [4 17] (:lines (by "Foo"))) "the span of a decorated class starts at its decorator"))))

(deftest python-elements-are-hashed-parts
  (with-pod "python-elements" "python"
    (let [els (ca/elements host/host g/python py)
          m (first (filter #(= {:symbol "Foo.m"} (:locator %)) els))
          md (first (filter #(= {:docstring "Foo.m"} (:locator %)) els))]
      (is (= :definition (:kind m)))
      (is (= :method (:symbol-kind m)))
      (is (= (canon/digest host/host (:text m)) (:hash m)))
      (is (re-find #"^def m\(self" (:text m)))
      (is (= :docstring (:kind md)))
      (is (= (canon/digest host/host "m doc.") (:hash md)))
      (is (= 2 (count (ca/matching-elements els {:symbol "dup"}))) "a repeated path is two parts"))))

(def ts-src
  (str "import { x } from \"./x\";\n"
       "import * as y from 'y';\n"
       "\n"
       "/** Foo doc. */\n"
       "export class Foo extends Bar {\n"
       "  /** m doc */\n"
       "  m(a: number): string { return \"\"; }\n"
       "}\n"
       "\n"
       "// not a doc comment\n"
       "/**\n"
       " * top doc\n"
       " */\n"
       "export function top(a: string, b?: number): void {}\n"
       "\n"
       "export const arrow = (a: number) => a;\n"
       "interface I { f(): void }\n"
       "type T = string;\n"
       "enum E { A }\n"))

(deftest typescript-and-tsx-share-the-table
  (with-pod "typescript" "typescript"
    (let [o (ca/code-outline g/typescript ts-src)
          by (into {} (map (juxt :path identity)) (:symbols o))]
      (is (= ["./x" "y"] (:imports o)))
      (is (= ["Foo" "Foo.m" "top" "arrow" "I" "T" "E"] (mapv :path (:symbols o))))
      (is (= [:class :method :function :function :interface :type :enum] (mapv :kind (:symbols o))))
      (is (= "Foo doc." (:docstring (by "Foo"))))
      (is (= "m doc" (:docstring (by "Foo.m"))))
      (is (= "top doc" (:docstring (by "top"))) "only the /** run right above counts")
      (is (= "m(a: number): string" (:signature (by "Foo.m"))))
      (is (= "top(a: string, b?: number): void" (:signature (by "top"))))
      (is (= "arrow(a: number)" (:signature (by "arrow"))))
      (is (= [4 8] (:lines (by "Foo"))) "export is part of the definition")))
  (with-pod "tsx" "tsx"
    (is (= ["App"] (mapv :path (:symbols (ca/code-outline g/tsx "export function App() { return <div/>; }\n")))))))

(deftest javascript-functions-and-classes
  (with-pod "javascript" "javascript"
    (let [o (ca/code-outline g/javascript
                             (str "const { a } = require('a');\n"
                                  "class K { constructor(x) {} get v() { return 1; } }\n"
                                  "function f(a, b) {}\n"
                                  "let g = function (z) {};\n"
                                  "const n = 1;\n"))]
      (is (= ["K" "K.constructor" "K.v" "f" "g"] (mapv :path (:symbols o))))
      (is (= "f(a, b)" (:signature (nth (:symbols o) 3)))))))

(def sql-src
  (str "-- Orders placed.\n"
       "-- One row per order.\n"
       "CREATE TABLE public.orders (\n"
       "  id integer PRIMARY KEY,\n"
       "  total numeric NOT NULL\n"
       ");\n"
       "\n"
       "CREATE VIEW big_orders AS SELECT * FROM orders WHERE total > 10;\n"
       "\n"
       "CREATE INDEX idx_total ON orders (total);\n"))

(deftest sql-tables-columns-views-indexes
  (with-pod "sql" "sql"
    (let [o (ca/code-outline g/sql sql-src)
          by (into {} (map (juxt :path identity)) (:symbols o))]
      (is (= ["public.orders" "public.orders.id" "public.orders.total" "big_orders" "idx_total"]
             (mapv :path (:symbols o))))
      (is (= [:table :column :column :view :index] (mapv :kind (:symbols o))))
      (is (= "Orders placed.\nOne row per order." (:docstring (by "public.orders")))))))

(defn- props
  "Propositions of a declaration file anchoring each of `ats`."
  [& ats]
  (:propositions
   (declare/read-declarations
    (str "(ns t.d)\n(relation anchors \"A is in B.\")\n"
         (apply str (map-indexed (fn [i at] (str "(anchors x" i " " at ")\n")) ats)))
    "d.clj")))

(defn- m [path text] (fn [p] (when (= p path) text)))

(deftest the-uniform-selector-anchors-through-the-kernel
  (testing "the selector is one key, :symbol or :docstring, with a non-blank path"
    (is (= {:key :symbol :path "Foo.m"} (ca/selector {:symbol "Foo.m"})))
    (doseq [bad [{} {:symbol ""} {:symbol 1} {:symbol "a" :docstring "a"} {:defn "a"}]]
      (is (nil? (ca/selector bad)) (pr-str bad))))
  (testing "translate reads it on every code extension, and bad forms are declare/bad-locator"
    (doseq [p ["a.py" "a.ts" "a.tsx" "a.js" "a.sql"]]
      (is (= :definition (:kind (da/translate {:file "d.clj" :line 1} {:path p :locator [{:symbol "X"}]}
                                              {:languages languages/default}))) p))
    (is (= :docstring (:kind (da/translate {:file "d.clj" :line 1} {:path "a.py" :locator [{:docstring "X"}]}
                                           {:languages languages/default}))))
    (doseq [loc [[{:symbol ""}] [{:symbol "x"} nil] [1]]]
      (is (= :declare/bad-locator
             (try (da/translate {:file "d.clj" :line 3} {:path "a.py" :locator loc} {:languages languages/default}) :returned
                  (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))
          (pr-str loc))))
  (with-pod "states" "python"
    (let [sel "(at \"src/a.py\" {:symbol \"Foo.m\"})"
          rows (fn [now then changed]
                 (first (da/states host/host (props sel)
                                   {:languages languages/default :read-now now :read-then then :changed changed})))
          r (rows (m "src/a.py" py) nil nil)]
      (is (= [:definition :resolved] ((juxt :kind :status) r)))
      (is (= [10 14] (:lines r)))
      (testing "moving the method keeps it anchored; editing it is mutated"
        (let [moved (str "# new line\n" py)
              edited (clojure.string/replace py "return a" "return 2")]
          (is (= :anchored (:status (rows (m "src/a.py" moved) (m "src/a.py" py) #{"src/a.py"}))))
          (is (= :mutated (:status (rows (m "src/a.py" edited) (m "src/a.py" py) #{"src/a.py"}))))))
      (testing "a repeated path is ambiguous"
        (let [r (first (da/states host/host (props "(at \"src/a.py\" {:symbol \"dup\"})")
                                  {:languages languages/default :read-now (m "src/a.py" py)}))]
          (is (= :ambiguous (:status r))))))))

(deftest doc-of-and-ast-compact-expose-code
  (with-pod "doc-of" "python"
    (let [d (reading/doc-of "src/a.py" py)]
      (is (= :python (get-in d [:code :language])))
      (is (= "Foo.m" (get-in d [:code :symbols 1 :path])))
      (is (vector? (get-in d [:code :commands]))))
    (is (= :python (:format (ast-compact/infer-structure host/host "src/a.py" py))))
    (is (= [:import :import :class :function :function :function]
           (remove #{:comment :form} (map :kind (:nodes (ast-compact/compact-ast host/host "src/a.py" (subs py 17) {:min-run 99}))))))))
