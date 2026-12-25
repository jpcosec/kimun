(ns kimun.cli.sdk.graph-test
  "Tests for what the SDK resolves of a term whatever dialect its name is
   written in (a term that names a `def-projection`, the members under a
   concept: `resolve-reference`, `members-under`) and for the graph-analysis
   and text-link operations it exposes
   (SLDB_1/sala/2026-12-02-migracion-kimun/como-funciona.md §4 points 11-12).
   sldb's `st/`/`se/` addresses are plain terms here: their dialect is declared
   by the `sldb/onto` package, not known by kimun."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.interface.ref :as ref]
            [kimun.service.in-process :as main]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.reference.interface.reference :as reference]
            [kimun.typing.interface.members :as members]))

(defn- err-type [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(defn- assert-op [r a b]
  {:op :assert :r r :a {:term a} :b {:term b} :context "demo" :at nil :how :declared :by "test"})

(def ^:private sample-db
  (-> (db/transact (db/empty-db) host/host
                   [{:op :def-store-namespace :prefix "kimun" :iri "urn:kimun:store:kimun:"}
                    {:op :def-store-link :prefix "desk" :iri "urn:kimun:store:desk:"}
                    {:op :def-relation :relation "vocab.skos/broader" :doc "SKOS broader." :kind :object}
                    {:op :def-relation :relation "vocab.skos/exactMatch" :doc "SKOS exactMatch." :kind :object}
                    (assert-op "isa" "st/TaskDoc/t1" "UI.view.dashboard")
                    (assert-op "isa" "st/TaskDoc/t2" "Panel")
                    (assert-op "vocab.skos/broader" "Panel" "UI.view")
                    (assert-op "isa" "st/NoteDoc/n1" "Vista")
                    (assert-op "vocab.skos/exactMatch" "Vista" "UI.view")
                    (assert-op "isa" "Lonely" "UI.view")
                    (assert-op "isa" "st/TaskDoc/t3" "Other")])
      (assoc-in [:projections "TaskDoc"]
                {:name "TaskDoc" :spec {:class 'desk/Task :fields {'desk/status {:key "status"}}}})))

(def ^:private resolve-ref #(reference/resolve-reference sample-db {} %))

(deftest kimun-knows-no-address-dialect
  (testing "an sldb address is a plain term name"
    (is (= {:kind :term :name "st/TaskDoc/t1"} (ref/parse "st/TaskDoc/t1")))
    (is (= {:kind :term :ns "desk" :name "st/TaskDoc"} (ref/parse "desk:st/TaskDoc")))
    (is (= "se/UI.view" (ref/render (ref/parse "se/UI.view"))))))

(deftest a-term-naming-a-projection-resolves-to-it
  (is (= {:ref "TaskDoc" :kind :term :label "TaskDoc" :origin :own :exists true :types []
          :views ["graph"] :projection "TaskDoc" :class "desk/Task"}
         (select-keys (resolve-ref "TaskDoc")
                      [:ref :kind :label :origin :exists :types :views :projection :class])))
  (is (= "TaskDoc" (:projection (resolve-ref "kimun:TaskDoc"))) "the local store drops its prefix")
  (is (= :ref/unknown (err-type #(resolve-ref "Missing")))))

(deftest a-term-of-any-dialect-resolves-against-the-graph
  (is (true? (:exists (resolve-ref "st/TaskDoc/t1"))))
  (is (= :ref/unknown (err-type #(resolve-ref "st/TaskDoc/t9"))))
  (testing "a linked store is external and is not resolved here (K7)"
    (is (= :external (:origin (resolve-ref "desk:st/TaskDoc")))))
  (is (= :ref/unknown-namespace (err-type #(resolve-ref "nowhere:st/TaskDoc")))))

(deftest members-under-a-concept
  (testing "dotted hierarchy, skos:broader and skos:exactMatch, transitively"
    (is (= ["Lonely" "st/NoteDoc/n1" "st/TaskDoc/t1" "st/TaskDoc/t2"]
           (members/members-under sample-db "UI.view")))
    (is (nil? (:members (resolve-ref "UI.view"))) "resolve does not walk the graph for members"))
  (testing "a narrower concept gets only what is under it"
    (is (= ["st/TaskDoc/t1"] (members/members-under sample-db "UI.view.dashboard")))
    (is (= (members/members-under sample-db "UI.view") (members/members-under sample-db "UI"))
        "UI.view is the dotted child of UI, so everything under it is under UI"))
  (testing "a concept the graph never names has no members"
    (is (= [] (members/members-under sample-db "Nothing.here")))
    (is (nil? (:members (resolve-ref "st/TaskDoc/t1"))))))

(defn- sample-project []
  (let [dir (fs/create-temp-dir {:prefix "kimun-graph-ops-"})]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs" "sub"))
    (spit (str (fs/path dir "kimun" "model.clj"))
          (str "(ns demo.model)\n"
               "(relation depends \"A depends on B.\" {:kind :object})\n"
               "(relation tagged \"A carries tag B.\" {:kind :object})\n"
               "(depends A B)\n(depends B C)\n(depends D E)\n"
               "(tagged A T1)\n(tagged A T2)\n(tagged D T1)\n(tagged D T2)\n(tagged E T2)\n"))
    (spit (str (fs/path dir "docs" "guide.md"))
          "# Guide\n\nSee [[notes]], [[notes#Intro]], [[sub/deep.md]] and [[missing-doc]].\n")
    (spit (str (fs/path dir "docs" "notes.md")) "# Notes\n\n## Intro\n\nBack to [[guide]].\n")
    (spit (str (fs/path dir "docs" "sub" "deep.md")) "# Deep\n\n[[nowhere]]\n")
    dir))

(defn- run-eval [dir form]
  (let [e (:envelope (main/run ["eval" "--read-only" "--" form] {} (str dir)))]
    (if (:ok e) (get-in e [:data :value]) (:error e))))

(deftest graph-analysis-is-exposed-in-the-sdk
  (let [dir (sample-project)]
    (try
      (let [path (run-eval dir "(graph-path \"A\" \"C\")")
            directed (run-eval dir "(graph-path \"C\" \"A\" {:directed true :relation \"demo.model/depends\"})")
            order (run-eval dir "(graph-order {:relation \"demo.model/depends\"})")
            comps (run-eval dir "(graph-components {:relation \"demo.model/depends\"})")
            similar (run-eval dir "(graph-similar \"A\" {:relation \"demo.model/tagged\"})")
            catalog (set (map :name (:sdk (run-eval dir "(sdk-catalog)"))))]
        (is (= ["A" "B" "C"] path))
        (is (nil? directed))
        (is (= [["C" "E" "T1" "T2"] ["B" "D"] ["A"]] order)
            "every node of the graph is layered; only the edges are filtered")
        (is (= [["A" "B" "C"] ["D" "E"] ["T1"] ["T2"]] (:components comps)))
        (is (vector? (:isolated comps)))
        (is (= [["D" 2] ["E" 1]] similar))
        (is (= [] (run-eval dir "(members-under \"T1\")")) "tagged is not isa: no members")
        (is (every? catalog ["members-under" "graph-path" "graph-order" "graph-components" "graph-similar"
                             "links-recover" "links-lint"])))
      (finally (fs/delete-tree dir)))))

(deftest text-links-are-exposed-in-the-sdk
  (let [dir (sample-project)]
    (try
      (let [rec (run-eval dir "(links-recover \"docs/guide.md\")")
            by-target (into {} (map (juxt :target identity)) (:links rec))
            lint (run-eval dir "(links-lint)")
            lint-sub (run-eval dir "(links-lint \"docs/sub/*.md\")")]
        (is (= "guide" (:root rec)))
        (is (= {:resolved true :path "docs/notes.md" :source :store}
               (select-keys (by-target "notes") [:resolved :path :source])))
        (is (= "docs/notes.md" (:path (by-target "notes#Intro"))))
        (is (= {:resolved true :path "docs/sub/deep.md" :source :path}
               (select-keys (by-target "sub/deep.md") [:resolved :path :source])))
        (is (= ["missing-doc"] (:unresolved rec)))
        (is (= #{["docs/guide.md" "missing-doc"] ["docs/sub/deep.md" "nowhere"]}
               (set (map (juxt :doc :target) (:problems lint)))))
        (is (= 2 (:count lint)))
        (is (every? #(= "links/unresolved" (:kind %)) (:problems lint)))
        (is (= [{:doc "docs/sub/deep.md" :kind "links/unresolved" :target "nowhere" :reason "missing"}]
               (:problems lint-sub)))
        (is (some? (:type (run-eval dir "(links-recover \"../outside.md\")")))))
      (finally (fs/delete-tree dir)))))

(deftest a-filter-with-no-match-answers-no-nodes
  ;; `graph-data` used to answer every node with no edges when `--relation` matched nothing
  ;; (2026-12-14: `graph export` was fixed first; `graph data` kept the orphans).
  (let [dir (sample-project)]
    (try
      (let [none (run-eval dir "(graph-data {:relation \"demo.model/nope\"})")
            dep (run-eval dir "(graph-data {:relation \"demo.model/depends\"})")
            all (run-eval dir "(graph-data)")]
        (is (empty? (:nodes none)) (pr-str none))
        (is (empty? (:edges none)))
        (is (= ["A" "B" "C" "D" "E"] (mapv :id (:nodes dep)))
            "the endpoints of the kept edges")
        (is (= 3 (count (:edges dep))))
        (is (every? some? (map :id (:nodes all))) "unfiltered keeps its nodes"))
      (finally (fs/delete-tree dir)))))
