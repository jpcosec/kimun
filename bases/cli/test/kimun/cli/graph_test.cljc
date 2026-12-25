(ns kimun.cli.graph-test
  "`kimun graph data` and `kimun graph cycles` (decision: the node/link graph
   `GET /api/graph` serves, now reachable from the CLI)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(defn- project
  "A project whose `kimun/` declares three propositions: two share `knows`, and
   `isa` closes a cycle (a -> b -> a)."
  []
  (let [dir (ktu/temp-dir "kimun-graph-cli-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p)\n"
               "(relation isa \"d\")\n"
               "(relation knows \"d\")\n"
               "(isa a b)\n"
               "(isa b a)\n"
               "(knows a c)\n"))
    dir))

(deftest graph-data-is-the-propositions-node-link
  (let [dir (project)
        e (run-cli dir "graph" "data" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "graph data" (:command e)))
    (is (nil? (:store e)))
    (let [{:keys [nodes edges stats]} (:data e)]
      (is (= 3 (:nodes stats)) "a, b and c")
      (is (= 3 (:edges stats)))
      (is (every? #(and (contains? % :id) (contains? % :kind)) nodes))
      (is (every? #(and (contains? % :id) (contains? % :source) (contains? % :target)
                        (contains? % :relation))
                  edges))
      (is (= #{"p/isa" "p/knows"} (set (map :relation edges)))))))

(deftest graph-data-filters-by-relation-and-kind-with-a-limit
  (let [dir (project)]
    (testing "--relation keeps only that relation, as its context writes it"
      (let [e (run-cli dir "graph" "data" "--relation" "p/knows" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["p/knows"] (mapv :relation (get-in e [:data :edges]))))
        (is (= 2 (get-in e [:data :stats :returned-nodes]))))
      (testing "the bare name is that relation when only one context declares it"
        (let [e (run-cli dir "graph" "data" "--relation" "knows" "--format" "json")]
          (is (= ["p/knows"] (mapv :relation (get-in e [:data :edges])))))))
    (testing "--kind keeps only the edges that touch that node kind"
      (let [e (run-cli dir "graph" "data" "--kind" "term" "--limit" "1" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 1 (get-in e [:data :stats :returned-edges])))))
    (testing "an invalid --limit is cli/usage with exit 6"
      (let [e (run-cli dir "graph" "data" "--limit" "0" "--format" "json")]
        (is (false? (:ok e)))
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e)))))))

(deftest graph-cycles-finds-the-declared-cycle
  (let [dir (project)
        e (run-cli dir "graph" "cycles" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "graph cycles" (:command e)))
    (is (= [["a" "b"]] (:data e)) "the isa cycle a -> b -> a is reported as its node path"))
  (testing "the subcommand list is declared"
    (let [e (run-cli (project) "graph" "nope" "--format" "json")]
      (is (= "cli/usage" (get-in e [:error :type])))
      (is (= ["components" "cycles" "data" "descendants" "edges-from" "edges-to" "export" "find" "neighbors" "node" "order" "parent" "path" "roots" "similar"]
             (get-in e [:error :data :known]))))))

(deftest graph-edges-and-neighbors-answer-what-a-consumer-asks-of-a-snapshot
  ;; The traversal helpers sldb exposed over a GraphSnapshot (`edges_from`, `edges_to`,
  ;; `sources`, `targets`, `neighbors_via`, `children`, `descendants`): the same answers,
  ;; read from the project's propositions.
  (let [dir (project)]
    (testing "edges-from: the propositions whose subject is the node"
      (let [e (run-cli dir "graph" "edges-from" "a" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 2 (get-in e [:data :count])) "isa a b and knows a c")
        (is (= #{"b" "c"} (set (map :node (get-in e [:data :edges])))))
        (is (= #{["isa" "p/isa"] ["knows" "p/knows"]}
               (set (map (juxt #(last (clojure.string/split (:relation %) #"/")) :relation)
                         (get-in e [:data :edges])))))))
    (testing "edges-to: the propositions whose object is the node"
      (let [e (run-cli dir "graph" "edges-to" "a" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 1 (get-in e [:data :count])) "isa b a")
        (is (= ["b"] (mapv :node (get-in e [:data :edges]))))))
    (testing "node: the node with what leaves it and what reaches it"
      (let [e (run-cli dir "graph" "node" "a" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "a" (get-in e [:data :node :id])))
        (is (= 2 (count (get-in e [:data :out]))))
        (is (= 1 (count (get-in e [:data :in])))))
      (testing "an unknown node is graph/missing with exit 1"
        (let [e (run-cli dir "graph" "node" "zzz" "--format" "json")]
          (is (false? (:ok e)))
          (is (= "graph/missing" (get-in e [:error :type])))
          (is (= 1 (:exit e))))))
    (testing "neighbors: both directions, and the relation filters them"
      (let [all (run-cli dir "graph" "neighbors" "a" "--format" "json")
            one (run-cli dir "graph" "neighbors" "a" "--relation" "p/knows" "--format" "json")]
        (is (= 3 (get-in all [:data :count])) "b twice (in and out) and c")
        (is (= ["c"] (mapv :node (get-in one [:data :neighbors]))))
        (is (= ["out"] (mapv :direction (get-in one [:data :neighbors]))))))
    (testing "descendants: the transitive closure of one relation, walks a cycle once"
      (let [e (run-cli dir "graph" "descendants" "a" "--relation" "p/isa" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["b"] (get-in e [:data :descendants])))
        (is (= 1 (get-in e [:data :count]))))
      (testing "without --relation it is cli/usage"
        (let [e (run-cli dir "graph" "descendants" "a" "--format" "json")]
          (is (= "cli/usage" (get-in e [:error :type])))
          (is (= 6 (:exit e))))))))

(deftest graph-find-looks-for-a-node-by-its-text
  (let [dir (project)]
    (testing "an exact and a case-insensitive match, best first"
      (let [e (run-cli dir "graph" "find" "A" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "A" (get-in e [:data :query])) "the query comes back as it was asked")
        (is (= ["a"] (mapv :id (get-in e [:data :nodes]))))))
    (testing "a query no node holds answers no nodes, not an error"
      (let [e (run-cli dir "graph" "find" "zzz" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (zero? (get-in e [:data :count])))
        (is (= [] (get-in e [:data :nodes])))))
    (testing "--kind filters, --limit caps, and both compose"
      (let [e (run-cli dir "graph" "find" "a" "--kind" "term" "--limit" "1" "--format" "json")]
        (is (= 1 (get-in e [:data :count])))
        (is (= ["term"] (mapv :kind (get-in e [:data :nodes])))))
      (let [e (run-cli dir "graph" "find" "a" "--kind" "anchor" "--format" "json")]
        (is (zero? (get-in e [:data :count])) "the fixture declares no anchor")))
    (testing "no text is cli/usage"
      (let [e (run-cli dir "graph" "find" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e)))))))

(deftest graph-parent-walks-one-step-backwards
  (let [dir (project)]
    (testing "the nodes that reach the node in one step over the relation"
      (let [e (run-cli dir "graph" "parent" "b" "--relation" "p/isa" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "b" (get-in e [:data :node])))
        (is (= ["a"] (mapv :node (get-in e [:data :parents]))))
        (is (= 1 (get-in e [:data :count])))))
    (testing "a node nobody reaches over that relation has no parent"
      (let [e (run-cli dir "graph" "parent" "a" "--relation" "p/knows" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (zero? (get-in e [:data :count])))))
    (testing "without --relation it is cli/usage"
      (let [e (run-cli dir "graph" "parent" "b" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e)))))))

(deftest graph-roots-are-the-tops-of-a-relation
  ;; `roots` needs a rule, and this is it: nodes that reach another node over the relation and
  ;; that no other node reaches over it. Outside the relation, nothing.
  (let [dir (ktu/temp-dir "kimun-graph-roots-")
        _ (fs/create-dirs (fs/path dir "kimun"))
        _ (spit (str (fs/path dir "kimun" "p.clj"))
                (str "(ns p)\n(relation isa \"d\")\n(relation knows \"d\")\n"
                     "(isa b a)\n(isa c a)\n(knows x y)\n"))
        ok (run-cli dir "graph" "roots" "--relation" "p/isa" "--format" "json")
        no-rel (run-cli dir "graph" "roots" "--format" "json")
        arg (run-cli dir "graph" "roots" "x" "--relation" "p/isa" "--format" "json")]
    (is (true? (:ok ok)) (pr-str ok))
    (is (= ["b" "c"] (get-in ok [:data :roots]))
        "b and c reach a; nobody reaches them over isa, and x/y are outside isa")
    (is (= 2 (get-in ok [:data :count])))
    (is (= "cli/usage" (get-in no-rel [:error :type])) "the relation is required")
    (is (= 6 (:exit no-rel)))
    (is (= "cli/usage" (get-in arg [:error :type])) "roots takes no positional argument")
    (is (= 6 (:exit arg))))
  (let [cycle (ktu/temp-dir "kimun-graph-cycle-")
        _ (fs/create-dirs (fs/path cycle "kimun"))
        _ (spit (str (fs/path cycle "kimun" "p.clj"))
                (str "(ns q)\n(relation isa \"d\")\n(relation knows \"d\")\n"
                     "(isa a b)\n(isa b a)\n(isa zz ww)\n(knows x y)\n"))
        e (run-cli cycle "graph" "roots" "--relation" "q/isa" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= ["zz"] (get-in e [:data :roots]))
        "a<->b is a closed cycle with no entrance; ww is reached by zz; x/y are outside isa")))

(deftest extra-positional-arguments-are-usage-errors
  ;; A command that takes one node ID and gets two must say so, not ignore the second one
  ;; (2026-12-13: `graph edges-from a b` and `graph find x y` answered as if nothing happened).
  (let [dir (project)]
    (doseq [[argv known] [[["graph" "node" "a" "b"] "exactly one node"]
                          [["graph" "edges-from" "a" "b"] "exactly one node"]
                          [["graph" "edges-to" "a" "b"] "exactly one node"]
                          [["graph" "neighbors" "a" "b"] "exactly one node"]
                          [["graph" "parent" "a" "b" "--relation" "p/isa"] "exactly one node"]
                          [["graph" "descendants" "a" "b" "--relation" "p/isa"] "exactly one node"]
                          [["graph" "find" "a" "b"] "exactly one text"]
                          [["graph" "data" "x"] "takes no positional"]
                          [["graph" "cycles" "x"] "takes no positional"]
                          [["graph" "roots" "x" "--relation" "p/isa"] "takes no positional"]]]
      (let [e (apply run-cli dir (conj argv "--format" "json"))]
        (is (= "cli/usage" (get-in e [:error :type])) (str argv " " (pr-str e)))
        (is (= 6 (:exit e)) (str argv))
        (is (re-find (re-pattern known) (get-in e [:error :message])) (str argv))))))

(deftest graph-export-gives-the-portable-node-link
  ;; The shape a graph UI consumes (lib/analysis/io `to-node-link`), which `18 §1` listed as a gap:
  ;; `graph data` answers with the kernel's `:nodes/:edges`, not with `nodes/links`.
  (let [dir (project)]
    (testing "the whole graph, unfiltered"
      (let [e (run-cli dir "graph" "export" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (true? (get-in e [:data :graph "directed"])))
        (is (= 3 (count (get-in e [:data :nodes]))) "a, b and c")
        (is (= 3 (count (get-in e [:data :links]))))
        (is (every? #(and (get % "id") (get % "type")) (get-in e [:data :nodes]))
            "the node-link keys are strings, as the JSON shape has them")
        (is (every? #(and (get % "source") (get % "target") (get % "relation"))
                        (get-in e [:data :links])))))
    (testing "--relation keeps the links of that relation and the nodes they touch"
      (let [e (run-cli dir "graph" "export" "--relation" "p/knows" "--format" "json")]
        (is (= 1 (count (get-in e [:data :links]))))
        (is (= ["p/knows"] (mapv #(get % "relation") (get-in e [:data :links]))))
        (is (= #{"a" "c"} (set (map #(get % "id") (get-in e [:data :nodes]))))
            "the endpoints of the kept links, and no orphans"))
      (testing "a relation nothing declares is said"
        (let [e (run-cli dir "graph" "export" "--relation" "p/nope" "--format" "json")]
          (is (= "graph/unknown-relation" (get-in e [:error :type])) (pr-str e)))))
    (testing "-o writes the node-link under the project root and answers with the counts"
      (let [e (run-cli dir "graph" "export" "-o" "out/graph.json" "--format" "json")
            f (fs/path dir "out" "graph.json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "out/graph.json" (get-in e [:data :path])))
        (is (fs/regular-file? f))
        (is (re-find #"\"nodes\"" (slurp (str f))))))))

(deftest graph-export-writes-only-inside-the-project
  ;; `-o` is the one file this group writes: it stays under the project root, as every file the
  ;; CLI writes (`authoring/safe-project-path`); before 2026-12-14 it took any path (2026-12-14).
  (let [dir (project)]
    (doseq [out ["../fuera.json" "/tmp/fuera.json" ".git/x.json" ".kimun/x.json" ""]]
      (let [e (run-cli dir "graph" "export" "-o" out "--format" "json")]
        (is (false? (:ok e)) (str out " " (pr-str e)))
        (is (contains? #{"path/forbidden" "cli/usage"} (get-in e [:error :type])) (str out))))
    (testing "a directory is not a file to write, and says so"
      (fs/create-dirs (fs/path dir "adir"))
      (let [e (run-cli dir "graph" "export" "-o" "adir" "--format" "json")]
        (is (false? (:ok e)) (pr-str e))
        (is (= "path/not-a-file" (get-in e [:error :type])))
        (is (not= 70 (:exit e)) "an unexpected failure (70) would hide the mistake")))
    (testing "a relative path under the root is written, and the answer names it relative"
      (let [e (run-cli dir "graph" "export" "-o" "out/g.json" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "out/g.json" (get-in e [:data :path])))
        (is (fs/regular-file? (fs/path dir "out" "g.json")))))))

(deftest graph-path-order-components-and-similar
  (let [dir (project)]
    (testing "path: undirected by default, directed only forward with --directed"
      (let [e (run-cli dir "graph" "path" "a" "c" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= {:from "a" :to "c" :path ["a" "c"] :length 1} (:data e))))
      (let [e (run-cli dir "graph" "path" "c" "a" "--directed" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= {:from "c" :to "a" :path nil :length nil} (:data e))))
      (let [e (run-cli dir "graph" "path" "a" "b" "--relation" "p/isa" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["a" "b"] (get-in e [:data :path]))))
      (is (= "cli/usage" (get-in (run-cli dir "graph" "path" "a" "--format" "json")
                                 [:error :type]))))
    (testing "order: layers over a DAG relation"
      (let [e (run-cli dir "graph" "order" "--relation" "p/knows" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= [["b" "c"] ["a"]] (get-in e [:data :layers]))
            "b and c point at nothing; a points only at c")))
    (testing "components: the knows component and the isolated node"
      (let [e (run-cli dir "graph" "components" "--relation" "p/knows" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= [["a" "c"] ["b"]] (get-in e [:data :components])))
        (is (= ["b"] (get-in e [:data :isolated])))))
    (testing "similar: nodes sharing a target along the relation"
      (let [d (ktu/temp-dir "kimun-graph-similar-")]
        (fs/create-dirs (fs/path d "kimun"))
        (spit (str (fs/path d "kimun" "s.clj"))
              "(ns s)\n(relation tagged \"d\")\n(tagged x t)\n(tagged y t)\n(tagged z u)\n")
        (let [e (run-cli d "graph" "similar" "x" "--relation" "s/tagged" "--format" "json")]
          (is (true? (:ok e)) (pr-str e))
          (is (= {:node "x" :similar [{:id "y" :shared 1}]} (:data e))))))))

(deftest a-node-or-relation-the-graph-does-not-have-is-said
  (let [dir (project)
        err (fn [& argv] (let [e (apply run-cli dir "graph" (concat argv ["--format" "json"]))]
                           [(get-in e [:error :type]) (:exit e) (get-in e [:error :data])]))]
    (testing "a node, with the ones that look like it"
      (doseq [argv [["edges-to" "zz"] ["edges-from" "zz"] ["node" "zz"] ["neighbors" "zz"] ["similar" "zz"]
                    ["descendants" "zz" "--relation" "p/isa"] ["parent" "zz" "--relation" "p/isa"]
                    ["path" "a" "zz"]]]
        (let [[type exit data] (apply err argv)]
          (is (= ["graph/missing" 1 "zz"] [type exit (:node data)]) (pr-str argv)))))
    (testing "a relation without its context resolves when only one has that name"
      (let [e (run-cli dir "graph" "descendants" "a" "--relation" "isa" "--format" "json")]
        (is (= "p/isa" (get-in e [:data :relation])) (pr-str e))
        (is (= ["b"] (get-in e [:data :descendants]))))
      (is (= ["p/knows"] (mapv :relation (get-in (run-cli dir "graph" "data" "--relation" "knows" "--format" "json")
                                                  [:data :edges])))))
    (testing "one that nothing declares is said"
      (doseq [argv [["descendants" "a" "--relation" "nope"] ["roots" "--relation" "nope"]
                    ["data" "--relation" "nope"] ["neighbors" "a" "--relation" "nope"]]]
        (is (= "graph/unknown-relation" (first (apply err argv))) (pr-str argv))))
    (testing "one that two contexts declare lists them"
      (spit (str (fs/path dir "kimun" "q.clj")) "(ns q)\n(relation knows \"d\")\n(knows x y)\n")
      (let [[type exit data] (err "roots" "--relation" "knows")]
        (is (= ["graph/ambiguous" 2] [type exit]))
        (is (= ["p/knows" "q/knows"] (:candidates data)))))
    (testing "a node that exists and has no edges still answers none"
      (let [e (run-cli dir "graph" "edges-from" "c" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 0 (get-in e [:data :count])))))))
