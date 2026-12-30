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

;; ---------------------------------------------------------------------------
;; The index of q answers exactly what the full scan answers. The reference
;; below is the pre-index implementation of q, copied here: the randomized
;; comparison demands the same rows, propositions and order from both.

(defn- ref-wildcard? [v] (or (nil? v) (= :_ v) (= '_ v)))

(defn- ref-name-str [x]
  (cond (string? x) x
        (symbol? x) (str x)
        (keyword? x) (if-let [ns-part (namespace x)] (str ns-part "/" (name x)) (name x))))

(defn- ref-normalize-pattern [pattern]
  (let [{:keys [r a b context exact]} pattern]
    {:r-pat (when-not (or (ref-wildcard? r) (db/variable? r)) (ref-name-str r))
     :ctx-pat (when-not (or (ref-wildcard? context) (db/variable? context)) (ref-name-str context))
     :a a :b b :exact exact
     :r-var (when (db/variable? r) r)
     :ctx-var (when (db/variable? context) context)}))

(defn- ref-match-node? [hidx pat exact? node]
  (cond
    (ref-wildcard? pat) true
    (or (string? pat) (symbol? pat))
    (let [s (str pat)]
      (or (and (map? node) (contains? node :term)
               (hierarchy/descends? hidx s (boolean exact?) (:term node)))
          (and (string? node) (= node s))))
    (and (map? pat) (contains? pat :term))
    (and (map? node) (contains? node :term)
         (hierarchy/descends? hidx (str (:term pat)) (boolean exact?) (:term node)))
    :else (= node pat)))

(defn- ref-bind-var [bindings var val]
  (if-let [[_ cur] (find bindings var)]
    (when (= cur val) bindings)
    (assoc bindings var val)))

(defn- ref-match-pattern [hidx pat p]
  (let [{:keys [r-pat ctx-pat a b exact r-var ctx-var]} pat]
    (when (and (or (nil? r-pat) (= (:r p) r-pat))
               (or (nil? ctx-pat) (= (:context p) ctx-pat)))
      (reduce (fn [bindings [node pat-val]]
                (let [next (cond
                             (db/variable? pat-val) (ref-bind-var bindings pat-val node)
                             (ref-wildcard? pat-val) bindings
                             :else (when (ref-match-node? hidx pat-val exact node) bindings))]
                  (if (some? next) next (reduced nil))))
              {}
              [[(:r p) r-var] [(:context p) ctx-var] [(:a p) a] [(:b p) b]]))))

(defn- ref-pattern-vars [pattern]
  (set (filter db/variable? (vals (select-keys pattern [:r :a :b :context])))))

(defn- ref-q-join [db patterns]
  (let [hidx (hierarchy/db-index db)
        props (:propositions db)
        pats (mapv ref-normalize-pattern patterns)
        matches (mapv (fn [pat]
                        (into []
                              (keep (fn [p]
                                      (when-let [binding (ref-match-pattern hidx pat p)]
                                        {:binding binding :prop p})))
                              props))
                      pats)
        var-sets (mapv ref-pattern-vars patterns)
        joined (reduce (fn [rows i]
                         (let [prev-vars (reduce into #{} (subvec var-sets 0 i))
                               shared (into (sorted-set) (filter prev-vars) (nth var-sets i))
                               by-key (group-by (fn [{:keys [binding]}]
                                                  (select-keys binding shared))
                                                (nth matches i))]
                           (into []
                                 (mapcat (fn [row]
                                           (map (fn [{:keys [binding prop]}]
                                                  {:row (merge (:row row) binding)
                                                   :propositions (conj (:propositions row) prop)})
                                                (get by-key (select-keys (:row row) shared) []))))
                                 rows)))
                       (mapv (fn [{:keys [binding prop]}]
                               {:row binding :propositions [prop]})
                             (first matches))
                       (range 1 (count patterns)))
        merged (reduce (fn [acc row]
                         (if-let [j (get (:index acc) (:row row))]
                           (update-in acc [:rows j :propositions] into (:propositions row))
                           (-> acc
                               (update :rows conj row)
                               (assoc-in [:index (:row row)] (count (:rows acc))))))
                       {:rows [] :index {}}
                       joined)]
    (mapv (fn [row] (update row :propositions (fn [ps] (vec (distinct ps)))))
          (:rows merged))))

(defn- ref-q [db pattern]
  (if (vector? pattern)
    (ref-q-join db pattern)
    (let [{:keys [r a b context exact]} (or pattern {})
          r-pat (when-not (ref-wildcard? r) (ref-name-str r))
          ctx-pat (when-not (ref-wildcard? context) (ref-name-str context))
          hidx (hierarchy/db-index db)]
      (vec (for [p (:propositions db)
                 :when (and (or (nil? r-pat) (= (:r p) r-pat))
                            (or (nil? ctx-pat) (= (:context p) ctx-pat))
                            (ref-match-node? hidx a exact (:a p))
                            (ref-match-node? hidx b exact (:b p)))]
             p)))))

(def ^:private rng-terms
  "Term names with dotted parents, a declared cycle and plain names."
  ["A" "A.B" "A.B.C" "B" "x" "x.y" "cyc1" "cyc2" "dash" "UI" "UI.view.dashboard.main"])

(defn- rint [rnd n] (.nextInt ^java.util.Random rnd n))

(defn- pick [rnd coll] (nth coll (rint rnd (count coll))))

(defn- rng-node
  "A random stored node: term (plain or iri), plain string, or a literal of some
   kind, an anchor, a proposition reference or a collection."
  [rnd]
  (let [t (pick rnd rng-terms)]
    (case (rint rnd 10)
      0 {:term t}
      1 {:term (str "http://ex.org/" t) :iri true}
      2 (pick rnd ["foo" "bar" t ""])
      3 (pick rnd [1 2 42 -7 3.14])
      4 (pick rnd [:kw :other])
      5 (pick rnd [true false])
      6 {:anchor {:path "docs/a.md" :locator [["S"]]}}
      7 {:proposition "p1"}
      8 [{:term t} "two" 3]
      9 {:term t})))

(defn- rng-pattern-value [rnd]
  (let [t (pick rnd rng-terms)]
    (case (rint rnd 8)
      0 nil
      1 :_
      2 t
      3 (symbol t)
      4 {:term t}
      5 (pick rnd ["foo" "bar" t 42 :kw true [{:term t}]])
      6 {:anchor {:path "docs/a.md" :locator [["S"]]}}
      7 {:term (str "http://ex.org/" t) :iri true})))

(defn- rng-map-pattern [rnd vars]
  (let [v (fn [] (if (and (seq vars) (zero? (rint rnd 4)))
                   (pick rnd vars)
                   (rng-pattern-value rnd)))
        rv (fn [] (if (and (seq vars) (zero? (rint rnd 4)))
                    (pick rnd vars)
                    (pick rnd [nil :_ "r" "s" "vocab.rdf/type" "ctx/r" 'r])))]
    (cond-> {}
      (pos? (rint rnd 4)) (assoc :r (rv))
      (pos? (rint rnd 4)) (assoc :a (v))
      (pos? (rint rnd 4)) (assoc :b (v))
      (pos? (rint rnd 5)) (assoc :context (pick rnd [nil "c1" "c2" 'c1 (first vars)]))
      (pos? (rint rnd 6)) (assoc :exact true))))

(defn- rng-query [rnd]
  (if (zero? (rint rnd 3))
    (rng-map-pattern rnd [])
    (let [vars '[?x ?y ?z]]
      (vec (repeatedly (inc (rint rnd 3)) #(rng-map-pattern rnd vars))))))

(defn- rng-db
  "A random db value: declared subClassOf facts (with a cycle and one that also
   the dotted rule gives), then random propositions over a few relations and
   contexts, some of them :observed with a source file."
  [rnd n]
  (let [props (into [{:r "vocab.rdfs/subClassOf" :a {:term "A.B"} :b {:term "A"} :context nil :id "h1" :how :declared :by nil :at nil}
                     {:r "vocab.rdfs/subClassOf" :a {:term "cyc1"} :b {:term "cyc2"} :context nil :id "h2" :how :declared :by nil :at nil}
                     {:r "vocab.rdfs/subClassOf" :a {:term "cyc2"} :b {:term "cyc1"} :context nil :id "h3" :how :declared :by nil :at nil}]
                    (map (fn [i]
                           {:r (pick rnd ["r" "s" "vocab.rdf/type" "ctx/r"])
                            :a (rng-node rnd)
                            :b (rng-node rnd)
                            :context (pick rnd [nil "c1" "c2"])
                            :id (str "p" i)
                            :how (if (zero? (rint rnd 5)) :observed :declared)
                            :by (when (zero? (rint rnd 5)) "reading f.clj:1")
                            :source (when (zero? (rint rnd 5)) {:path "f.clj"})
                            :at {:file "f.clj" :line i}}))
                    (range n))]
    (assoc (db/empty-db) :propositions (vec props))))

(deftest q-index-answers-exactly-what-the-full-scan-answers
  (let [rnd (java.util.Random. 20261230)]
    (doseq [n [50 200 400]]
      (let [d (rng-db rnd n)
            queries (repeatedly 150 #(rng-query rnd))]
        (doseq [q queries]
          (is (= (ref-q d q) (db/q d q))
              (str "same answer, same order, over " n " propositions, query " (pr-str q)))))))
  (testing "a pattern with the allowed extra keys :vocab/:requires is ignored as before"
    (let [d (rng-db (java.util.Random. 7) 30)]
      (is (= (ref-q d {:r "r" :vocab "v" :requires "w"})
             (db/q d {:r "r" :vocab "v" :requires "w"}))))))

(deftest q-index-sees-what-was-just-written-and-not-what-was-just-retracted
  (let [base [{:op :def-relation :relation "r" :doc "R."}
              {:op :assert :r "r" :a 'A :b 'B :how :observed :by "reading k.clj:1" :source {:path "k.clj"}}
              {:op :assert :r "r" :a 'A :b 'C :how :declared :at {:file "d.clj" :line 1}}]
        d0 (db/transact (db/empty-db) h base)]
    (testing "a fresh write is seen by the next query"
      (let [d1 (db/transact d0 h [{:op :assert :r "r" :a 'D :b 'E}])]
        (is (= 1 (count (db/q d1 {:r "r" :a 'D :b 'E}))))
        (is (= 1 (count (db/q d1 [{:r "r" :a 'D :b '?x}]))))
        (is (= 0 (count (db/q d0 {:r "r" :a 'D}))))))
    (testing "a retract-by is not seen by the next query"
      (let [d1 (db/transact d0 h [{:op :retract-by :by-prefix "reading k.clj"}])]
        (is (= 1 (count (db/q d1 {:r "r"}))))
        (is (= 0 (count (db/q d1 {:r "r" :a 'A :b 'B}))))))
    (testing "retract-source-files is not seen either"
      (let [d1 (db/retract-source-files d0 ["k.clj"])]
        (is (= 1 (count (:propositions d1))))
        (is (= 1 (count (db/q d1 {:r "r"}))))
        (is (= 0 (count (db/q d1 {:b 'B}))))))))

(deftest q-index-climbs-through-names-the-graph-does-not-hold
  (let [d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "r" :doc "R."}
                        {:op :assert :r "r" :a 'UI.view.dashboard.main :b 'B}])]
    (doseq [pattern [{:a 'UI} {:a 'UI.view} [{:r "r" :a 'UI :b '?b}]]]
      (is (= 1 (count (db/q d pattern))) (pr-str pattern))
      (is (= (ref-q d pattern) (db/q d pattern)) (pr-str pattern)))))

(deftest q-index-remembers-the-latest-propositions
  (let [dbs (vec (for [i (range 5)]
                   (db/transact (db/empty-db) h
                                [{:op :def-relation :relation "r" :doc "R."}
                                 {:op :assert :r "r" :a 'A :b i}])))
        remembered (fn [] (mapv :props @@#'db/query-cache))]
    (doseq [d dbs]
      (db/q d {:r "r"})
      (is (identical? (:propositions d) (first (remembered))) "the last one asked is kept")
      (is (>= 2 (count (remembered)))))
    (db/q (nth dbs 3) {:r "r"})
    (is (= 2 (count (remembered))) "asking again for a kept one adds nothing")))

(deftest q-index-does-not-mix-two-dbs-at-once
  (let [mk (fn [a b] (db/transact (db/empty-db) h
                                  [{:op :def-relation :relation "r" :doc "R."}
                                   {:op :assert :r "r" :a a :b b}]))
        d1 (mk 'A 'B)
        d2 (mk 'C 'D)
        q1 (fn [d] (db/q d {:r "r"}))
        jq (fn [d] (db/q d [{:r "r" :a '?x :b '?y}]))]
    ;; interleaved queries over both dbs, several times so the two-entry cache turns over
    (dotimes [_ 5]
      (is (= #{{:term "A"} } (set (map :a (q1 d1)))))
      (is (= #{{:term "C"}} (set (map :a (q1 d2)))))
      (is (= #{{'?x {:term "A"} '?y {:term "B"}}} (set (map :row (jq d1)))))
      (is (= #{{'?x {:term "C"} '?y {:term "D"}}} (set (map :row (jq d2))))))
    (testing "and each still answers exactly its own reference after the other's queries"
      (is (= (ref-q d1 {:r "r" :a "A"}) (db/q d1 {:r "r" :a "A"})))
      (is (= (ref-q d2 {:r "r" :a "C"}) (db/q d2 {:r "r" :a "C"}))))))
