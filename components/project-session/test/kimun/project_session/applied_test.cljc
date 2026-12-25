(ns kimun.project-session.applied-test
  "What `kimun.declaration` reads in the files is what the db of the session says: nothing is
   lost or changed on the way, and a file one refuses the other refuses with the same error."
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
  "`{name entry}` of `entries` reduced to what both keep."
  [entries]
  (into {} (map (fn [e] [[(:plugin e) (:name e)] (select-keys e [:doc :spec :context :at :how :by])])) entries))

(defn- check-same
  "The session of `sources` says the propositions and the definitions they declare."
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
      (is (= (into {} (for [{:keys [context relations]} results, [r {:keys [doc kind how by] :as rel}] relations]
                        [(str context "/" r) [doc kind how by (:at (meta rel))]]))
             (into {} (for [{:keys [relation doc kind how by at]} (in-contexts contexts (vals (:relations db)))]
                        [relation [doc kind how by at]])))))))

(deftest the-session-says-what-this-project-declares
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

(deftest the-session-says-every-form
  (check-same every-form))

(def ^:private header "(ns p)\n(relation dep \"d\")\n")

(def ^:private refused
  "`[case text error]`"
  [["a Datalog query while loading" (str header "(dep a b)\n(when (seq (d-q [:find ?p :where [?p :prop/r _]])) (dep c d))") :declare/query-at-load]
   ["`about` while loading" (str header "(dep a b)\n(when (seq (:results (about 'a))) (dep c d))") :declare/query-at-load]
   ["the names of `relations` while loading" (str header "(when (contains? (relations) \"dep\") (dep c d))") :declare/query-at-load]
   ["a blank :reason" (str header "^{:reason \"\"} (dep a b)") :declare/bad-arg]
   ["a generated path outside the project" (str header "(dep a (generated \"../x\" (fn [_] \"\")))") :declare/bad-generated]
   ["a reserved context" "(ns user)\n(relation dep \"d\")\n(dep a b)" :declare/reserved-context]
   ["a second ns" "(ns p)\n(relation dep \"d\")\n(ns q)\n(dep a b)" :declare/no-context]
   ["arity" (str header "(dep a)") :declare/arity]
   ["a bad node" (str header "(dep a {:x 1})") :declare/bad-node]
   ["a node with no canonical form" (str header "(dep a (at \"x.md\" 3.5))") :declare/bad-node]
   ["a relation defined twice" (str header "(relation dep \"other\")") :declare/relation-redefined]
   ["a relation without docstring" "(ns p)\n(relation dep \"\")" :declare/bad-relation]
   ["a bad type" "(ns p)\n(def-type T 3)" :declare/bad-type]
   ["a bad plugin" "(ns p)\n(def-plugin T 3)" :declare/bad-plugin]
   ["a hook without docstring" "(ns p)\n(def-hook h \"\" {:on #{:manual}})" :declare/bad-hook]
   ["an unknown :how" "(ns p {:how :x})\n(relation dep \"d\")\n(dep a b)" :declare/ns-clauses]
   ["a syntax error" "(ns p)\n(relation dep" :declare/syntax]
   ["an unknown context" "(ns p (:require [nada.x]))\n(relation dep \"d\")" :declare/unknown-context]
   ["an unknown symbol" "(ns p)\n(nada a b)" :declare/unresolved]
   ["def-relation, which is of the interactive session" "(ns p)\n(def-relation dep \"d\")\n(dep a b)" :declare/unresolved]])

(deftest a-refused-file-is-refused-the-same
  (doseq [[case-name text error] refused
          :let [sources [{:file "p.clj" :text text}]]]
    (testing case-name
      (is (= error (attempt #(declared sources))))
      (is (= error (attempt #(live-db sources)))))))

(deftest a-refused-file-leaves-the-others
  (let [good {:file "good.clj" :text "(ns good)\n(relation dep \"d\")\n(dep a b)"}
        bad {:file "bad.clj" :text "(ns bad)\n(relation dep \"d\")\n(dep a b)\n(nada a b)"}
        after {:file "after.clj" :text "(ns after (:require [bad :as b]))\n(b/dep a b)"}
        {:keys [db declaration-errors]} (session/snapshot (session/open {:sources [bad good after] :tolerant? true}))]
    (is (= ["good"] (mapv :context (:propositions db))))
    (is (= [[:declare/unresolved "bad.clj" 4] [:declare/blocked-by-dependency "after.clj" 1]]
           (mapv (juxt :kind :file :line) declaration-errors)))))

(deftest a-file-without-functions-is-evaluated-once
  (let [cache (atom {})
        plain {:file "plain.clj" :text "(ns plain)\n(relation dep \"d\")\n(dep a b)"}
        acting {:file "acting.clj" :text "(ns acting)\n(def-plugin p {})\n(def-command p go {} (fn [_ _ _] (terms)))"}
        entries (fn [] (into {} (map (fn [[k v]] [(first k) v])) @cache))]
    (declaration/read-project host/host [plain acting] {:eval-cache cache})
    (let [before (entries)
          s (session/open {:sources [plain acting] :eval-cache cache})]
      (is (every? true? (for [[file result] before] (identical? result (get (entries) file)))))
      (is (= #{"a" "b"} (set (map :term (session/dispatch! s "p" "go" [] {} {})))) "and its handler asks the session"))))

(deftest a-context-that-declares-nothing-can-be-required
  (check-same [{:file "none.clj" :text "(ns none)"}
               {:file "app.clj" :text "(ns app (:require [none :as n]))\n(relation dep \"d\")\n(dep a b)"}])
  (testing "a vocabulary that sorts after the one that requires it"
    (check-same [{:file "b.clj" :text "(ns vocab.b \"B.\" {:iri \"urn:b#\" :how :observed :by \"b\"})"}
                 {:file "a.clj" :text "(ns vocab.a \"A.\" {:iri \"urn:a#\" :how :observed :by \"a\"} (:require [vocab.b :as b]))\n(relation dep \"d\")\n(dep x y)"}])))

(deftest what-an-imported-helper-declares-belongs-to-the-file-that-calls-it
  (check-same [{:file "base.clj" :text "(ns base)\n(relation label \"L.\")\n(defn named [x s] (label x s))"}
               {:file "app.clj" :text "(ns app {:by \"ana\"} (:require [base :as b]))\n(b/named 'x \"equis\")"}]))
