(ns kimun.graph.db-test
  "Unit tests for `kimun.kernel.graph.types` and `kimun.kernel.graph.db`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.graph.db :as db]
            [kimun.graph.hierarchy :as hierarchy]
            [kimun.graph.types :as types]
            [kimun.graph-model.interface :as graph-db]))

(def h host/host)

(deftest node-kinds-and-dotted-taxonomy
  (testing "node-kind recognizes all 7 tagged/scalar/collection kinds and :unknown"
    (is (= #{:term :anchor :files :generated :proposition :literal :collection} types/node-kinds))
    (is (= :term (types/node-kind {:term "UI.view"})))
    (is (= :anchor (types/node-kind {:anchor {:path "a.md" :locator []}})))
    (is (= :files (types/node-kind {:files "src/**/*.clj"})))
    (is (= :generated (types/node-kind {:generated {:path "docs/out.md"}})))
    (is (= :proposition (types/node-kind {:proposition "abc123"})))
    (is (= :collection (types/node-kind [])))
    (is (= :collection (types/node-kind [{:term "A"} "lit"])))
    (is (= :literal (types/node-kind "text")))
    (is (= :literal (types/node-kind 42)))
    (is (= :literal (types/node-kind :kw)))
    (is (= :literal (types/node-kind true)))
    (is (= :unknown (types/node-kind nil)))
    (is (= :unknown (types/node-kind [nil])))
    (is (= :unknown (types/node-kind {:other 1})))
    (is (= :unknown (types/node-kind 'bare-symbol))))
  (testing "hierarchy ancestors and descends? over empty and declared index"
    (is (= ["UI.view" "UI"] (hierarchy/ancestors hierarchy/empty-index "UI.view.dashboard")))
    (is (= [] (hierarchy/ancestors hierarchy/empty-index "dash")))
    (is (= [] (hierarchy/ancestors hierarchy/empty-index "a..b")))
    (is (= [] (hierarchy/ancestors hierarchy/empty-index ".a")))
    (is (= [] (hierarchy/ancestors hierarchy/empty-index "a.")))
    (is (= [] (hierarchy/ancestors hierarchy/empty-index nil)))
    (is (true? (hierarchy/descends? hierarchy/empty-index "UI.view" false "UI.view.dashboard")))
    (is (true? (hierarchy/descends? hierarchy/empty-index "UI.view" true "UI.view")))
    (is (false? (hierarchy/descends? hierarchy/empty-index "UI.view" true "UI.view.dashboard")))
    (is (false? (hierarchy/descends? hierarchy/empty-index "UI.vi" false "UI.view")))))

(deftest schema-validators-accept-valid-and-reject-invalid
  (testing "valid-type-def?"
    (is (= {:ok? true :error nil} (types/valid-type-def? {:kind :markdown :required-keys ["id"] :sections ["Goal"] :min-length 1 :max-length 100 :non-blank? true :pattern "^task-"})))
    (is (false? (:ok? (types/valid-type-def? "not-a-map"))))
    (is (false? (:ok? (types/valid-type-def? {:kind "bad"}))))
    (is (false? (:ok? (types/valid-type-def? {:min-length -1}))))
    (is (false? (:ok? (types/valid-type-def? {:min-length 10 :max-length 5}))))
    (is (false? (:ok? (types/valid-type-def? {:pattern "["})))))
  (testing "valid-plugin-def? and valid-command-def?"
    (is (= {:ok? true :error nil} (types/valid-plugin-def? {:doc "Stores plugin" :version "1.0"})))
    (is (false? (:ok? (types/valid-plugin-def? nil))))
    (is (false? (:ok? (types/valid-plugin-def? {:doc "   "}))))
    (is (= {:ok? true :error nil} (types/valid-command-def? {:doc "Inspect" :read-only true :handler (fn [_] :ok)})))
    (is (false? (:ok? (types/valid-command-def? {:handler :not-a-fn}))))
    (is (false? (:ok? (types/valid-command-def? {:doc ""}))))))

(deftest transact-relations-propositions-and-canonical-dedupe
  (let [d1 (db/transact (db/empty-db) h
                        [{:op :def-relation :relation "isa" :doc "A is B" :context "proyecto.decisiones" :at {:file "d.clj" :line 2}}
                         {:op :assert :r "proyecto.decisiones/isa"
                          :a {:files "src/ui/**/*.py"}
                          :b 'UI.component
                          :context "proyecto.decisiones"
                          :at {:file "d.clj" :line 6}}
                         {:op :assert :r "proyecto.decisiones/isa"
                          :a {:files "src/ui/**/*.py"}
                          :b {:term "UI.component"}
                          :context "proyecto.decisiones"
                          :at {:file "d.clj" :line 9}}])
        p (first (:propositions d1))
        expected-id (canon/digest h {:r "proyecto.decisiones/isa"
                                     :a {:files "src/ui/**/*.py"}
                                     :b {:term "UI.component"}
                                     :context "proyecto.decisiones"})]
    (is (= 1 (count (:propositions d1))))
    (is (= expected-id (:id p)))
    (is (= "44d0eb639f107ca71587f6a896dbb4973003721f9b67743a83ccf50e5064bbce" (:id p)))
    (is (= {:file "d.clj" :line 6} (:at p)))
    (is (= [{:file "d.clj" :line 9 :how :declared :by nil}] (:also-at p)))
    (is (= {:doc "A is B" :relation "proyecto.decisiones/isa" :name "isa" :context "proyecto.decisiones" :kind :property :at {:file "d.clj" :line 2} :how :declared :by nil}
           (get (db/relations d1) "proyecto.decisiones/isa")))
    (testing "same doc is idempotent, different doc raises :db/relation-redefined"
      (is (= d1 (db/transact d1 h [{:op :def-relation :relation "isa" :doc "A is B" :context "proyecto.decisiones"}])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"already defined"
                            (db/transact d1 h [{:op :def-relation :relation "isa" :doc "other" :context "proyecto.decisiones"}]))))
    (testing "invalid ops and non-canonical nodes raise :db/*"
      (is (thrown? clojure.lang.ExceptionInfo (db/transact d1 h [{:op :nope}])))
      (is (thrown? clojure.lang.ExceptionInfo (db/transact d1 h [{:op :assert :r "isa" :a 1.5 :b 'X}]))))))

(deftest every-proposition-says-how-it-is-known-and-by-whom
  ;; docs/v2/principios.md, principle 6
  (let [rdef {:op :def-relation :relation "r" :doc "R"}
        d (db/transact (db/empty-db) h
                       [rdef
                        {:op :assert :r "r" :a 'A :b 'B :at {:file "k.clj" :line 2} :by "jp"}
                        {:op :assert :r "r" :a 'A :b 'B :at {:file "k.clj" :line 7}
                         :how :observed :by "reading kimun/k.clj:5"}
                        {:op :bind-type :target 'A :type "T" :at {:file "k.clj" :line 3} :by "ana"}])
        [p isa] (:propositions d)]
    (is (= [:declared "jp"] ((juxt :how :by) p)) "an op without :how is declared")
    (is (= [{:file "k.clj" :line 7 :how :observed :by "reading kimun/k.clj:5"}] (:also-at p)))
    (is (= [:declared "ana"] ((juxt :how :by) isa)) "type-of asserts its isa with the binding's author")
    (is (= "ana" (:by (first (db/typed-nodes d)))))
    (is (= [:declared "jp"] ((juxt :how :by) (get-in (db/about d {:proposition (:id p)}) [:proposition-record]))))
    (is (= :proposed (:how (first (:propositions (db/transact (db/empty-db) h [rdef {:op :assert :r "r" :a 'A :b 'B :how :proposed}]))))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #":how must be one of"
                          (db/transact (db/empty-db) h [rdef {:op :assert :r "r" :a 'A :b 'B :how :guessed}])))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #":by must be a string"
                          (db/transact (db/empty-db) h [rdef {:op :assert :r "r" :a 'A :b 'B :by :jp}])))))

(deftest types-bindings-plugins-and-commands
  (let [d (-> (db/empty-db)
              (db/transact h
                           [{:op :def-type :name "UI.view" :spec {:kind :markdown :sections ["Layout"]} :context "ui"}
                            {:op :def-type :name "Doc.spec" :spec {:kind :markdown :required-keys ["id"]} :context "docs"}
                            {:op :bind-type :target 'dashboard :type "UI.view.dashboard" :context "ui" :at {:file "ui.clj" :line 4}}
                            {:op :bind-type :target {:anchor {:path "docs/spec.md" :locator [["Goal"]]}} :type "Doc.spec" :context "docs" :at {:file "d.clj" :line 5}}
                            {:op :def-plugin :name "stores" :spec {:doc "Store commands"} :context "core"}
                            {:op :def-command :plugin "stores" :name "check" :spec {:doc "Check store" :handler (fn [_] :ok)} :context "core"}]))]
    (is (= {:relations 0 :propositions 2 :types 2 :type-bindings 2 :plugins 1 :commands 1}
           (db/summary d)))
    (is (contains? (db/types d) "UI.view"))
    (is (contains? (db/plugins d) "stores"))
    (is (= ["stores/check"] (keys (db/commands d "stores"))))
    (is (nil? (get-in (db/commands d) ["stores/check" :spec :handler])) "handlers are stripped from pure DB EDN")
    (testing "bind-type also asserts isa propositions"
      (is (= 2 (count (db/q d {:r "isa"}))))
      (is (= [{:term "dashboard"}] (mapv :a (db/q d {:r "isa" :b "UI.view"})))))
    (testing "typed-nodes filters by dotted type hierarchy and node kind"
      (is (= 1 (count (db/typed-nodes d {:type "UI.view"}))))
      (is (= 1 (count (db/typed-nodes d {:type "UI"}))))
      (is (= 0 (count (db/typed-nodes d {:type "UI.vi"}))))
      (is (= 1 (count (db/typed-nodes d {:kind :anchor}))))
      (is (= 1 (count (db/typed-nodes d {:kind :term})))))))

(deftest a-node-carries-several-classes-one-per-isa-proposition
  ;; docs/v2/05-estado.md, decision 51: a node carries several classes, one per axis; a class a
  ;; reader asserts with (isa X C) is a binding as much as one the REPL's (type …) records
  (let [d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "app/isa" :doc "A es de la clase B." :context "app"}
                        {:op :assert :r "app/isa" :a 'nota-1 :b {:term "Task"} :context "app"
                         :how :observed :by "reading kimun/app.clj:13"}
                        {:op :assert :r "app/isa" :a 'nota-1 :b {:term "Doc"} :context "app"
                         :how :observed :by "reading kimun/app.clj:14"}
                        {:op :bind-type :target 'tarea-1 :type "Task" :context "app"}])
        of (fn [target] (filter #(= (:target %) target) (db/typed-nodes d)))]
    (is (= #{"Task" "Doc"} (into #{} (map :type) (of {:term "nota-1"}))))
    (is (= "reading kimun/app.clj:13" (:by (first (filter #(= (:type %) "Task") (of {:term "nota-1"}))))))
    (testing "a recorded binding wins over the isa it also asserts: one entry per [target type]"
      (is (= 1 (count (of {:term "tarea-1"})))))
    (testing "the graph view shows both classes on the node"
      (is (= ["Doc" "Task"] (get-in (graph-db/db->graph d) [:nodes "nota-1" :facets :types]))))
    (testing "typed-nodes filters by class: one entry per node and class"
      (is (= 2 (count (db/typed-nodes d {:type "Task"}))))   ; the bound one and the asserted one
      (is (= 1 (count (db/typed-nodes d {:type "Doc"})))))))

(deftest queries-terms-about-proposition-about-path-and-q
  (let [d0 (db/transact (db/empty-db) h
                        [{:op :def-relation :relation "zork" :doc "Zork."}
                         {:op :def-relation :relation "blip" :doc "Blip." :context "qux"}
                         {:op :def-relation :relation "wug" :doc "Wug."}
                         {:op :def-relation :relation "meta" :doc "Meta."}
                         {:op :assert :r "zork" :a 'dash :b 'UI.view.dashboard :context "c" :at {:file "a.clj" :line 1}}
                         {:op :assert :r "qux/blip" :a 'UI.view :b 'dash :context "c" :at {:file "a.clj" :line 2}}
                         {:op :assert :r "zork" :a {:files "src/ui/**/*.py"} :b 'UI.component :context "c" :at {:file "a.clj" :line 3}}
                         {:op :assert :r "zork" :a 'doc :b {:anchor {:path "docs/spec.md" :locator [["Spec"]]}} :context "c" :at {:file "a.clj" :line 4}}
                         {:op :assert :r "zork" :a {:generated {:path "out/index.md"}} :b 'Index :context "c" :at {:file "a.clj" :line 5}}])
        p1 (first (:propositions d0))
        d1 (db/transact d0 h
                        [{:op :assert :r "wug" :a {:proposition (:id p1)} :b 'owner :context "c" :at {:file "a.clj" :line 6}}])
        p4 (last (:propositions d1))
        d2 (db/transact d1 h
                        [{:op :assert :r "meta" :a 'reviewer :b {:proposition (:id p4)} :context "c" :at {:file "a.clj" :line 7}}])]
    (testing "terms matches propositions/terms shape"
      (let [by (into {} (map (juxt :term identity)) (db/terms d2))]
        (is (= {:count 1 :implicit false :ancestors ["UI.view" "UI"]}
               (select-keys (by "UI.view.dashboard") [:count :implicit :ancestors])))
        (is (= {:count 0 :implicit true :ancestors []}
               (select-keys (by "UI") [:count :implicit :ancestors])))))
    (testing "about term query with dotted hierarchy and 1-level proposition references"
      (let [r (db/about d2 "UI.view")]
        (is (= "UI.view" (:term r)))
        (is (false? (:exact r)))
        (is (= 1 (:levels r)))
        (is (= 3 (count (:results r))))
        (is (= [:term :term :proposition] (mapv :via (:results r)))))
      (is (= 1 (count (:results (db/about d2 "UI.view" {:exact true}))))))
    (testing "about proposition ID query via map, option, and :kind :proposition"
      (let [r1 (db/about d2 {:proposition (:id p1)})
            r2 (db/about d2 nil {:proposition (:id p1)})
            r3 (db/about d2 (:id p1) {:kind :proposition})
            r-missing (db/about d2 {:proposition "nonexistent"})]
        (is (= (:id p1) (:proposition r1)))
        (is (= p1 (:proposition-record r1)))
        (is (= p1 (:target-proposition r1)))
        (is (= 1 (:levels r1)))
        (is (= [(:id p4)] (mapv (comp :id :proposition) (:results r1))))
        (is (= r1 r2))
        (is (= r1 r3))
        (is (nil? (:proposition-record r-missing)))
        (is (= [] (:results r-missing)))))
    (testing "about-path via anchor, files glob, and generated"
      (let [glob-fn (fn [pat path] (= [pat path] ["src/ui/**/*.py" "src/ui/a.py"]))]
        (is (= [:anchor] (mapv :via (:results (db/about-path d2 "./docs/spec.md" glob-fn)))))
        (is (= [:files] (mapv :via (:results (db/about-path d2 "src/ui/a.py" glob-fn)))))
        (is (= [:generated] (mapv :via (:results (db/about-path d2 "out/index.md" glob-fn)))))))
    (testing "q pattern matching with wildcards and dotted hierarchy"
      (is (= 7 (count (db/q d2 nil))))
      (is (= 2 (count (db/q d2 {:r "zork" :a :_ :b "UI"}))))
      (is (= 1 (count (db/q d2 {:a "UI.view" :exact true}))))
      (is (= 0 (count (db/q d2 {:b "UI.view" :exact true}))))
      (is (= [p4] (db/q d2 {:r "wug" :a {:proposition (:id p1)} :b 'owner}))))))

(deftest q-joins-a-vector-of-patterns-on-variables
  (let [d (db/transact (db/empty-db) h
                      [{:op :def-relation :relation "legos.onto/uses" :doc "A uses B."}
                       {:op :def-relation :relation "legos.onto/isPartOf" :doc "A is part of B."}
                       {:op :def-relation :relation "legos.onto/total-ms" :doc "Total ms."}
                       {:op :def-relation :relation "legos.onto/measured-runs" :doc "Runs."}
                       {:op :def-relation :relation "fs-grep" :doc "Grep."}
                       {:op :def-relation :relation "fs-write" :doc "Write."}
                       {:op :def-relation :relation "etiqueta" :doc "Label."}
                       {:op :def-relation :relation "self" :doc "Self."}
                       {:op :assert :r "vocab.rdfs/subClassOf" :a 'legos.onto/Helper :b 'legos.onto/Agent}
                       {:op :assert :r "vocab.rdf/type" :a 'agent1 :b 'legos.onto/Agent}
                       {:op :assert :r "vocab.rdf/type" :a 'agent2 :b 'legos.onto/Agent}
                       {:op :assert :r "vocab.rdf/type" :a 'h1 :b 'legos.onto/Helper}
                       {:op :assert :r "legos.onto/uses" :a 'agent1 :b 'piezaA}
                       {:op :assert :r "legos.onto/uses" :a 'agent1 :b 'piezaB :context "c1"}
                       {:op :assert :r "legos.onto/uses" :a 'agent1 :b 'piezaB :context "c2"}
                       {:op :assert :r "legos.onto/uses" :a 'agent2 :b 'piezaB}
                       {:op :assert :r "legos.onto/uses" :a 'h1 :b 'piezaC}
                       {:op :assert :r "legos.onto/isPartOf" :a 'f1 :b 'mod1}
                       {:op :assert :r "vocab.rdf/type" :a 'f1 :b 'legos.onto/Definition}
                       {:op :assert :r "legos.onto/total-ms" :a 'parte1 :b 12}
                       {:op :assert :r "legos.onto/measured-runs" :a 'parte1 :b 3}
                       {:op :assert :r "fs-write" :a 'piece1 :b 'p1}
                       {:op :assert :r "fs-grep" :a 'p1 :b 'b1}
                       {:op :assert :r "etiqueta" :a 'piezaA :b 'foo}
                       {:op :assert :r "etiqueta" :a 'piezaB :b "foo"}
                       {:op :assert :r "self" :a 'x :b 'x}
                       {:op :assert :r "self" :a 'x :b 'y}])
        row-of (fn [rows ks] (set (map (fn [row] (mapv #(get-in row [:row %]) ks)) rows)))]
    (testing "two patterns joined on a variable (agents and what they use)"
      (let [rows (db/q d [{:r "vocab.rdf/type" :a '?agente :b 'legos.onto/Agent}
                          {:r "legos.onto/uses" :a '?agente :b '?pieza}])]
        ;; h1 is a Helper, and Helper subClassOf Agent: the hierarchy still applies
        (is (= 4 (count rows)))
        (is (= #{[{:term "agent1"} {:term "piezaA"}] [{:term "agent1"} {:term "piezaB"}]
                 [{:term "agent2"} {:term "piezaB"}] [{:term "h1"} {:term "piezaC"}]}
               (row-of rows ['?agente '?pieza])))
        (is (every? #(and (map? %) (contains? % :id) (contains? % :r)) (mapcat :propositions rows)))
        ;; a row supported in several ways keeps every supporting proposition, once each
        (let [row (some #(when (= [{:term "agent1"} {:term "piezaB"}]
                                 [(get-in % [:row '?agente]) (get-in % [:row '?pieza])])
                          %)
                        rows)]
          (is (= 3 (count (:propositions row))))
          (is (= ["vocab.rdf/type" "legos.onto/uses" "legos.onto/uses"] (mapv :r (:propositions row))))
          (is (= [nil "c1" "c2"] (mapv :context (:propositions row)))))))
    (testing "a variable bound by a literal pattern (agente atado)"
      (let [rows (db/q d [{:r "vocab.rdf/type" :a "agent1" :b 'legos.onto/Agent}
                          {:r "legos.onto/uses" :a "agent1" :b '?pieza}])]
        (is (= #{[{:term "piezaA"}] [{:term "piezaB"}]} (row-of rows ['?pieza])))))
    (testing "isPartOf joined with type, modulo bound"
      (is (= 1 (count (db/q d [{:r "legos.onto/isPartOf" :a '?funcion :b "mod1"}
                               {:r "vocab.rdf/type" :a '?funcion :b 'legos.onto/Definition}])))))
    (testing "two datatype relations joined on the subject"
      (let [rows (db/q d [{:r "legos.onto/total-ms" :a '?parte :b '?ms}
                          {:r "legos.onto/measured-runs" :a '?parte :b '?corridas}])]
        (is (= 1 (count rows)))
        (is (= {'?parte {:term "parte1"} '?ms 12 '?corridas 3} (:row (first rows))))))
    (testing "variable in the relation, and two hops with the relation free"
      (let [rows (db/q d [{:a "piece1" :r '?r :b '?b}])]
        (is (= #{["fs-write" {:term "p1"}]} (row-of rows ['?r '?b]))))
      (let [rows (db/q d [{:r "fs-write" :a "piece1" :b '?p}
                          {:a '?p :r '?r :b '?b}])]
        (is (= 1 (count rows)))
        (is (= {'?p {:term "p1"} '?r "fs-grep" '?b {:term "b1"}}
               (:row (first rows))))))
    (testing "the same variable twice in one pattern demands the same value"
      (let [rows (db/q d [{:r "self" :a '?x :b '?x}])]
        (is (= 1 (count rows)))
        (is (= {'?x {:term "x"}} (:row (first rows))))
        (is (= 1 (count (:propositions (first rows)))))))
    (testing "a term and the same text as a literal are different values when joining"
      (let [rows (db/q d [{:r "etiqueta" :a '?x :b '?v}
                          {:r "etiqueta" :a '?y :b '?v}])]
        (is (= 2 (count rows)))
        (is (= #{{:term "foo"} "foo"} (set (map #(get-in % [:row '?v]) rows))))
        (is (every? #(= (get-in % [:row '?x]) (get-in % [:row '?y])) rows))))
    (testing ":exact in a join pattern disables the hierarchy"
      (is (= 3 (count (db/q d [{:r "vocab.rdf/type" :a '?a :b 'legos.onto/Agent}]))))
      (is (= 2 (count (db/q d [{:r "vocab.rdf/type" :a '?a :b 'legos.onto/Agent :exact true}])))))
    (testing "no results"
      (is (= [] (db/q d [{:r "legos.onto/uses" :a 'nadie :b '?p}]))))
    (testing "a single map pattern still answers propositions, not rows"
      (let [answer (db/q d {:r "legos.onto/uses"})]
        (is (= 5 (count answer)))
        (is (every? #(contains? % :id) answer))))
    (testing "clear errors: empty vector, non-map element, Datalog vector, unknown key"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"non-empty vector" (db/q d [])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"each element of a vector pattern"
                            (db/q d [{:r "self"} :foo])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"answered by d-q"
                            (db/q d [:find '?x :where ['?p :prop/r "self"]])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"q has no key" (db/q d [{:r "self" :zz 1}])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"a pattern of q is a map" (db/q d "self")))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"a variable needs a vector" (db/q d {:r "self" :a '?x}))))))

(deftest def-context-records-the-iri-and-notes-keep-replaces
  (let [d (db/transact (db/empty-db) h [{:op :def-context :context 'vocab.prov :iri "http://www.w3.org/ns/prov#"
                                         :at {:file "kimun/prov.clj" :line 1}}])]
    (is (= {"vocab.prov" {:context "vocab.prov" :iri "http://www.w3.org/ns/prov#"
                          :at {:file "kimun/prov.clj" :line 1} :how :declared :by nil}}
           (db/contexts d))))
  (is (= :db/invalid-op
         (try (db/transact (db/empty-db) h [{:op :def-context :context "x" :iri ""}]) nil
              (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))
  (testing ":replaces and :reason travel as notes, outside the id"
    (let [rdef {:op :def-relation :relation "r" :doc "R."}
          op {:op :assert :r "r" :a 'a :b 'b}
          plain (db/transact (db/empty-db) h [rdef op])
          noted (db/transact (db/empty-db) h [rdef (assoc op :replaces "old" :reason "moved")])]
      (is (= (:id (first (:propositions plain))) (:id (first (:propositions noted)))))
      (is (= ["old" "moved"] ((juxt :replaces :reason) (first (:propositions noted)))))))
  (testing "R/A/B enforcement, :kind on relations, and :collection nodes"
    (let [err-type (fn [f] (try (f) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))]
      (is (= :graph/undeclared-relation
             (err-type #(db/transact (db/empty-db) h [{:op :assert :r "nope" :a 'a :b 'b}]))))
      (let [d (db/transact (db/empty-db) h
                           [{:op :def-relation :relation "knows" :doc "Object rel." :kind :object :context "foaf"}
                            {:op :def-relation :relation "name" :doc "Datatype rel." :kind :datatype :context "foaf"}
                            {:op :def-relation :relation "note" :doc "Annotation rel." :kind :annotation :context "skos"}
                            {:op :def-relation :relation "list" :doc "List rel." :kind :object :context "demo"}
                            {:op :assert :r "foaf/knows" :a 'alice :b 'bob :context "foaf"}
                            {:op :assert :r "foaf/name" :a 'alice :b "Alice" :context "foaf"}
                            {:op :assert :r "skos/note" :a 'alice :b "note" :context "skos"}
                            {:op :assert :r "demo/list" :a 'seq1 :b ['first "two" {:term "three"}] :context "demo"}])]
        (is (= 4 (count (:propositions d))))
        (is (= {:term "http://xmlns.com/foaf/0.1/Person" :iri true}
               (-> (db/transact (db/empty-db) h
                                [{:op :def-relation :relation "type" :doc "Type." :kind :object}
                                 {:op :assert :r "type" :a 'x :b {:term "http://xmlns.com/foaf/0.1/Person" :iri true}}])
                   :propositions first :b)))
        (is (= :graph/bad-object-kind
               (err-type #(db/transact d h [{:op :assert :r "foaf/knows" :a 'alice :b "Bob" :context "foaf"}]))))
        (is (= :graph/bad-object-kind
               (err-type #(db/transact d h [{:op :assert :r "foaf/name" :a 'alice :b 'bob :context "foaf"}]))))
        (is (= :graph/bad-object-kind
               (err-type #(db/transact d h [{:op :assert :r "skos/note" :a 'alice :b 'bob :context "skos"}]))))
        (testing "a string where a term goes: the message says what was expected and how to write it"
          (let [message (fn [b] (try (db/transact d h [{:op :assert :r "foaf/knows" :a 'alice :b b :context "foaf"}]) nil
                                     (catch clojure.lang.ExceptionInfo e (ex-message e))))]
            (is (= (str "relation `foaf/knows` is :object and requires a non-literal object, got \"Bob\": "
                        "a string is a literal value, and the object of an :object relation is a term. "
                        "Name the term with a symbol, without quotes: Bob, not \"Bob\" — (assert-prop foaf/knows A Bob)")
                   (message "Bob")))
            (is (re-find #"got 3: the object of an :object relation is a term, written as a symbol without quotes"
                         (message 3)))
            (is (re-find #"got \"Bob Dylan\": the object of an :object relation is a term" (message "Bob Dylan")))))
        (is (= :db/invalid-relation
               (err-type #(db/transact (db/empty-db) h [{:op :def-relation :relation "bad" :doc "Bad." :kind :other}]))))
        (is (= :db/relation-redefined
               (err-type #(db/transact d h [{:op :def-relation :relation "knows" :doc "Object rel." :kind :datatype :context "foaf"}]))))))))

(deftest a-place-goes-with-the-file-its-reader-read
  ;; two readers say the same proposition, each from its file; when one file says it no
  ;; more, the place its reader wrote goes too (runs/agente-nuevo/2026-12-28-cuarta-corrida.md, 3)
  (let [reads? (fn [by path] (get-in {"reading kimun/k.clj:10" {"README.md" true "config.yaml" false}
                                      "reading kimun/k.clj:20" {"README.md" false "config.yaml" true}}
                                     [by path]))
        d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "r" :doc "R"}
                        {:op :assert :r "r" :a 'A :b 'B :at {:file "kimun/k.clj" :line 12}
                         :how :observed :by "reading kimun/k.clj:10" :source {:path "README.md"}}
                        {:op :assert :r "r" :a 'A :b 'B :at {:file "kimun/k.clj" :line 22}
                         :how :observed :by "reading kimun/k.clj:20" :source {:path "config.yaml"}}])
        p (first (:propositions d))
        places (fn [q] (cons (:line (:at q)) (map :line (:also-at q))))]
    (is (= [12 22] (places p)))
    (is (= ["README.md" "config.yaml"] (map :path (:sources p))))
    (testing "the second file goes: the place of its reader goes with it"
      (let [q (first (:propositions (db/retract-source-files d ["config.yaml"] reads?)))]
        (is (= [12] (places q)))
        (is (= ["README.md"] (map :path (:sources q))))))
    (testing "the first file goes: the proposition is said where the other reader says it, and by it"
      (let [q (first (:propositions (db/retract-source-files d ["README.md"] reads?)))]
        (is (= [22] (places q)))
        (is (= "reading kimun/k.clj:20" (:by q)))
        (is (= ["config.yaml"] (map :path (:sources q))))))
    (testing "a reader nobody knows keeps its place, as without readers"
      (is (= [12 22] (places (first (:propositions (db/retract-source-files d ["config.yaml"] (constantly nil)))))))
      (is (= [12 22] (places (first (:propositions (db/retract-source-files d ["config.yaml"])))))))
    (testing "both files go: nobody says it"
      (is (empty? (:propositions (db/retract-source-files d ["config.yaml" "README.md"] reads?)))))))
