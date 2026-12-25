(ns kimun.project-session.parity-test
  "The declaration language has two evaluators: `kimun.declaration` (readings, recipes,
   `declare read`) and `kimun.session` (the live db). This test gives both the same text: they
   must agree wherever they agree today, and `known-differences` records what each one answers
   where they do not, without choosing (docs/v2/drafts/analisis-declaraciones-y-lectores-db.md)."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.declaration.interface :as declaration]
            [kimun.host.interface :as host]
            [kimun.project-session.core :as project-session]
            [kimun.session.interface.session :as session]))

(def ^:private proposition-keys
  [:id :r :a :b :context :at :how :by :reason :replaces :also-at])

(defn- by-id [propositions]
  (into {} (map (juxt :id #(select-keys % proposition-keys))) propositions))

(defn- error-type
  "The `:type` of the innermost typed error in the cause chain of `e`."
  [e]
  (last (keep #(:type (ex-data %)) (take-while some? (iterate ex-cause e)))))

(defn- attempt
  "The value of `f`, or the `:type` of the error it raises."
  [f]
  (try (f) (catch Throwable e (error-type e))))

(defn- declared
  "What `kimun.declaration` reads from `sources`: `{:contexts #{…} :results […]}`."
  [sources]
  (let [results (declaration/read-project host/host sources {:eval-cache (atom {})})]
    {:contexts (into #{} (map :context) results) :results results}))

(defn- live-db
  "The db `kimun.session` builds from `sources`."
  [sources]
  (:db (session/snapshot (session/open {:sources sources}))))

(defn- in-contexts [contexts entries]
  (filter #(contains? contexts (:context %)) entries))

(defn- registered
  "`{name entry}` of `entries` reduced to what both evaluators keep; `:how` and `:by` differ
   (`definitions-inherit-the-provenance-of-the-ns-only-in-session`)."
  [entries]
  (into {} (map (fn [e] [[(:plugin e) (:name e)] (select-keys e [:doc :spec :context :at])])) entries))

(defn- check-same
  "Both evaluators read the same propositions and the same named definitions in `sources`."
  [sources]
  (let [{:keys [contexts results]} (declared sources)
        db (live-db sources)]
    (is (= (by-id (mapcat :propositions results))
           (by-id (in-contexts contexts (:propositions db)))))
    (doseq [k [:types :plugins :commands :views :projections :hooks]]
      (testing k
        (is (= (registered (mapcat (comp vals k) results))
               (registered (in-contexts contexts (vals (get db k))))))))
    (testing :relations
      (is (= (into {} (for [{:keys [context relations]} results, [r {:keys [doc kind]}] relations]
                        [(str context "/" r) [doc kind]]))
             (into {} (for [{:keys [relation doc kind]} (in-contexts contexts (vals (:relations db)))]
                        [relation [doc kind]])))))))

(deftest this-projects-declarations-read-the-same
  (let [sources (project-session/project-sources ".")]
    (is (seq sources))
    (check-same sources)))

(def ^:private every-form
  "One use of each form of the language, over two files."
  [{:file "base.clj"
    :text (str/join "\n"
                    ["(ns base)"
                     "(relation dep \"A depends on B.\")"
                     "(relation label \"A is called B.\" {:kind :datatype})"
                     "(def-type Module {:kind :term})"
                     "(defn twice [s] (str s s))"])}
   {:file "app.clj"
    :text (str/join "\n"
                    ["(ns app {:how :observed :by \"scan\"} (:require [base :as b] [vocab.sh :as sh]))"
                     "(relation near \"A is near B.\")"
                     "(b/dep x y)"
                     "^{:by \"jp\" :reason \"seen\"} (near x [y \"z\" 3])"
                     "(near x (at \"docs/a.md\" [\"T\"]))"
                     "(near x (files \"docs/*.md\"))"
                     "(near x (generated \"out/a.md\" (fn [_] \"\")))"
                     "(assert-prop b/dep y z)"
                     "^{:reason \"again\"} (b/dep x y)"
                     "(b/label x (b/twice \"equis\"))"
                     "(doseq [n [\"p\" \"q\"]] (near (symbol n) x))"
                     "(type-of x b/Module)"
                     "(isa y Thing)"
                     "(def-plugin tool {:doc \"A tool.\"})"
                     "(def-command tool run {:doc \"Runs.\"} (fn [_ _ _] (q {:r dep})))"
                     "(def-view around \"Around x.\" {:focus \"x\"})"
                     "(def-hook noted \"Notes.\" {:on #{:manual} :effect :calculate :scope :calculate :run (fn [_] nil)})"
                     "(sh/NodeShape S {:targetClass Module})"])}])

(deftest every-form-reads-the-same
  (check-same every-form))

(defn- read-one [text]
  (let [{:keys [results]} (declared [{:file "p.clj" :text text}])]
    (mapcat :propositions (filter #(#{"p" "user"} (:context %)) results))))

(defn- load-one [text]
  (in-contexts #{"p" "user"} (:propositions (live-db [{:file "p.clj" :text text}]))))

(defn- subjects [propositions]
  (mapv (comp :term :a) propositions))

(def ^:private header "(ns p)\n(relation dep \"d\")\n")

(def ^:private known-differences
  "`[case text what-to-look-at declaration session]`: today's answer of each evaluator, a value
   or the `:type` of its error."
  [["a Datalog query while loading"
    (str header "(dep a b)\n(when (seq (d-q [:find ?p :where [?p :prop/r _]])) (dep c d))")
    subjects :declare/query-at-load ["a" "c"]]
   ["`about` while loading"
    (str header "(dep a b)\n(when (seq (:results (about 'a))) (dep c d))")
    subjects :declare/query-at-load ["a" "c"]]
   ["the names of `relations` while loading"
    (str header "(when (contains? (relations) \"dep\") (dep c d))")
    subjects :declare/query-at-load []]
   ["a blank :reason"
    (str header "^{:reason \"\"} (dep a b)")
    subjects :declare/bad-arg ["a"]]
   ["a generated path outside the project"
    (str header "(dep a (generated \"../x\" (fn [_] \"\")))")
    subjects :declare/bad-generated ["a"]]
   ["a reserved context" "(ns user)\n(relation dep \"d\")\n(dep a b)"
    subjects :declare/reserved-context ["a"]]
   ["a second ns" "(ns p)\n(relation dep \"d\")\n(ns q)\n(dep a b)"
    subjects :declare/no-context :session/eval]
   ["arity" (str header "(dep a)") subjects :declare/arity :session/arity]
   ["a bad node" (str header "(dep a {:x 1})") subjects :declare/bad-node :session/bad-node]
   ["a node with no canonical form" (str header "(dep a (at \"x.md\" 3.5))")
    subjects :declare/bad-node :db/invalid-node]
   ["a relation defined twice" (str header "(relation dep \"other\")")
    subjects :declare/relation-redefined :db/relation-redefined]
   ["a relation without docstring" "(ns p)\n(relation dep \"\")"
    subjects :declare/bad-relation :db/invalid-relation]
   ["a bad type" "(ns p)\n(def-type T 3)" subjects :declare/bad-type :db/invalid-type-def]
   ["a bad plugin" "(ns p)\n(def-plugin T 3)" subjects :declare/bad-plugin :db/invalid-plugin-def]
   ["a hook without docstring" "(ns p)\n(def-hook h \"\" {:on #{:manual}})"
    subjects :declare/bad-hook :action/invalid-hook]
   ["an unknown :how" "(ns p {:how :x})\n(relation dep \"d\")\n(dep a b)"
    subjects :declare/ns-clauses :db/invalid-op]
   ["a syntax error" "(ns p)\n(relation dep" subjects :declare/syntax :session/syntax]
   ["an unknown context" "(ns p (:require [nada.x]))\n(relation dep \"d\")"
    subjects :declare/unknown-context :session/source-error]
   ["an unknown symbol" "(ns p)\n(nada a b)" subjects :declare/unresolved :session/eval]])

(deftest known-differences-stay-as-recorded
  (doseq [[case-name text look in-declaration in-session] known-differences]
    (testing case-name
      (is (= {:declaration in-declaration :session in-session}
             {:declaration (attempt #(look (read-one text)))
              :session (attempt #(look (load-one text)))})))))

(deftest definitions-inherit-the-provenance-of-the-ns
  (let [sources [{:file "p.clj" :text "(ns p {:how :observed :by \"scan\"})\n(def-type T {:kind :term})\n(def-view v \"V.\" {:focus \"x\"})"}]
        provenance (fn [entries] (mapv (juxt :how :by) entries))
        result (first (filter (comp #{"p"} :context) (:results (declared sources))))
        db (live-db sources)]
    (doseq [k [:types :views]]
      (testing k
        (is (= [[:observed "scan"]]
               (provenance (vals (get result k)))
               (provenance (in-contexts #{"p"} (vals (get db k))))))))))

(deftest a-proposition-of-an-imported-helper-belongs-to-the-file-that-calls-it
  ;; `named` is defined in base.clj, line 3, and used in app.clj, line 2: declaration gives the
  ;; line of the call; session, that of the definition.
  (let [sources [{:file "base.clj" :text "(ns base)\n(relation label \"L.\")\n(defn named [x s] (label x s))"}
                 {:file "app.clj" :text "(ns app (:require [base :as b]))\n(b/named 'x \"equis\")"}]
        {:keys [contexts results]} (declared sources)
        shown (fn [propositions] (mapv #(select-keys % [:id :r :context :at]) propositions))
        id (:id (first (mapcat :propositions results)))]
    (is (= [{:id id :r "base/label" :context "app" :at {:file "app.clj" :line 2}}]
           (shown (mapcat :propositions results))))
    (is (= [{:id id :r "base/label" :context "app" :at {:file "app.clj" :line 3}}]
           (shown (in-contexts contexts (:propositions (live-db sources))))))))
