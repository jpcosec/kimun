(ns kimun.graph-query.parity-test
  "The queries of the repository (tests, docs, resources and packages; one per
   shape for those built in code) and what they answer, as the evaluator
   graph-query replaced answered them; where it differs is written one by one.
   A proposition id is read here as `<relation a b>`."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [clojure.walk :as walk]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]))

(defn- declaring
  "`ops` after the declaration of every relation they assert."
  [ops]
  (concat (for [r (distinct (keep #(when (= :assert (:op %)) (:r %)) ops))
                :when (not (#{"depends-on" "vocab.rdfs/subClassOf"} r))]
            {:op :def-relation :relation r :doc "A relates B"})
          ops))

(def ^:private sample
  (db/transact
   (db/empty-db) host/host
   (vec
    (declaring
     (concat
     [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
      {:op :def-type :name "Service" :spec {:kind :code}}
      {:op :bind-type :target 'svc.api :type "Service"}
      {:op :def-plugin :name "graph" :spec {:doc "Graph queries"}}
      {:op :def-hook :name "mapa" :doc "Map."
       :spec {:on #{:manual} :effect :calculate :scope :calculate :run (fn [_] nil)}}
      {:op :assert :r "depends-on" :a 'svc.api :b 'svc.auth :at {:file "deps.clj" :line 3} :by "jp" :context "app"}
      {:op :assert :r "depends-on" :a 'svc.auth :b 'db.users :at {:file "deps.clj" :line 4}
       :how :observed :by "reading deps.clj:4"}
      {:op :assert :r "depends-on" :a 'svc.api :b {:anchor {:path "docs/arch.md" :locator [["API"]]}} :at {:file "deps.clj" :line 3}}
      {:op :assert :r "vocab.rdfs/subClassOf" :a 'Part :b 'Item}
      {:op :assert :r "born" :a 'ana :b {:literal "2026-11-30" :datatype "xsd:date"} :at {:file "deps.clj"}}
      {:op :assert :r "name" :a 'ana :b {:literal "creadora" :lang "es"}}
      {:op :assert :r "vocab.dcterms/title" :a {:anchor {:path "notes/note-beta.md" :locator []}} :b "Beta"}
      {:op :assert :r "vocab.dcterms/requires" :a {:anchor {:path "notes/note-beta.md" :locator []}} :b 'svc.api}
      {:op :assert :r "note.model/status" :a {:anchor {:path "notes/note-beta.md" :locator []}} :b 'open}]
     (for [[r a b] [["app.core/depends-on" 'web 'core] ["project.model/depends-on" 'web 'lib]
                    ["ext.onto/widget-title" 'w 'Panel] ["demo.hooks/cuenta-de" 'cuenta 'guide.md]
                    ["demo.model/has-title" 'doc "Title"] ["app/depends_on" 'x 'y] ["rel" 'x 'y]
                    ["lifecycle/check" 'item-a "bb test"] ["vocab.dcterms/requires" 'task 'svc.api]
                    ["demo/explica" 'x 'y] ["x" 'y 'z]]]
       {:op :assert :r r :a a :b b}))))))

(def ^:private reach
  '[[(reach ?a ?b) [?p :prop/a ?a] [?p :prop/b ?b]]
    [(reach ?a ?b) [?p :prop/a ?a] [?p :prop/b ?m] (reach ?m ?b)]])

(def ^:private queries
  "`[[query & inputs] answer]`, a sequential answer as a set."
  [
   ;; literal in bases/cli, bases/mcp
   ['[[:find ?a ?b :where [?p :prop/r "app.core/depends-on"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]]]
    '#{["web" "core"]}]
   ['[[:find ?n :where [?p :prop/r "ext.onto/widget-title"] [?p :prop/a ?a] [?a :term/name ?n]]]
    '#{["w"]}]
   ['[[:find ?b :where [?p :prop/r "project.model/depends-on"] [?p :prop/a ?a] [?a :term/name "web"] [?p :prop/b ?be] [?be :term/name ?b]]]
    '#{["lib"]}]
   ['[[:find ?p :where [?p :prop/r "demo.hooks/cuenta-de"]]]
    '#{["prop:<demo.hooks/cuenta-de cuenta guide.md>"]}]
   ['[[:find ?p :where [?p :prop/r "no-existe"]]]
    '#{}]
   ['[[:find ?t . :in $ ?subject :where [?t :term/name ?subject]] "web"]
    '"term:web"]
   ['[[:find ?p . :in $ ?subject :where [?p :prop/a-id ?subject]] "term:cuenta"]
    '"prop:<demo.hooks/cuenta-de cuenta guide.md>"]
   ['[[:find [?t ...] :where [?p :prop/r "demo.model/has-title"] [?p :prop/b ?b] [?b :entity/label ?t]]]
    '#{"Title"}]
   ['[[:find ?e :where [?e :prop/r "rel"]]]
    '#{["prop:<rel x y>"]}]
   ;; action, scxml hooks and conditions
   ['[[:find ?n :where [?e :hook/name ?n]]]
    '#{["mapa"]}]
   ['[[:find ?p :where [?p :prop/r "demo/explica"]]]
    '#{["prop:<demo/explica x y>"]}]
   ['[[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t]] "svc.api"]
    '#{["prop:<isa svc.api Service>"] ["prop:<depends-on svc.api docs/arch.md>"] ["prop:<depends-on svc.api svc.auth>"]}]
   ['[[:find ?p :in $ ?subject :where [?p :prop/r ?subject]] "depends-on"]
    '#{["prop:<depends-on svc.api docs/arch.md>"] ["prop:<depends-on svc.api svc.auth>"] ["prop:<depends-on svc.auth db.users>"]}]
   ['[{:find [?p] :in [$ ?subject] :where [[?p :prop/r ?subject]]} "x"]
    '#{["prop:<x y z>"]}]
   ['[[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r "lifecycle/check"]] "item-a"]
    '#{["prop:<lifecycle/check item-a bb test>"]}]
   ;; database, package-contract, project-session, session
   ['[[:find ?id :where [?p :prop/r _] [?p :prop/id ?id]]]
    '#{["<isa svc.api Service>"] ["<born ana 2026-11-30>"] ["<demo.hooks/cuenta-de cuenta guide.md>"] ["<demo.model/has-title doc Title>"] ["<x y z>"] ["<app/depends_on x y>"] ["<depends-on svc.api docs/arch.md>"] ["<rel x y>"] ["<demo/explica x y>"] ["<vocab.dcterms/title notes/note-beta.md Beta>"] ["<depends-on svc.api svc.auth>"] ["<ext.onto/widget-title w Panel>"] ["<note.model/status notes/note-beta.md open>"] ["<app.core/depends-on web core>"] ["<depends-on svc.auth db.users>"] ["<vocab.dcterms/requires task svc.api>"] ["<vocab.dcterms/requires notes/note-beta.md svc.api>"] ["<lifecycle/check item-a bb test>"] ["<vocab.rdfs/subClassOf Part Item>"] ["<name ana creadora>"] ["<project.model/depends-on web lib>"]}]
   ['[[:find ?id . :where [?p :prop/source-file "deps.clj"] [?p :prop/r "born"] [?p :prop/id ?id]]]
    '"<born ana 2026-11-30>"]
   ['[[:find [?id ...] :where [?p :prop/r _] [?p :prop/id ?id]]]
    '#{"<project.model/depends-on web lib>" "<vocab.dcterms/title notes/note-beta.md Beta>" "<name ana creadora>" "<demo.hooks/cuenta-de cuenta guide.md>" "<lifecycle/check item-a bb test>" "<vocab.dcterms/requires notes/note-beta.md svc.api>" "<isa svc.api Service>" "<demo/explica x y>" "<note.model/status notes/note-beta.md open>" "<ext.onto/widget-title w Panel>" "<depends-on svc.api docs/arch.md>" "<demo.model/has-title doc Title>" "<depends-on svc.api svc.auth>" "<x y z>" "<rel x y>" "<app.core/depends-on web core>" "<vocab.dcterms/requires task svc.api>" "<app/depends_on x y>" "<born ana 2026-11-30>" "<depends-on svc.auth db.users>" "<vocab.rdfs/subClassOf Part Item>"}]
   ['[[:find [?a ...] :where [?p :prop/r "app/depends_on"] [?p :prop/a-id ?a]]]
    '#{"term:x"}]
   ['[[:find ?p :where [?p :prop/r _]]]
    '#{["prop:<ext.onto/widget-title w Panel>"] ["prop:<isa svc.api Service>"] ["prop:<depends-on svc.api docs/arch.md>"] ["prop:<app/depends_on x y>"] ["prop:<x y z>"] ["prop:<demo/explica x y>"] ["prop:<vocab.dcterms/requires task svc.api>"] ["prop:<name ana creadora>"] ["prop:<vocab.dcterms/title notes/note-beta.md Beta>"] ["prop:<depends-on svc.api svc.auth>"] ["prop:<depends-on svc.auth db.users>"] ["prop:<vocab.dcterms/requires notes/note-beta.md svc.api>"] ["prop:<demo.hooks/cuenta-de cuenta guide.md>"] ["prop:<lifecycle/check item-a bb test>"] ["prop:<rel x y>"] ["prop:<project.model/depends-on web lib>"] ["prop:<born ana 2026-11-30>"] ["prop:<vocab.rdfs/subClassOf Part Item>"] ["prop:<app.core/depends-on web core>"] ["prop:<demo.model/has-title doc Title>"] ["prop:<note.model/status notes/note-beta.md open>"]}]
   ['[[:find [?a ...] :where [?p :prop/r "rel"] [?p :prop/a-id ?a]]]
    '#{"term:x"}]
   ['[[:find ?t :where [?p :prop/b ?b] [?b :entity/id ?t]]]
    '#{["lit:\"Title\""] ["lit:\"creadora\"@es"] ["term:Item"] ["term:guide.md"] ["lit:\"2026-11-30\"^^xsd:date"] ["term:Service"] ["lit:\"bb test\""] ["term:Panel"] ["term:open"] ["anchor:docs/arch.md:[[\"API\"]]"] ["term:z"] ["lit:\"Beta\""] ["term:lib"] ["term:svc.api"] ["term:db.users"] ["term:svc.auth"] ["term:core"] ["term:y"]}]
   ['[[:find [?t ...] :where [?p :prop/b ?b] [?b :term/name ?t] [?p :prop/r "depends-on"]]]
    '#{"svc.auth" "db.users"}]
   ['[[:find ?v :where [?b :literal/lang "es"] [?b :literal/lexical ?v]]]
    '#{["creadora"]}]
   ;; query
   ['[[:find ?al ?by :where [?p :proposition/how :observed] [?p :proposition/by ?by] [?p :prop/a ?a] [?a :term/name ?al]]]
    '#{["svc.auth" "reading deps.clj:4"]}]
   ['[[:find ?how ?by :where [?p :prop/a-id "term:svc.api"] [?p :proposition/how ?how] [?p :proposition/by ?by]]]
    '#{[:declared "jp"]}]
   ['[[:find [?lbl ...] :in $ ?rel :where [?p :prop/r ?rel] [?p :prop/a ?a] [?a :entity/label ?lbl]] "depends-on"]
    '#{"svc.auth" "svc.api"}]
   ['[[:find ?name . :where [?e :entity/types "Service"] [?e :term/name ?name]]]
    '"svc.api"]
   ['[[:find [?doc] :where [?e :plugin/name "graph"] [?e :plugin/doc ?doc]]]
    '#{"Graph queries"}]
   ['[[:find ?t :where [?e :term/name ?t] (not [?e :entity/types _])]]
    '#{["y"] ["ana"] ["open"] ["guide.md"] ["Item"] ["Part"] ["cuenta"] ["svc.auth"] ["lib"] ["Panel"] ["core"] ["x"] ["db.users"] ["doc"] ["z"] ["Service"] ["w"] ["task"] ["item-a"] ["web"]}]
   ['[[:find ?t ?len :where [?e :term/name ?t] [(str/includes? ?t "auth")] [(count ?t) ?len]]]
    '#{["svc.auth" 8]}]
   [['[:find ?from ?to :in $ % :where [?a :term/name "svc.api"] (reach ?a ?b) [?a :term/name ?from] [?b :term/name ?to]] reach]
    '#{["svc.api" "db.users"] ["svc.api" "svc.auth"] ["svc.api" "Service"]}]
   ['[[:find ?n :where [?e :entity/types "Service"] [?e :term/name ?n]]]
    '#{["svc.api"]}]
   ['[[:find ?a ?v :where [?p :prop/b ?b] [?b :literal/datatype "xsd:date"] [?b :literal/lexical ?v] [?p :prop/a ?ae] [?ae :term/name ?a]]]
    '#{["ana" "2026-11-30"]}]
   ['[[:find ?a ?v :in $ ?lang :where [?b :literal/lang ?lang] [?b :literal/lexical ?v] [?p :prop/b ?b] [?p :prop/a ?ae] [?ae :term/name ?a]] "es"]
    '#{["ana" "creadora"]}]
   ['[[:find ?t :where [_ :literal/datatype ?t]]]
    '#{["xsd:date"]}]
   ['[[:find (count ?p) . :where [?p :prop/r _]]]
    '21]
   ['[[:find ?r (count ?p) :where [?p :prop/r ?r]]]
    '#{["vocab.dcterms/title" 1] ["isa" 1] ["rel" 1] ["ext.onto/widget-title" 1] ["app/depends_on" 1] ["note.model/status" 1] ["depends-on" 3] ["x" 1] ["demo.hooks/cuenta-de" 1] ["app.core/depends-on" 1] ["lifecycle/check" 1] ["born" 1] ["vocab.dcterms/requires" 2] ["demo/explica" 1] ["name" 1] ["demo.model/has-title" 1] ["project.model/depends-on" 1] ["vocab.rdfs/subClassOf" 1]}]
   ['[[:find (count ?p) . :where [?p :prop/r "none"]]]
    'nil]
   ['[[:find ?r (count ?p) :where [?p :prop/r "none"] [?p :prop/r ?r]]]
    '#{}]
   ['[[:find [?p ...] :where [?p :prop/r "x"]]]
    '#{"prop:<x y z>"}]
   ;; typed-document, views, kimun packages and resources
   ['[[:find ?f ?s :where [?p :prop/r "note.model/status"] [?p :prop/a ?a] [?a :anchor/path ?f] [?p :prop/b ?b] [?b :term/name ?s]]]
    '#{["notes/note-beta.md" "open"]}]
   ['[[:find [?bid ...] :where [?p :prop/r "vocab.dcterms/requires"] [?p :prop/a-id "anchor:notes/note-beta.md"] [?p :prop/b-id ?bid]]]
    '#{"term:svc.api"}]
   ['[[:find [?s ...] :where [?p :prop/r "note.model/status"] [?p :prop/a-id "anchor:notes/note-beta.md"] [?p :prop/b ?b] [?b :term/name ?s]]]
    '#{"open"}]
   ['[[:find ?n ?r :where [?p :prop/r ?r] [?p :prop/a ?e] [?e :term/name ?n]]]
    '#{["svc.auth" "depends-on"] ["ana" "born"] ["x" "app/depends_on"] ["item-a" "lifecycle/check"] ["Part" "vocab.rdfs/subClassOf"] ["x" "demo/explica"] ["w" "ext.onto/widget-title"] ["web" "app.core/depends-on"] ["task" "vocab.dcterms/requires"] ["svc.api" "depends-on"] ["doc" "demo.model/has-title"] ["cuenta" "demo.hooks/cuenta-de"] ["ana" "name"] ["y" "x"] ["web" "project.model/depends-on"] ["x" "rel"] ["svc.api" "isa"]}]
   ;; one per shape for the rest of the language: id constants in an entity or
   ;; reference position, ids as inputs, attribute variables, aggregates, :in forms
   ['[[:find ?l :where ["term:svc.api" :entity/label ?l]]]
    '#{["svc.api"]}]
   ['[[:find ?r :where [?p :prop/a "term:svc.api"] [?p :prop/r ?r]]]
    '#{["isa"] ["depends-on"]}]
   ['[[:find ?r :in $ ?a :where [?p :prop/a ?a] [?p :prop/r ?r]] "term:svc.api"]
    '#{["isa"] ["depends-on"]}]
   ['[[:find ?a ?v :where ["term:svc.api" ?a ?v]]]
    '#{[:entity/types "Service"] [:term/name "svc.api"] [:term/ancestor "svc"] [:entity/kind :term] [:entity/id "term:svc.api"] [:entity/label "svc.api"]}]
   ['[[:find ?e ?a :where [?e ?a "svc.api"]]]
    '#{["term:svc.api" :entity/label] ["term:svc.api" :term/name]}]
   ['[[:find ?a :where [?e :term/name "svc.api"] [?e ?a]]]
    '#{[:term/ancestor] [:entity/kind] [:entity/id] [:entity/types] [:entity/label] [:term/name]}]
   ['[[:find ?e :where [?e :entity/kind :anchor]]]
    '#{["anchor:notes/note-beta.md"] ["anchor:docs/arch.md:[[\"API\"]]"]}]
   ['[[:find ?e ?l :where [?e :prop/at-line 3] [?e :entity/label ?l]]]
    '#{["prop:<depends-on svc.api svc.auth>" "(depends-on term:svc.api term:svc.auth)"] ["prop:<depends-on svc.api docs/arch.md>" "(depends-on term:svc.api anchor:docs/arch.md:[[\"API\"]])"]}]
   ['[[:find ?r (avg ?l) :where [?p :prop/r ?r] [?p :prop/at-line ?l]]]
    '#{["depends-on" 7/2]}]
   ['[[:find ?n :where [?e :term/name ?n] [_ :prop/a ?e]]]
    '#{["y"] ["svc.api"] ["ana"] ["Part"] ["cuenta"] ["svc.auth"] ["x"] ["doc"] ["w"] ["task"] ["item-a"] ["web"]}]
   ['[[:find ?r :in $ [?r ...] :where [?p :prop/r ?r]] ["depends-on" "born" "none"]]
    '#{["born"] ["depends-on"]}]
   ['[[:find ?r ?b :in $ [?r ?b] :where [?p :prop/r ?r] [?p :prop/b ?b]] ["depends-on" "term:db.users"]]
    '#{["depends-on" "term:db.users"]}]
   ['[[:find ?p . :in $ ?s :where [?p :prop/r ?s]] nil]
    'nil]
   ['[[:find [?p ...] :in $ [?s ...] :where [?p :prop/r ?s]] []]
    '#{}]
   ['[[:find ?n ?u :where [?e :term/name ?n] [(str/upper-case ?n) ?u] [(str/starts-with? ?n "svc")]]]
    '#{["svc.auth" "SVC.AUTH"] ["svc.api" "SVC.API"]}]
   ['[[:find ?n :where [?e :term/name ?n] [(re-find #"^svc\." ?n)]]]
    '#{["svc.api"] ["svc.auth"]}]
   ['[[:find ?n ?k :where [?e :term/name ?n] [(get {"web" 1} ?n) ?k]]]
    '#{["web" 1]}]
   ['[[:find ?n :where [?e :term/name ?n] [(contains? #{"web" "core"} ?n)] [(not= ?n "core")]]]
    '#{["web"]}]
   ;; not and rules
   ['[[:find ?n :where [?e :term/name ?n] (not [?p :prop/a ?e] [?p :prop/r "depends-on"])]]
    '#{["y"] ["ana"] ["open"] ["guide.md"] ["Item"] ["Part"] ["cuenta"] ["lib"] ["Panel"] ["core"] ["x"] ["db.users"] ["doc"] ["z"] ["Service"] ["w"] ["task"] ["item-a"] ["web"]}]
   [['[:find ?x :in $ % :where (kind ?x :anchor)] '[[(kind ?e ?k) [?e :entity/kind ?k]]]]
    '#{["anchor:notes/note-beta.md"] ["anchor:docs/arch.md:[[\"API\"]]"]}]
   [['[:find ?n :in $ % :where [?e :term/name ?n] (not (source ?e))] '[[(source ?e) [?p :prop/a ?e] (not [?p :prop/r "rel"])]]]
    '#{["open"] ["guide.md"] ["Item"] ["lib"] ["Panel"] ["core"] ["db.users"] ["z"] ["Service"]}]
   ;; every aggregate over values that exist
   ['[[:find (sum ?n) (min ?n) (max ?n) (count-distinct ?n) :where [?p :prop/at-line ?n]]]
    '#{[7 3 4 2]}]
   ['[[:find (sum ?n) (count ?p) :where [?p :prop/at-line ?n]]]
    '#{[10 3]}]
   ['[[:find ?r (distinct ?n) :where [?p :prop/r ?r] [?p :prop/at-line ?n]]]
    '#{["depends-on" #{4 3}]}]
   ['[[:find (min ?t) (max ?t) (count ?e) :where [?e :term/name ?t]]]
    '#{["Item" "z" 21]}]
   ;; find tuples and what a binding does with what is already bound
   ['[[:find [?n ?k] :where [?e :term/name ?n] [?e :entity/kind ?k] [(= ?n "web")]]]
    '#{"web" :term}]
   ['[[:find ?n ?b :where [?e :term/name ?n] [(nil? ?n) ?b]]]
    '#{["web" false] ["item-a" false] ["doc" false] ["Panel" false] ["svc.api" false] ["x" false] ["y" false] ["db.users" false] ["Part" false] ["Item" false] ["ana" false] ["Service" false] ["cuenta" false] ["svc.auth" false] ["core" false] ["w" false] ["lib" false] ["task" false] ["open" false] ["guide.md" false] ["z" false]}]
   ['[[:find ?r :where [?p :prop/r ?r] [?p :prop/seq ?s] [(inc 0) ?s]]]
    '#{["depends-on"]}]
   ['[[:find ?a ?c :in $ [?a _] :where [?p :prop/r ?a] [?p :prop/context ?c]] ["depends-on" 1]]
    '#{["depends-on" "app"]}]
   ;; the hierarchy
   ['[[:find ?x :where (subclass* ?x ?x)]]
    '#{["y"] ["svc.api"] ["ana"] ["open"] ["guide.md"] ["Item"] ["Part"] ["cuenta"] ["svc.auth"] ["lib"] ["Panel"] ["core"] ["x"] ["db.users"] ["doc"] ["z"] ["Service"] ["w"] ["task"] ["item-a"] ["web"]}]
   ['[[:find ?n :where [?e :term/name ?n] [(subclass* ?n "svc")]]]
    '#{["svc.api"] ["svc.auth"]}]
   ['[[:find ?n :where [?e :term/name ?n] (subclass* ?n "Item")]]
    '#{["Item"] ["Part"]}]
   ['[[:find ?sup :where (subclass* "Part" ?sup)]]
    '#{["Item"] ["Part"]}]
   ['[[:find ?sub ?sup :where (subclass* ?sub ?sup)]]
    '#{["Panel" "Panel"] ["guide.md" "guide.md"] ["w" "w"] ["Part" "Item"] ["svc.api" "svc.api"] ["cuenta" "cuenta"] ["ana" "ana"] ["svc.auth" "svc"] ["z" "z"] ["guide.md" "guide"] ["web" "web"] ["db.users" "db"] ["task" "task"] ["x" "x"] ["Item" "Item"] ["Service" "Service"] ["doc" "doc"] ["lib" "lib"] ["item-a" "item-a"] ["Part" "Part"] ["svc.api" "svc"] ["svc.auth" "svc.auth"] ["core" "core"] ["open" "open"] ["db.users" "db.users"] ["y" "y"]}]
   ['[[:find ?r :where [?p :prop/r ?r] [(subclass* ?r "vocab")]]]
    '#{["vocab.dcterms/requires"] ["vocab.dcterms/title"] ["vocab.rdfs/subClassOf"]}]
   ['[[:find ?n :where [?e :term/name ?n] [(types/matches-term? "Item" false ?n)]]]
    '#{["Item"] ["Part"]}]
   ['[[:find ?n :where [?e :term/name ?n] [(types/matches-term? "Item" true ?n)]]]
    '#{["Item"]}]
   ])

(def ^:private names
  (into {}
        (for [{:keys [id r a b]} (:propositions sample)]
          [id (str "<" r " " (or (:term a) (:path (:anchor a)) a) " "
                   (or (:term b) (:literal b) (:path (:anchor b)) b) ">")])))

(defn- readable
  "`answer` with every proposition id as `<relation a b>`."
  [answer]
  (walk/postwalk (fn [v]
                   (if (string? v)
                     (reduce (fn [s [id n]] (str/replace s id n)) v names)
                     v))
                 answer))

(defn- outcome
  "What `q` answers over `view`, a collection as a set; an error as its `:type`."
  [view [query & inputs]]
  (try (let [v (apply gq/q view query inputs)]
         (readable (if (sequential? v) [:answer (set v)] [:answer v])))
       (catch Exception e
         [:error (:type (ex-data e))])))

(def ^:private differences
  "Where the answer differs from the evaluator graph-query replaced, and why."
  [{:why ":with is applied: a sum keeps the repeated values"
    :query '[[:find (sum ?l) . :with ?p :where [?p :prop/at-line ?l]]]
    :now [:answer 10]}
   {:why "`or` is a rule the former evaluator did not know"
    :query '[[:find ?r :where [?p :prop/r ?r] (or [?p :prop/context "app"] [?p :proposition/how :observed])]]
    :now [:answer #{["depends-on"]}]}
   {:why "`or-join`, likewise"
    :query '[[:find ?r :where [?p :prop/r ?r] (or-join [?p] [?p :prop/context "app"] (and [?p :prop/a ?a] [?a :term/name "ana"]))]]
    :now [:answer #{["depends-on"] ["born"] ["name"]}]}
   {:why "`not-join`, likewise"
    :query '[[:find ?n :where [?e :term/name ?n] [?p :prop/a ?e] (not-join [?e] [?q :prop/b ?e])]]
    :now :answer}
   {:why "`<` between a string and a number answers instead of throwing"
    :query '[[:find ?n :where [?e :term/name ?n] [(< ?n 1)]]]
    :now :answer}
   {:why "a variable of :find that nothing binds: was #{[nil]}"
    :query '[[:find ?x]]
    :now [:error :datalog/unbound-var]}
   {:why "a nil or missing input that no data pattern names is refused"
    :query '[[:find ?n :in $ ?s :where [?e :term/name ?n] [(nil? ?s)]] nil]
    :now [:error :datalog/invalid-in]}
   {:why "the *-edn attributes are not in the view"
    :query '[[:find ?x :where [?p :prop/edn ?x]]]
    :now [:answer #{}]}
   {:why "a bare symbol in a pattern matched nothing; it is refused"
    :query '[[:find ?p :where [?p :prop/a svc.api]]]
    :now [:error :datalog/invalid-clause]}
   {:why "a `not` of nothing bound before it is refused"
    :query '[[:find ?r :where (not [?x :prop/r "none"]) [?p :prop/r ?r]]]
    :now [:error :datalog/invalid-clause]}
   {:why "a predicate nobody knows is refused even when no row reaches it"
    :query '[[:find ?p :where [?p :prop/r "none"] [(bogus ?p)]]]
    :now [:error :datalog/unknown-predicate]}])

(def ^:private refused
  "Queries that raise, with the `:type` they raise."
  [[['[:find ?p :where (bogus ?p)]] :datalog/unknown-rule]
   [['[:find ?p :where [?p :prop/r _] [(bogus ?p)]]] :datalog/unknown-predicate]
   [['[:find ?p :where [?p :prop/r ?r] [(= ?z ?r)]]] :datalog/unbound-var]
   [['[:find ?p :in $ {?a ?b} :where [?p :prop/r _]] 1] :datalog/invalid-in]
   [["[:find ?p :where [?p :prop/r _]]"] :datalog/invalid-query]
   [[[:find] [:where ['?p :prop/r '_]]] :datalog/invalid-query]
   ;; an attribute nobody has is a misspelt one, not an empty answer
   [['[:find (sum ?n) (min ?n) (max ?n) (count-distinct ?n) :where [?p :n ?n]]] :datalog/unknown-attribute]
   [['[:find (sum ?n) (count ?p) :where [?p :n ?n]]] :datalog/unknown-attribute]
   [['[:find ?r (distinct ?n) :where [?p :prop/r ?r] [?p :n ?n]]] :datalog/unknown-attribute]
   [['[:find ?e :where [?e :type "term"]]] :datalog/unknown-attribute]])

(def ^:private pulls
  "`[pattern eid answer]`."
  [
   ['[*] [:entity/id "term:svc.api"]
    '{:entity/id "term:svc.api", :entity/kind :term, :entity/label "svc.api", :entity/types ["Service"], :term/ancestor ["svc"], :term/name "svc.api"}]
   ['[*] "term:svc.api"
    '{:entity/id "term:svc.api", :entity/kind :term, :entity/label "svc.api", :entity/types ["Service"], :term/ancestor ["svc"], :term/name "svc.api"}]
   ['[*] "prop:fb65c22e01ccf7bcfe8c0a183f3a5e41ee740cca61cfdd57b4a46c7488279242"
    '{:entity/id "prop:<isa svc.api Service>", :entity/kind :proposition, :entity/label "(isa term:svc.api term:Service)", :prop/a "term:svc.api", :prop/a-id "term:svc.api", :prop/b "term:Service", :prop/b-id "term:Service", :prop/id "<isa svc.api Service>", :prop/r "isa", :prop/seq 0, :proposition/how :declared}]
   ['[*] [:prop/id "fb65c22e01ccf7bcfe8c0a183f3a5e41ee740cca61cfdd57b4a46c7488279242"]
    '{:entity/id "prop:<isa svc.api Service>", :entity/kind :proposition, :entity/label "(isa term:svc.api term:Service)", :prop/a "term:svc.api", :prop/a-id "term:svc.api", :prop/b "term:Service", :prop/b-id "term:Service", :prop/id "<isa svc.api Service>", :prop/r "isa", :prop/seq 0, :proposition/how :declared}]
   ['[*] [:term/name "ana"]
    '{:entity/id "term:ana", :entity/kind :term, :entity/label "ana", :term/name "ana"}]
   ['[*] [:plugin/name "graph"]
    '{:plugin/doc "Graph queries", :plugin/name "graph"}]
   ['[*] "rel:depends-on"
    '{:rel/doc "A depends on B", :rel/local "depends-on", :rel/name "depends-on"}]
   ['[:term/name :entity/types :anchor/path] "term:svc.api"
    '{:entity/types ["Service"], :term/name "svc.api"}]
   ['[:anchor/path] "anchor:docs/arch.md:[[\"API\"]]"
    '{:anchor/path "docs/arch.md"}]
   ['[*] "term:nobody"
    'nil]
   ['[*] [:entity/id "term:nobody"]
    'nil]
   ['[*] [:no/attr 1]
    'nil]
   ])

(deftest answers-of-the-repository-queries
  (let [view (gq/open)]
    (try
      (gq/refresh! view sample)
      (testing "queries"
        (doseq [[q expected] queries]
          (is (= [:answer expected] (outcome view q)) (pr-str (first q)))))
      (testing "where the former evaluator answered otherwise"
        (doseq [{:keys [why query now]} differences
                :let [got (outcome view query)]]
          (if (keyword? now)
            (is (= now (first got)) why)
            (is (= now got) why))))
      (testing "refused"
        (doseq [[q type] refused]
          (is (= [:error type] (outcome view q)) (pr-str (first q)))))
      (testing "pulls"
        (doseq [[pattern eid expected] pulls]
          (is (= expected (readable (gq/pull view pattern eid))) (pr-str pattern eid))))
      (finally (gq/close! view)))))
