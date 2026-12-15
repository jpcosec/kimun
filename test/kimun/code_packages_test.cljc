(ns kimun.code-packages-test
  "The `code/symbols` package over the generic tree-sitter adapter: its Ring 1
   contract, and the facts its readers emit for a Python file (the content of
   sldb's `PythonSymbolDoc` and `CliCommandDoc`), a TypeScript file and a SQL file."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.declare.interface.declare :as declare]
            [kimun.declare.interface.reading :as reading]))

(load-file "kimun/packages/code/symbols/test/code/symbols_test.cljc")

(def py
  (str "\"\"\"Tool module.\"\"\"\n"
       "import argparse\n"
       "class Store:\n"
       "    \"\"\"A store.\"\"\"\n"
       "    def init(self, path: str) -> None:\n"
       "        \"\"\"Create it.\"\"\"\n"
       "def cmd_init(args): pass\n"
       "def build():\n"
       "    parser = argparse.ArgumentParser(prog=\"tool\")\n"
       "    sub = parser.add_subparsers()\n"
       "    p = sub.add_parser(\"init\", help=\"Create a store.\")\n"
       "    p.add_argument(\"--force\", action=\"store_true\", help=\"Overwrite.\")\n"
       "    p.set_defaults(func=cmd_init)\n"))

(defn- facts
  "`#{[r a b]}` the package readers emit over `files` (path → text), as strings."
  [files]
  (let [src (slurp "kimun/packages/code/symbols/src/code/symbols.clj")
        rs (declare/read-project host/host [{:file "kimun/code.clj" :text src}])
        out (reading/run (declare/readers rs) (keys files) {:read-now files})
        node (fn [n] (cond (:term n) (:term n)
                           (:anchor n) (into [(get-in n [:anchor :path])] (get-in n [:anchor :locator]))
                           :else (:value n n)))]
    (is (empty? (:errors out)) (pr-str (:errors out)))
    (set (map (fn [p] [(:r p) (node (:a p)) (node (:b p))]) (:emitted out)))))

(deftest python-symbols-and-commands
  (if-not (ts/available?)
    (println "SKIPPED (no tree-sitter pod): python-symbols-and-commands")
    (let [f (facts {"src/tool.py" py})
          has? (fn [r a b] (contains? f [r a b]))]
      (testing "module: class, language, docstring, imports"
        (is (has? "vocab.rdf/type" ["src/tool.py"] "code.symbols/Module"))
        (is (has? "code.symbols/language" ["src/tool.py"] "python"))
        (is (has? "vocab.dcterms/description" ["src/tool.py"] "Tool module."))
        (is (has? "vocab.dcterms/requires" ["src/tool.py"] "argparse")))
      (testing "symbols are their anchors, with kind, qualified name, container, signature, docstring"
        (let [m ["src/tool.py" {:symbol "Store.init"}]]
          (is (has? "vocab.rdf/type" m "code.symbols/Method"))
          (is (has? "vocab.dcterms/identifier" m "Store.init"))
          (is (has? "vocab.dcterms/isPartOf" m ["src/tool.py" {:symbol "Store"}]))
          (is (has? "code.symbols/signature" m "init(self, path: str) -> None"))
          (is (has? "vocab.dcterms/description" m "Create it."))
          (is (has? "vocab.dcterms/isPartOf" ["src/tool.py" {:symbol "Store"}] ["src/tool.py"]))))
      (testing "commands: path, synopsis, handler anchored, arguments"
        (is (has? "vocab.rdf/type" "cmd-tool-init" "code.symbols/Command"))
        (is (has? "vocab.dcterms/identifier" "cmd-tool-init" "init"))
        (is (has? "vocab.dcterms/description" "cmd-tool-init" "Create a store."))
        (is (has? "code.symbols/handled-by" "cmd-tool-init" ["src/tool.py" {:symbol "cmd_init"}]))
        (is (has? "code.symbols/has-argument" "cmd-tool-init" "cmd-tool-init--force"))
        (is (has? "code.symbols/action" "cmd-tool-init--force" "store_true"))
        (is (has? "vocab.dcterms/description" "cmd-tool-init--force" "Overwrite."))))))

(deftest typescript-and-sql-symbols
  (if-not (and (ts/available?) (try (ts/parse-lang "" "sql") true (catch Exception _ false)))
    (println "SKIPPED (no tree-sitter pod with sql/typescript): typescript-and-sql-symbols")
    (let [f (facts {"web/a.ts" "/** Greets. */\nexport function hi(n: string): string { return n; }\n"
                    "db/s.sql" "-- Orders.\nCREATE TABLE orders (id integer);\n"})]
      (is (contains? f ["vocab.rdf/type" ["web/a.ts" {:symbol "hi"}] "code.symbols/Function"]))
      (is (contains? f ["vocab.dcterms/description" ["web/a.ts" {:symbol "hi"}] "Greets."]))
      (is (contains? f ["vocab.rdf/type" ["db/s.sql" {:symbol "orders.id"}] "code.symbols/Column"]))
      (is (contains? f ["vocab.dcterms/description" ["db/s.sql" {:symbol "orders"}] "Orders."])))))
