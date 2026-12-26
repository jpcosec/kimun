(ns kimun.declaration.core-test
  "The declaration evaluator (docs/v2/drafts/diseno-evaluar.md §1-§4): the
   example of §1, bare against bound symbols, generation with code, identity,
   declared errors with file and line, and the isolation of the sandbox."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.declaration.core :as declare]
            [kimun.session.interface.session :as session]
            [kimun.support.interface.support :as support]))

(def example
  "The complete example of diseno-evaluar.md §1."
  "(ns proyecto.decisiones)
(relation anchors \"A está en B.\")
(relation isa \"A es de la clase B.\")
(relation summarizes \"A resume B.\")
(relation supports \"A respalda B.\")
(isa (files \"src/ui/**/*.py\") UI.component)
(anchors cache-decision (at \"docs/spec.md\" [\"Caché\"] {:type :paragraph :n 1}))
(summarizes cache-is-not-a-source cache-decision)
(supports (summarizes cache-is-not-a-source cache-decision) owner-2026-11-15)")

(defn- id-of [r a b ctx] (canon/digest host/host {:r (str r) :a a :b b :context (str ctx)}))

(defn- t [s] {:term (str s)})

(defn- ev [text] (declare/read-declarations text "d.clj"))

(defn- failure
  "The `ex-data` of the declared error `text` raises (the test fails if none)."
  [text]
  (try (ev text) nil
       (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))

(deftest the-complete-example-gives-the-expected-propositions
  (let [ctx 'proyecto.decisiones
        anchor {:anchor {:path "docs/spec.md" :locator [["Caché"] {:type :paragraph :n 1}]}}
        id1 (id-of 'proyecto.decisiones/isa {:files "src/ui/**/*.py"} (t 'UI.component) ctx)
        id2 (id-of 'proyecto.decisiones/anchors (t 'cache-decision) anchor ctx)
        id3 (id-of 'proyecto.decisiones/summarizes (t 'cache-is-not-a-source) (t 'cache-decision) ctx)
        id4 (id-of 'proyecto.decisiones/supports {:proposition id3} (t 'owner-2026-11-15) ctx)
        at (fn [n] {:file "d.clj" :line n})
        r (ev example)]
    (is (= "proyecto.decisiones" (:context r)))
    (is (= {"anchors" {:doc "A está en B." :kind :property :how :declared :by nil}
            "isa" {:doc "A es de la clase B." :kind :property :how :declared :by nil}
            "summarizes" {:doc "A resume B." :kind :property :how :declared :by nil}
            "supports" {:doc "A respalda B." :kind :property :how :declared :by nil}}
           (:relations r)))
    (is (= [{:r "proyecto.decisiones/isa" :a {:files "src/ui/**/*.py"} :b (t 'UI.component) :context "proyecto.decisiones" :at (at 6) :id id1 :how :declared :by nil}
            {:r "proyecto.decisiones/anchors" :a (t 'cache-decision) :b anchor :context "proyecto.decisiones" :at (at 7) :id id2 :how :declared :by nil}
            {:r "proyecto.decisiones/summarizes" :a (t 'cache-is-not-a-source) :b (t 'cache-decision) :context "proyecto.decisiones" :at (at 8) :id id3 :how :declared :by nil
             ;; the nested use at line 9 is the same proposition written again
             :also-at [(assoc (at 9) :how :declared :by nil)]}
            {:r "proyecto.decisiones/supports" :a {:proposition id3} :b (t 'owner-2026-11-15) :context "proyecto.decisiones" :at (at 9) :id id4 :how :declared :by nil}]
           (:propositions r)))
    (is (= "44d0eb639f107ca71587f6a896dbb4973003721f9b67743a83ccf50e5064bbce" id1) "the id is frozen: stable across runs and machines")))

(deftest bare-symbol-is-a-term-and-bound-symbol-is-its-value
  (let [props (:propositions
               (ev "(ns t)
(relation isa \"d\")
(isa x UI.view.dashboard)
(let [x \"bound\"] (isa x UI.view.dashboard))
(def y :def-value)
(isa y name)
(defn gen [p] (isa p first))
(gen 'from-param)"))
        ab (map (juxt :a :b) props)]
    (is (= [[(t 'x) (t 'UI.view.dashboard)]
             ["bound" (t 'UI.view.dashboard)]
             [:def-value (t 'name)]
             [(t 'from-param) (t 'first)]]
           (vec ab))
        "x bare is a term, x in a let is its value; a def and a parameter are values; core names stay terms")))

(deftest declarations-can-be-generated-with-code
  (let [r (ev "(ns g)
(relation isa \"d\")
(doseq [f [\"a.py\" \"b.py\"]] (isa (files f) Gen))
(defn both [t] (isa t K) (isa K t))
(both 'q)
(dorun (for [n (range 2)] (isa n Num)))")]
    (is (= [[{:files "a.py"} (t 'Gen)] [{:files "b.py"} (t 'Gen)] [(t 'q) (t 'K)] [(t 'K) (t 'q)] [0 (t 'Num)] [1 (t 'Num)]]
           (mapv (juxt :a :b) (:propositions r))))))

(deftest the-same-proposition-twice-is-one
  (let [r (ev "(ns t)
(relation isa \"d\")
(isa a B)
(isa c D)
(isa a B)")]
    (is (= [(t 'a) (t 'c)] (mapv :a (:propositions r))))
    (is (= [{:file "d.clj" :line 5 :how :declared :by nil}] (:also-at (first (:propositions r)))))
    (is (nil? (:also-at (second (:propositions r)))))))

(deftest who-said-it-comes-from-the-metadata-of-the-form
  ;; docs/v2/principios.md, principle 6: every proposition says who said it and how.
  (let [r (ev "(ns t)
^{:by \"jp\" :at \"2026-11-28T10:00:00Z\"} (relation isa \"d\")
^{:by \"jp\" :at \"2026-11-28T10:00:00Z\"}
(isa a B)
(isa c D)
^{:by \"ana\"} (isa a B)
^{:by \"ana\"} (type-of e T)
^{:by \"ana\"} (def-view v \"doc\" {:focus \"a\"})")
        [ab cd isa-e] (:propositions r)]
    (is (= [:declared "jp"] ((juxt :how :by) ab)) "metadata on its own line before the form")
    (is (= [:declared nil] ((juxt :how :by) cd)) "without metadata: declared, no author")
    (is (= [{:file "d.clj" :line 6 :how :declared :by "ana"}] (:also-at ab))
        "the second appearance keeps its own author")
    (is (= [:declared "ana"] ((juxt :how :by) isa-e)))
    (is (= "ana" (:by (first (:type-bindings r)))))
    (is (= {:doc "d" :kind :property :how :declared :by "jp"} (get-in r [:relations "isa"])))
    (is (= [:declared "ana"] ((juxt :how :by) (get-in r [:views "v"]))))
    (is (= :declare/bad-arg (:type (failure "(ns t)\n(relation r \"d\")\n^{:by :jp} (r a b)")))
        "an author is a string")))

(deftest a-repetition-is-said-where-it-is-written
  ;; the order of the ops is the order of the revisions: what stands after reading a file is
  ;; what stood after writing it, also when it goes back to an earlier value
  (let [id (fn [b] (id-of "t/fase" (t 't1) (t b) "t"))
        step (fn [b old] (str "^{:replaces \"" (id old) "\"} (fase t1 " b ")\n"))
        text (str "(ns t)\n(relation fase \"d\")\n(fase t1 abierta)\n"
                  (step "haciendo" "abierta") (step "abierta" "haciendo"))
        stands (fn [text]
                 (let [s (session/open {:sources [{:file "d.clj" :text text}]})]
                   (let [props (:propositions (:db (session/snapshot s)))
                         gone (support/replaced-ids props)]
                     [(mapv (comp :term :b) props)
                      (vec (for [p props :when (not (gone (:id p)))] (:term (:b p))))])))]
    (is (= [["abierta" "haciendo"] ["abierta"]] (stands text))
        "the order of the propositions is that of the first time each is written")
    (is (= [["abierta" "haciendo"] ["haciendo"]] (stands (str text (step "haciendo" "abierta")))))))

(deftest what-a-reader-emits-is-observed-by-its-reading
  (let [rs (declare/read-project [{:file "kimun/c.clj"
                                   :text "(ns c)\n(relation isa \"d\")\n\n(reading (files \"d/*.md\")\n  (fn [doc] ^{:by \"ignored\"} (isa (symbol (:path doc)) Doc)))"}])
        r (first (declare/readers rs))
        [p] (declare/collect "kimun/c.clj" 1000 (fn [] ((:fn r) {:path "d/a.md"})) (declare/reading-by r))]
    (is (= "reading kimun/c.clj:4" (declare/reading-by r)) "the position of the (reading …) declaration")
    (is (= [:observed "reading kimun/c.clj:4"] ((juxt :how :by) p))
        "the author of what a rule produces is whoever declared the rule, not a :by inside the reader")))

(deftest id-is-stable-independent-of-position-and-sensitive-to-context
  (let [one (fn [ns-sym pad] (first (:propositions (ev (str "(ns " ns-sym ")\n(relation isa \"d\")\n" pad "(isa a B)")))))
        base (one 't "")
        moved (one 't "\n\n\n")]
    (is (= (:id base) (:id (one 't ""))) "same text, same id")
    (is (not= (:at base) (:at moved)) "the position did change")
    (is (= (:id base) (:id moved)) ":at does not enter the id")
    (is (not= (:id base) (:id (one 'other ""))) "another context, another id")))

(deftest declared-errors-carry-file-and-line
  (testing "relation not defined"
    (let [f (failure "(ns t)\n\n(nope a b)")]
      (is (= [:declare/unresolved "d.clj" 3] ((juxt :type :file :line) f)))))
  (testing "wrong arity, too few and too many"
    (is (= [:declare/arity 3] ((juxt :type :line) (failure "(ns t)\n(relation r \"d\")\n(r a)"))))
    (is (= [:declare/arity 3] ((juxt :type :line) (failure "(ns t)\n(relation r \"d\")\n(r a b c)")))))
  (testing "missing or empty docstring"
    (is (= [:declare/bad-relation 2] ((juxt :type :line) (failure "(ns t)\n(relation r)"))))
    (is (= [:declare/bad-relation 2] ((juxt :type :line) (failure "(ns t)\n(relation r \"  \")")))))
  (testing "no ns: the first form is not one, or there is no form at all"
    (is (= [:declare/no-context 1] ((juxt :type :line) (failure "(relation r \"d\")"))))
    (is (= [:declare/no-context 1] ((juxt :type :line) (failure "(def a 1)\n(ns t)"))) "ns must be the first form")
    (is (= :declare/no-context (:type (failure "")))))
  (testing "ns clauses other than a requirement of a context are not part of a declaration file"
    (is (= :declare/ns-clauses (:type (failure "(ns t (:import java.io.File))"))))
    (is (= :declare/ns-clauses (:type (failure "(ns t (:use a))")))))
  (testing "a file that requires another context needs the set that defines it"
    (is (= [:declare/unknown-context 1] ((juxt :type :line) (failure "(ns t (:require [nope.context :as n]))")))))
  (testing "isa is a kernel builtin: usable without declaring it (owner, 2026-12-16)"
    (is (= ["isa"] (mapv :r (:propositions (ev "(ns t)\n(isa alice Person)")))))
    (is (= ["t/isa"] (mapv :r (:propositions (ev "(ns t)\n(relation isa \"own\")\n(isa alice Person)"))))
        "a file that declares its own isa keeps it"))
  (testing "a stdlib require is a namespace import, not a context require (2026-12-15: tutor_apoe)"
    (is (nil? (failure "(ns t (:require [clojure.string :as s]))\n(def y (s/upper-case \"a\"))"))
        "[clojure.string :as s] resolves against sci's defaults, alias included")
    (is (nil? (failure "(ns t)\n(def y (parse-long \"42\"))")))
    (is (nil? (failure "(ns t)\n(def y (Long/parseLong \"42\"))"))))
  (testing "a syntax error"
    (let [f (failure "(ns t)\n(relation r \"d\")\n(r a")]
      (is (= [:declare/syntax "d.clj"] ((juxt :type :file) f)))
      (is (= 3 (:line f)))))
  (testing "an argument that is not a node, and a float (the canon does not admit it)"
    (is (= :declare/bad-node (:type (failure "(ns t)\n(relation r \"d\")\n(r a (fn [] 1))"))))
    (testing "a map written by the user or a vector with non-nodes is never a node"
      (is (= :declare/bad-node (:type (failure "(ns t)\n(relation r \"d\")\n(r a {:files \"x\"})"))))
      (is (= :declare/bad-node (:type (failure "(ns t)\n(relation r \"d\")\n(r a [nil])")))))
    (is (= :declare/bad-node (:type (failure "(ns t)\n(relation r \"d\")\n(r a 1.5)")))))
  (testing "redefining a relation with another docstring is an error; with the same one it is not"
    (let [f (failure "(ns t)\n(relation r \"one\")\n(relation r \"two\")")]
      (is (= [:declare/relation-redefined "d.clj" 3] ((juxt :type :file :line) f))))
    (is (= {"r" {:doc "one" :kind :property :how :declared :by nil}} (:relations (ev "(ns t)\n(relation r \"one\")\n(relation r \"one\")")))))
  (testing "the message names the file and the line"
    (is (re-find #"^d\.clj:3: " (:message (failure "(ns t)\n\n(nope a b)"))))))

(deftest the-sandbox-rejects-the-host
  (doseq [form ["(slurp \"/etc/hostname\")"
                "(spit \"/tmp/kimun-declare-should-not-exist\" \"x\")"
                "(System/exit 3)"
                "(java.io.File. \"/tmp\")"
                "(clojure.java.shell/sh \"ls\")"
                "(require 'clojure.java.io)"
                "(load-file \"/etc/hostname\")"]]
    (let [f (failure (str "(ns t)\n" form))]
      (is (some? f) (str "must be rejected: " form))
      (is (= 2 (:line f)))
      (is (contains? #{:declare/unresolved :declare/eval} (:type f)) form)))
  (is (not (.exists (java.io.File. "/tmp/kimun-declare-should-not-exist"))))
  (is (= 1 (count (:propositions (ev "(ns t)\n(relation r \"d\")\n(r a b)"))))
      "the process is alive and evaluates afterwards"))

(deftest at-and-files-are-nodes-that-open-nothing
  (let [[p q] (:propositions (ev "(ns t)\n(relation r \"d\")\n(r (at \"no/such/file.md\") (files \"**/*.nowhere\"))\n(r (at \"x.md\" [\"a\"] {:type :list :n 2}) 7)"))]
    (is (= {:anchor {:path "no/such/file.md" :locator []}} (:a p)))
    (is (= {:files "**/*.nowhere"} (:b p)))
    (is (= {:anchor {:path "x.md" :locator [["a"] {:type :list :n 2}]}} (:a q)))
    (is (= 7 (:b q)))
    (is (nil? (meta (:a q))) "no host metadata leaks into the output")))

(deftest evaluation-is-pinned-to-its-own-namespace-whatever-the-caller
  (let [other (create-ns 'otro.ns)
        before (ns-name other)
        r (binding [*ns* other]
            (let [res (ev "(ns t)\n(relation r \"d\")\n(def v :val)\n(r v w)")
                  caller (ns-name *ns*)]
              (assoc res :caller caller)))]
    (is (= [[:val {:term "w"}]] (mapv (juxt :a :b) (:propositions r))) "vocabulary and `def` resolve although the caller is in another namespace")
    (is (= 'otro.ns (:caller r)) "the namespace of the caller did not change")
    (is (= before (ns-name other)))
    (is (nil? (ns-resolve other 'v)) "nothing leaked into the caller's namespace")))

(deftest typed-literals-are-read-with-tags
  (let [r (declare/read-declarations
           "(ns demo)
(relation nace \"A nace en B.\")
(relation nombre \"A se llama B.\")
(nace ana #xsd/date \"2026-11-30\")
(nace bea #inst \"2026-11-30T10:00:00Z\")
(nace eva #xsd/decimal \"37.5\")
(nombre ana #lang/es \"creadora\")
(nace luz \"plain\")
(def cuando #xsd/gYearMonth \"2026-11\")
(nace sol cuando)
(type-of #xsd/anyURI \"http://www.w3.org/ns/prov#\" Vocabulario)"
           "demo.clj")
        props (:propositions r)]
    (is (= [{:literal "2026-11-30" :datatype "xsd:date"}
            {:literal "2026-11-30T10:00:00Z" :datatype "xsd:dateTime"}
            {:literal "37.5" :datatype "xsd:decimal"}
            {:literal "creadora" :lang "es"}
            "plain"
            {:literal "2026-11" :datatype "xsd:gYearMonth"}
            {:term "Vocabulario"}]
           (mapv :b props)))
    (is (= {:literal "http://www.w3.org/ns/prov#" :datatype "xsd:anyURI"} (:a (last props))))
    (testing "ids are the canonical digest of the map, as for any node"
      (is (= "cb5f9c4b87c4090b66ae416f13014fc2b808b13f8cc1c5b6a985d20050c2bd71" (:id (first props))))
      (is (= "0bd2f18591cc3ac6868db38a923b3e11b8a2a7770ff759934171b29646c73c09" (:id (nth props 4))) "an untyped scalar keeps its id"))))

(deftest a-bad-typed-literal-is-graph-bad-literal-with-file-and-line
  (doseq [[text data] [["(ns demo)\n(relation nace \"d\")\n\n(nace ana #xsd/date \"2026-1-30\")"
                        {:datatype "xsd:date" :lexical "2026-1-30"}]
                       ["(ns demo)\n(relation nace \"d\")\n(nace ana #xsd/foo \"x\")"
                        {:datatype "xsd:foo" :lexical "x"}]
                       ["(ns demo)\n(relation nombre \"d\")\n(nombre ana #lang/e_s \"x\")"
                        {:datatype "rdf:langString" :lexical "x" :lang "e_s"}]
                       ["(ns demo)\n(relation nace \"d\")\n(nace ana {:literal \"37,5\" :datatype \"xsd:decimal\"})"
                        {:datatype "xsd:decimal" :lexical "37,5"}]]]
    (let [e (try (declare/read-declarations text "demo.clj") nil (catch clojure.lang.ExceptionInfo e e))
          d (ex-data e)]
      (is (= :graph/bad-literal (:type d)) text)
      (is (= data (select-keys d [:datatype :lexical :lang])) text)
      (is (= "demo.clj" (:file d)))
      (is (pos-int? (:line d)))
      (is (re-find (re-pattern (str (:datatype data) ".*" (java.util.regex.Pattern/quote (:lexical data)))) (ex-message e)))))
  (testing "the line of a tag the reader rejects is the line of the form"
    (is (= 4 (:line (ex-data (try (declare/read-declarations "(ns demo)\n(relation nace \"d\")\n\n(nace ana #xsd/date \"x\")" "demo.clj") nil
                                  (catch clojure.lang.ExceptionInfo e e))))))))

(deftest relation-kinds-collections-iri-and-ns-provenance
  (let [r (ev "(ns vocab.demo \"D.\" {:how :observed :by \"W3C\"})
(relation knows \"A knows B.\" {:kind :object})
(relation title \"A has title B.\" {:kind :annotation})
(knows alice #iri \"http://xmlns.com/foaf/0.1/Person\")
(knows alice [one \"two\"])
(title alice \"Alice\")")]
    (is (= :object (get-in r [:relations "knows" :kind])))
    (is (= :observed (get-in r [:relations "knows" :how])))
    (is (= "W3C" (get-in r [:relations "knows" :by])))
    (is (= {:term "http://xmlns.com/foaf/0.1/Person" :iri true} (:b (first (:propositions r)))))
    (is (= [{:term "one"} "two"] (:b (second (:propositions r)))))
    (is (= [:observed "W3C"] ((juxt :how :by) (first (:propositions r)))))
    (is (= :graph/bad-object-kind (:type (failure "(ns t)\n(relation knows \"O.\" {:kind :object})\n(knows alice \"Alice\")"))))
    (is (= :graph/bad-object-kind (:type (failure "(ns t)\n(relation title \"A.\" {:kind :annotation})\n(title alice bob)"))))))

(deftest a-shape-vector-is-a-list-only-where-shacl-takes-one
  (let [text (str "(ns d (:require [vocab.sh :as sh]))\n(relation n \"n\")\n(relation c \"c\")\n"
                  "(sh/NodeShape S {sh/property [{sh/path n} {sh/path c}]\n"
                  "                 sh/or [{sh/nodeKind sh/IRI} {sh/nodeKind sh/Literal}]})\n")
        props (:propositions (ev text))
        of (fn [r] (filterv #(and (= r (:r %)) (= (t "S") (:a %))) props))
        session-ids (let [s (session/open {:sources [{:file "d.clj" :text text}]})]
                      (into #{} (comp (filter #(= "d" (str (:context %)))) (map :id))
                            (:propositions (:db (session/snapshot s)))))]
    (is (= 2 (count (of "vocab.sh/property"))) "several values, as before")
    (is (= 1 (count (of "vocab.sh/or"))) "one list")
    (is (= 2 (count (:b (first (of "vocab.sh/or"))))))
    (is (= (set (map :id props)) session-ids) "the session reads the same propositions")))

(deftest a-repeated-proposition-keeps-the-reason-of-each-use
  (let [r (declare/read-declarations "(ns r)\n(relation dep \"D.\")\n(dep a b)\n^{:by \"ana\" :reason \"seen again\"} (dep a b)" "r.clj")]
    (is (= [{:file "r.clj" :line 4 :how :declared :by "ana" :reason "seen again"}]
           (:also-at (first (:propositions r)))))))

(deftest the-function-of-a-hook-travels-in-the-metadata
  (let [results (declare/read-project [{:file "h.clj" :text "(ns h)\n(def-hook noted \"N.\" {:on #{:manual} :effect :calculate :scope :calculate :run (fn [x] [:ran x])})"}])]
    (is (= [:ran 1] ((some #(when (= :def-hook (:op %)) (get-in % [:spec :run])) (mapcat declare/ops results)) 1)))
    (is (not (contains? (get-in (first results) [:hooks "noted" :spec]) :run)))))
