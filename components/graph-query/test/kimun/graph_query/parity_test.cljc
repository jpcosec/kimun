(ns kimun.graph-query.parity-test
  "The queries of the repository (tests, docs, resources and packages; one per
   shape for those built in code), answered by `kimun.query.datalog` and by
   graph-query over the same db. Every difference is written here one by one."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.query.interface.datalog :as datalog]))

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
  "`[query & inputs]`; both answer the same."
  [;; literal in bases/cli, bases/mcp
   '[[:find ?a ?b :where [?p :prop/r "app.core/depends-on"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]]]
   '[[:find ?n :where [?p :prop/r "ext.onto/widget-title"] [?p :prop/a ?a] [?a :term/name ?n]]]
   '[[:find ?b :where [?p :prop/r "project.model/depends-on"] [?p :prop/a ?a] [?a :term/name "web"] [?p :prop/b ?be] [?be :term/name ?b]]]
   '[[:find ?p :where [?p :prop/r "demo.hooks/cuenta-de"]]]
   '[[:find ?p :where [?p :prop/r "no-existe"]]]
   '[[:find ?t . :in $ ?subject :where [?t :term/name ?subject]] "web"]
   '[[:find ?p . :in $ ?subject :where [?p :prop/a-id ?subject]] "term:cuenta"]
   '[[:find [?t ...] :where [?p :prop/r "demo.model/has-title"] [?p :prop/b ?b] [?b :entity/label ?t]]]
   '[[:find ?e :where [?e :prop/r "rel"]]]
   ;; action, scxml hooks and conditions
   '[[:find ?n :where [?e :hook/name ?n]]]
   '[[:find ?p :where [?p :prop/r "demo/explica"]]]
   '[[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t]] "svc.api"]
   '[[:find ?p :in $ ?subject :where [?p :prop/r ?subject]] "depends-on"]
   '[{:find [?p] :in [$ ?subject] :where [[?p :prop/r ?subject]]} "x"]
   '[[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r "lifecycle/check"]] "item-a"]
   ;; database, package-contract, project-session, session
   '[[:find ?id :where [?p :prop/r _] [?p :prop/id ?id]]]
   '[[:find ?id . :where [?p :prop/source-file "deps.clj"] [?p :prop/r "born"] [?p :prop/id ?id]]]
   '[[:find [?id ...] :where [?p :prop/r _] [?p :prop/id ?id]]]
   '[[:find [?a ...] :where [?p :prop/r "app/depends_on"] [?p :prop/a-id ?a]]]
   '[[:find ?p :where [?p :prop/r _]]]
   '[[:find [?a ...] :where [?p :prop/r "rel"] [?p :prop/a-id ?a]]]
   '[[:find ?t :where [?p :prop/b ?b] [?b :entity/id ?t]]]
   '[[:find [?t ...] :where [?p :prop/b ?b] [?b :term/name ?t] [?p :prop/r "depends-on"]]]
   '[[:find ?v :where [?b :literal/lang "es"] [?b :literal/lexical ?v]]]
   ;; query
   '[[:find ?al ?by :where [?p :proposition/how :observed] [?p :proposition/by ?by] [?p :prop/a ?a] [?a :term/name ?al]]]
   '[[:find ?how ?by :where [?p :prop/a-id "term:svc.api"] [?p :proposition/how ?how] [?p :proposition/by ?by]]]
   '[[:find [?lbl ...] :in $ ?rel :where [?p :prop/r ?rel] [?p :prop/a ?a] [?a :entity/label ?lbl]] "depends-on"]
   '[[:find ?name . :where [?e :entity/types "Service"] [?e :term/name ?name]]]
   '[[:find [?doc] :where [?e :plugin/name "graph"] [?e :plugin/doc ?doc]]]
   '[[:find ?t :where [?e :term/name ?t] (not [?e :entity/types _])]]
   '[[:find ?t ?len :where [?e :term/name ?t] [(str/includes? ?t "auth")] [(count ?t) ?len]]]
   ['[:find ?from ?to :in $ % :where [?a :term/name "svc.api"] (reach ?a ?b) [?a :term/name ?from] [?b :term/name ?to]] reach]
   '[[:find ?n :where [?e :entity/types "Service"] [?e :term/name ?n]]]
   '[[:find ?a ?v :where [?p :prop/b ?b] [?b :literal/datatype "xsd:date"] [?b :literal/lexical ?v] [?p :prop/a ?ae] [?ae :term/name ?a]]]
   '[[:find ?a ?v :in $ ?lang :where [?b :literal/lang ?lang] [?b :literal/lexical ?v] [?p :prop/b ?b] [?p :prop/a ?ae] [?ae :term/name ?a]] "es"]
   '[[:find ?t :where [_ :literal/datatype ?t]]]
   '[[:find (count ?p) . :where [?p :prop/r _]]]
   '[[:find ?r (count ?p) :where [?p :prop/r ?r]]]
   '[[:find (sum ?n) (min ?n) (max ?n) (count-distinct ?n) :where [?p :n ?n]]]
   '[[:find (sum ?n) (count ?p) :where [?p :n ?n]]]
   '[[:find ?r (distinct ?n) :where [?p :prop/r ?r] [?p :n ?n]]]
   '[[:find (count ?p) . :where [?p :prop/r "none"]]]
   '[[:find ?r (count ?p) :where [?p :prop/r "none"] [?p :prop/r ?r]]]
   '[[:find [?p ...] :where [?p :prop/r "x"]]]
   ;; typed-document, views, kimun packages and resources
   '[[:find ?f ?s :where [?p :prop/r "note.model/status"] [?p :prop/a ?a] [?a :anchor/path ?f] [?p :prop/b ?b] [?b :term/name ?s]]]
   '[[:find [?bid ...] :where [?p :prop/r "vocab.dcterms/requires"] [?p :prop/a-id "anchor:notes/note-beta.md"] [?p :prop/b-id ?bid]]]
   '[[:find [?s ...] :where [?p :prop/r "note.model/status"] [?p :prop/a-id "anchor:notes/note-beta.md"] [?p :prop/b ?b] [?b :term/name ?s]]]
   '[[:find ?e :where [?e :type "term"]]]
   '[[:find ?n ?r :where [?p :prop/r ?r] [?p :prop/a ?e] [?e :term/name ?n]]]
   ;; one per shape for the rest of the language: id constants in an entity or
   ;; reference position, ids as inputs, attribute variables, aggregates, :in forms
   '[[:find ?l :where ["term:svc.api" :entity/label ?l]]]
   '[[:find ?r :where [?p :prop/a "term:svc.api"] [?p :prop/r ?r]]]
   '[[:find ?r :in $ ?a :where [?p :prop/a ?a] [?p :prop/r ?r]] "term:svc.api"]
   '[[:find ?a ?v :where ["term:svc.api" ?a ?v]]]
   '[[:find ?e ?a :where [?e ?a "svc.api"]]]
   '[[:find ?a :where [?e :term/name "svc.api"] [?e ?a]]]
   '[[:find ?e :where [?e :entity/kind :anchor]]]
   '[[:find ?e ?l :where [?e :prop/at-line 3] [?e :entity/label ?l]]]
   '[[:find ?r (avg ?l) :where [?p :prop/r ?r] [?p :prop/at-line ?l]]]
   '[[:find ?n :where [?e :term/name ?n] [_ :prop/a ?e]]]
   '[[:find ?r :in $ [?r ...] :where [?p :prop/r ?r]] ["depends-on" "born" "none"]]
   '[[:find ?r ?b :in $ [?r ?b] :where [?p :prop/r ?r] [?p :prop/b ?b]] ["depends-on" "term:db.users"]]
   '[[:find ?p . :in $ ?s :where [?p :prop/r ?s]] nil]
   '[[:find [?p ...] :in $ [?s ...] :where [?p :prop/r ?s]] []]
   '[[:find ?n ?u :where [?e :term/name ?n] [(str/upper-case ?n) ?u] [(str/starts-with? ?n "svc")]]]
   '[[:find ?n :where [?e :term/name ?n] [(re-find #"^svc\." ?n)]]]
   '[[:find ?n ?k :where [?e :term/name ?n] [(get {"web" 1} ?n) ?k]]]
   '[[:find ?n :where [?e :term/name ?n] [(contains? #{"web" "core"} ?n)] [(not= ?n "core")]]]
   ;; not and rules
   '[[:find ?n :where [?e :term/name ?n] (not [?p :prop/a ?e] [?p :prop/r "depends-on"])]]
   ['[:find ?x :in $ % :where (kind ?x :anchor)] '[[(kind ?e ?k) [?e :entity/kind ?k]]]]
   ['[:find ?n :in $ % :where [?e :term/name ?n] (not (source ?e))] '[[(source ?e) [?p :prop/a ?e] (not [?p :prop/r "rel"])]]]
   ;; every aggregate over values that exist
   '[[:find (sum ?n) (min ?n) (max ?n) (count-distinct ?n) :where [?p :prop/at-line ?n]]]
   '[[:find (sum ?n) (count ?p) :where [?p :prop/at-line ?n]]]
   '[[:find ?r (distinct ?n) :where [?p :prop/r ?r] [?p :prop/at-line ?n]]]
   '[[:find (min ?t) (max ?t) (count ?e) :where [?e :term/name ?t]]]
   ;; find tuples and what a binding does with what is already bound
   '[[:find [?n ?k] :where [?e :term/name ?n] [?e :entity/kind ?k] [(= ?n "web")]]]
   '[[:find ?n ?b :where [?e :term/name ?n] [(nil? ?n) ?b]]]
   '[[:find ?r :where [?p :prop/r ?r] [?p :prop/seq ?s] [(inc 0) ?s]]]
   '[[:find ?a ?c :in $ [?a _] :where [?p :prop/r ?a] [?p :prop/context ?c]] ["depends-on" 1]]
   ;; the hierarchy
   '[[:find ?x :where (subclass* ?x ?x)]]
   '[[:find ?n :where [?e :term/name ?n] [(subclass* ?n "svc")]]]
   '[[:find ?n :where [?e :term/name ?n] (subclass* ?n "Item")]]
   '[[:find ?sup :where (subclass* "Part" ?sup)]]
   '[[:find ?sub ?sup :where (subclass* ?sub ?sup)]]
   '[[:find ?r :where [?p :prop/r ?r] [(subclass* ?r "vocab")]]]
   '[[:find ?n :where [?e :term/name ?n] [(types/matches-term? "Item" false ?n)]]]
   '[[:find ?n :where [?e :term/name ?n] [(types/matches-term? "Item" true ?n)]]]])

(defn- outcome
  "What `f` answers, a collection as a set; an error as its `:type`."
  [f]
  (try (let [v (f)]
         (if (sequential? v) [:answer (set v)] [:answer v]))
       (catch Exception e
         [:error (:type (ex-data e))])))

(defn- both [view [query & inputs]]
  [(outcome #(apply datalog/datalog-q sample query inputs))
   (outcome #(apply gq/q view query inputs))])

(def ^:private differences
  "Everything that does not answer the same, and why."
  [{:why ":with is applied: a sum keeps the repeated values"
    :query '[[:find (sum ?l) . :with ?p :where [?p :prop/at-line ?l]]]
    :before [:answer 7] :now [:answer 10]}
   {:why "`or` is a rule the evaluator does not know"
    :query '[[:find ?r :where [?p :prop/r ?r] (or [?p :prop/context "app"] [?p :proposition/how :observed])]]
    :before [:error :datalog/unknown-rule] :now [:answer #{["depends-on"]}]}
   {:why "`or-join`, likewise"
    :query '[[:find ?r :where [?p :prop/r ?r] (or-join [?p] [?p :prop/context "app"] (and [?p :prop/a ?a] [?a :term/name "ana"]))]]
    :before [:error :datalog/unknown-rule] :now [:answer #{["depends-on"] ["born"] ["name"]}]}
   {:why "`not-join`, likewise"
    :query '[[:find ?n :where [?e :term/name ?n] [?p :prop/a ?e] (not-join [?e] [?q :prop/b ?e])]]
    :before [:error :datalog/unknown-rule] :now :answer}
   {:why "`<` between a string and a number answers instead of throwing"
    :query '[[:find ?n :where [?e :term/name ?n] [(< ?n 1)]]]
    :before [:error nil] :now :answer}
   {:why "a variable of :find that nothing binds: was #{[nil]}"
    :query '[[:find ?x]]
    :before [:answer #{[nil]}] :now [:error :datalog/unbound-var]}
   {:why "a nil or missing input that no data pattern names is refused"
    :query '[[:find ?n :in $ ?s :where [?e :term/name ?n] [(nil? ?s)]] nil]
    :before :answer :now [:error :datalog/invalid-in]}
   {:why "the *-edn attributes are not in the view"
    :query '[[:find ?x :where [?p :prop/edn ?x]]]
    :before :answer :now [:answer #{}]}
   {:why "a bare symbol in a pattern matched nothing; it is refused"
    :query '[[:find ?p :where [?p :prop/a svc.api]]]
    :before [:answer #{}] :now [:error :datalog/invalid-clause]}
   {:why "a `not` of nothing bound before it is refused"
    :query '[[:find ?r :where (not [?x :prop/r "none"]) [?p :prop/r ?r]]]
    :before :answer :now [:error :datalog/invalid-clause]}
   {:why "a predicate nobody knows is refused even when no row reaches it"
    :query '[[:find ?p :where [?p :prop/r "none"] [(bogus ?p)]]]
    :before [:answer #{}] :now [:error :datalog/unknown-predicate]}])

(deftest same-answers-as-the-evaluator
  (let [view (gq/open)]
    (try
      (gq/refresh! view sample)
      (doseq [q queries
              :let [[before now] (both view q)]]
        (is (= before now) (pr-str (first q))))
      (testing "both refuse an unknown rule and an unknown predicate"
        (doseq [q '[[[:find ?p :where (bogus ?p)]]
                    [[:find ?p :where [?p :prop/r _] [(bogus ?p)]]]
                    [[:find ?p :where [?p :prop/r ?r] [(= ?z ?r)]]]
                    [[:find ?p :in $ {?a ?b} :where [?p :prop/r _]] 1]
                    ["[:find ?p :where [?p :prop/r _]]"]
                    [[:where [?p :prop/r _]]]]
                :let [[before now] (both view q)]]
          (is (and (= :error (first before)) (= before now)) (pr-str (first q) before now))))
      (finally (gq/close! view)))))

(deftest every-difference-is-written
  (let [view (gq/open)
        like (fn [expected got]
               (if (keyword? expected) (= expected (first got)) (= expected got)))]
    (try
      (gq/refresh! view sample)
      (doseq [{:keys [why query before now]} differences
              :let [[a b] (both view query)]]
        (is (like before a) (str why " — evaluator: " (pr-str a)))
        (is (like now b) (str why " — view: " (pr-str b))))
      (finally (gq/close! view)))))

(deftest same-pulls-as-the-evaluator
  (let [view (gq/open)
        index (datalog/db-indexes sample)
        drop-edn (fn [m] (when m (into {} (remove (fn [[k _]] (re-find #"-edn$|/edn$" (str k)))) m)))
        prop (str "prop:" (:id (first (:propositions sample))))]
    (try
      (gq/refresh! view sample)
      (doseq [[pattern eid] [['[*] [:entity/id "term:svc.api"]]
                             ['[*] "term:svc.api"]
                             ['[*] prop]
                             ['[*] [:prop/id (:id (first (:propositions sample)))]]
                             ['[*] [:term/name "ana"]]
                             ['[*] [:plugin/name "graph"]]
                             ['[*] "rel:depends-on"]
                             ['[:term/name :entity/types :anchor/path] "term:svc.api"]
                             ['[*] "term:nobody"]
                             ['[*] [:entity/id "term:nobody"]]
                             ['[*] [:no/attr 1]]]]
        (is (= (drop-edn (datalog/pull-with-indexes index pattern eid)) (gq/pull view pattern eid))
            (pr-str pattern eid)))
      (finally (gq/close! view)))))
