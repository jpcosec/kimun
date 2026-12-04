(ns kimun.ops.addresses-test
  "Tests for the addresses of sldb's grammar in the SDK (`resolve-reference`
   over `st/…` and `se/…`, the `st`/`se` reservation of the gate) and for the
   graph-analysis and text-link operations the SDK exposes
   (SLDB_1/sala/2026-12-02-migracion-kimun/como-funciona.md §4 points 11-12)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.default :as host]
            [kimun.lib.declare.declare :as declare]
            [kimun.ops.sdk :as sdk]))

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

(def ^:private resolve-ref #(sdk/resolve-reference sample-db {} %))

(deftest structural-addresses-resolve-against-projections-and-the-graph
  (testing "a model is a def-projection of that name"
    (is (= {:ref "st/TaskDoc" :kind :struct :label "st/TaskDoc" :origin :own :exists true
            :views ["graph"] :projection "TaskDoc" :class "desk/Task"}
           (resolve-ref "st/TaskDoc")))
    (is (= "st/TaskDoc" (:ref (resolve-ref "kimun:st/TaskDoc"))) "the local store drops its prefix"))
  (testing "a schema field is a field of the projection, by its key"
    (is (= "desk/status" (:relation (resolve-ref "st/TaskDoc/@status"))))
    (is (= :ref/unknown (err-type #(resolve-ref "st/TaskDoc/@nope")))))
  (testing "below the model, an address exists when the graph names it"
    (is (true? (:exists (resolve-ref "st/TaskDoc/t1"))))
    (is (= :ref/unknown (err-type #(resolve-ref "st/TaskDoc/t9"))))
    (is (= :ref/unknown (err-type #(resolve-ref "st/Missing")))))
  (testing "a linked store is external and is not resolved here (K7)"
    (is (= {:ref "desk:st/TaskDoc" :kind :struct :label "desk:st/TaskDoc" :origin :external
            :store "desk" :iri "urn:kimun:store:desk:st/TaskDoc" :exists false :views ["graph"]}
           (resolve-ref "desk:st/TaskDoc")))
    (is (= :ref/unknown-namespace (err-type #(resolve-ref "nowhere:st/TaskDoc"))))))

(deftest a-semantic-address-resolves-to-the-structural-addresses-under-it
  (testing "dotted hierarchy, skos:broader and skos:exactMatch, transitively"
    (is (= {:addresses ["st/NoteDoc/n1" "st/TaskDoc/t1" "st/TaskDoc/t2"]
            :unaddressed ["Lonely"]}
           (select-keys (resolve-ref "se/UI.view") [:addresses :unaddressed]))))
  (testing "a narrower tag gets only what is under it"
    (is (= ["st/TaskDoc/t1"] (:addresses (resolve-ref "se/UI.view.dashboard"))))
    (is (= (:addresses (resolve-ref "se/UI.view")) (:addresses (resolve-ref "se/UI")))
        "UI.view is the dotted child of UI, so everything under it is under UI"))
  (testing "a tag the graph never names is unknown"
    (is (= :ref/unknown (err-type #(resolve-ref "se/Nothing.here"))))))

(deftest st-and-se-are-reserved-store-namespaces
  (doseq [p ["st" "se"]]
    (is (= :declare/reserved-namespace
           (err-type #(declare/read-declarations
                       (str "(ns bad.r)\n(store-namespace " p " {:iri \"urn:x:\"})\n") "bad.clj")))
        p)))

(defn- sample-project []
  (let [dir (fs/create-temp-dir {:prefix "kimun-addresses-"})]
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
        (is (every? catalog ["graph-path" "graph-order" "graph-components" "graph-similar"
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
