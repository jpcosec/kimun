(ns kimun.graph-query.translate
  "A query of kimun (the language of `kimun.datom-mapping.datalog`) rewritten for Datomic,
   and the check of what Datomic receives. Datomic calls any function on the
   classpath a query names, so both sides refuse by default: `translate` accepts
   only the forms it knows, and `check!` walks its result again. Pure.

   In the view every value is what kimun answers (a reference is the id string of
   the entity it points to), so an entity position is joined to the id of the
   entity: `[?p :prop/r ?r]` reads `[?e :prop/r ?r] [?e eid ?p]`."
  (:require [clojure.string :as str]
            [clojure.set :as set]
            [kimun.graph.interface.names :as names]
            [kimun.kernel.interface.err :as err]))

(def eid
  "The attribute of the view that holds the id kimun gives an entity."
  :kimun.graph-query/eid)

(def none
  "An attribute nothing has: what a pattern that cannot match reads."
  :kimun.graph-query/none)

(def predicates
  "The functions a predicate clause may call, each with the one Datomic calls; the
   list of `kimun.datom-mapping.datalog`. `subclass*` and `types/matches-term?` are apart."
  (into {}
        (concat
         (for [s '[= not= < <= > >= + - * inc dec count str name keyword nil? some? string?
                   number? boolean? vector? map? contains? get re-find re-matches subs]]
           [s s])
         (for [f ["starts-with?" "ends-with?" "includes?" "lower-case" "upper-case"]]
           [(symbol "str" f) (symbol "clojure.string" f)])
         (for [f ["starts-with?" "ends-with?" "includes?"]]
           [(symbol "clojure.string" f) (symbol "clojure.string" f)]))))

(def ^:private descends-fn 'kimun.graph-query.hierarchy/descends?)
(def ^:private matches-fn 'kimun.graph-query.hierarchy/matches?)
(def ^:private pairs-fn 'kimun.graph-query.hierarchy/pairs)
(def ^:private avg-fn 'kimun.graph-query.hierarchy/avg)

(def ^:private aggregates '#{count count-distinct sum min max avg distinct})

(def ^:private reserved
  "Heads of a list clause that are not the name of a rule."
  '#{and not or not-join or-join pull})

(defn- fail [type message data]
  (err/raise type (str message) data))

(defn- bad-clause [clause]
  (fail :datalog/invalid-clause (str "invalid :where clause: " (pr-str clause)) {:clause clause}))

(defn qvar?
  "True when `x` is a query variable."
  [x]
  (and (symbol? x) (nil? (namespace x)) (str/starts-with? (name x) "?")
       (not (str/starts-with? (name x) "?kq"))))

(defn scalar?
  "True when `x` is a plain constant."
  [x]
  (or (string? x) (keyword? x) (number? x) (boolean? x) (char? x) (uuid? x) (inst? x)
      (instance? java.util.regex.Pattern x)))

(defn data?
  "True when `x` is plain data: constants and collections of them; no function, no
   database, and in a query no symbol or list."
  [x]
  (cond
    (or (nil? x) (scalar? x)) true
    (map? x) (and (not (record? x)) (every? data? (keys x)) (every? data? (vals x)))
    (or (vector? x) (set? x)) (every? data? x)
    :else false))

(defn- vars-in
  "The variables `form` names."
  [form]
  (cond
    (qvar? form) #{form}
    (coll? form) (reduce #(into %1 (vars-in %2)) #{} (seq form))
    :else #{}))

(defn- term? [x]
  (or (qvar? x) (= '_ x) (scalar? x)))

;; ---------------------------------------------------------------------------
;; The query form

(defn- sections
  "`{:find :in :where :with}` of a query in vector or map form."
  [query]
  (let [m (cond
            (map? query) query
            (vector? query)
            (loop [xs query cur nil acc {}]
              (if-not (seq xs)
                acc
                (let [x (first xs)]
                  (cond
                    (keyword? x) (recur (rest xs) x (assoc acc x []))
                    cur (recur (rest xs) cur (update acc cur conj x))
                    :else (fail :datalog/invalid-query
                                (str "unexpected token before keyword in query: " (pr-str x))
                                {:query query :token x})))))
            :else (fail :datalog/invalid-query
                        (str "Datalog query must be a vector or map, got " (pr-str query))
                        {:query query}))]
    (when-let [unknown (seq (remove #{:find :in :where :with} (keys m)))]
      (fail :datalog/invalid-query (str "unsupported query section: " (str/join " " unknown))
            {:query query}))
    (when-not (and (sequential? (:find m)) (seq (:find m)))
      (fail :datalog/invalid-query "Datalog query requires a :find clause" {:query query}))
    (doseq [k [:in :where :with]]
      (when-not (or (nil? (k m)) (sequential? (k m)))
        (fail :datalog/invalid-query (str k " must be a vector") {:query query})))
    m))

(defn- find-shape
  "`[mode elements]` of a `:find`."
  [find]
  (let [find (vec find)
        [mode elems]
        (cond
          (and (= 2 (count find)) (= '. (second find))) [:scalar [(first find)]]
          (and (= 1 (count find)) (vector? (first find)))
          (let [v (first find)]
            (if (and (= 2 (count v)) (= '... (second v)))
              [:coll [(first v)]]
              [:tuple v]))
          :else [:rel find])]
    (doseq [e elems]
      (when-not (or (qvar? e)
                    (and (seq? e) (= 2 (count e)) (contains? aggregates (first e)) (qvar? (second e))))
        (fail :datalog/invalid-query (str "unsupported :find element: " (pr-str e)) {:element e})))
    [mode (vec elems)]))

(defn- in-spec
  "`[kind spec]` of one `:in` parameter."
  [spec]
  (cond
    (= '$ spec) [:db spec]
    (= '% spec) [:rules spec]
    (qvar? spec) [:scalar spec]
    (and (vector? spec) (= 2 (count spec)) (= '... (second spec)) (qvar? (first spec))) [:coll spec]
    (and (vector? spec) (seq spec) (every? #(or (qvar? %) (= '_ %)) spec)) [:tuple spec]
    :else (fail :datalog/invalid-in (str "unsupported :in parameter spec: " (pr-str spec))
                {:spec spec})))

;; ---------------------------------------------------------------------------
;; Where clauses

;; `env` is `{:types {attr type} :rules #{name} :token t :n (atom 0)}`; a scope is
;; `{:bound #{var} :known #{var}}`: what the clauses so far can name, and what they
;; have already given a value (the parameters of a rule are only the former).

(defn- fresh [env]
  (symbol (str "?kq" (swap! (:n env) inc))))

(defn- bind [scope vars]
  (-> scope (update :bound into vars) (update :known into vars)))

(defn- fits?
  "True when the constant `v` can be the value of an attribute of `type`."
  [type v]
  (case type
    :db.type/string (string? v)
    :db.type/keyword (keyword? v)
    :db.type/long (int? v)
    false))

(defn check-attribute!
  "Raises `:datalog/unknown-attribute` when `a`, written where an attribute goes, is none of
   `known`, naming the look-alikes."
  [known a]
  (when-not (or (contains? known a) (= '* a))
    (let [all (sort (map str known))
          same-name (when (keyword? a)
                      (filter #(str/ends-with? % (str "/" (name a))) all))
          similar (vec (take 5 (distinct (concat same-name (names/similar (str a) all)))))]
      (fail :datalog/unknown-attribute
            (names/and-similar (str "no attribute " (pr-str a) " in the graph") similar)
            (cond-> {:attribute a} (seq similar) (assoc :similar similar))))))

(defn- pattern
  "A data pattern `[e a v]`."
  [env scope clause]
  (when-not (and (<= 1 (count clause) 3) (every? term? clause))
    (bad-clause clause))
  (let [[e a v] (concat clause (repeat (- 3 (count clause)) '_))
        attr-var? (or (qvar? a) (= '_ a))
        _ (when-not attr-var? (check-attribute! (:known env) a))
        a-type (when-not attr-var? (get (:types env) a))
        attr (cond
               attr-var? (fresh env)
               (or (nil? a-type) (not (or (qvar? v) (= '_ v) (fits? a-type v)))) none
               :else a)
        v' (if (and (not attr-var?) (= none attr) (not (or (qvar? v) (= '_ v)))) "" v)
        join? (not (and (= '_ e) (not attr-var?)))
        entity (if join? (fresh env) '_)
        id (cond (qvar? e) e (string? e) e (= '_ e) '_ :else nil)
        attr (if (and join? (nil? id)) none attr)
        id (or id '_)
        data (if (= '_ v') [entity attr] [entity attr v'])
        of-id (when join? [entity eid id])
        ident (when attr-var?
                (let [name-var (if (qvar? a) a (fresh env))]
                  [[attr :db/ident name-var] [(list 'not= name-var eid)]]))
        id-first? (and join? (or (string? id) (contains? (:known scope) id)))]
    [(vec (concat (if id-first? [of-id data] (remove nil? [data of-id])) ident))
     (bind scope (vars-in [e a v]))]))

(defn- predicate
  "`[(op arg ...)]` or `[(op arg ...) ?out]`."
  [env scope clause]
  (let [[call out] clause]
    (when-not (and (<= (count clause) 2) (seq? call) (symbol? (first call))
                   (or (= 1 (count clause)) (qvar? out) (= '_ out)))
      (bad-clause clause))
    (let [[op & args] call
          built-in ('#{subclass* types/matches-term?} op)]
      (when-not (or built-in (contains? predicates op))
        (fail :datalog/unknown-predicate (str "unsupported predicate in Datalog query: " op)
              {:op op :clause clause}))
      (doseq [a args]
        (cond
          (qvar? a) (when-not (contains? (:bound scope) a)
                      (fail :datalog/unbound-var
                            (str "unbound variable `" a "` in predicate " (pr-str clause))
                            {:var a :clause clause}))
          (not (data? a)) (bad-clause clause)))
      (when (and built-in (not= (count args) (if (= 'subclass* op) 2 3)))
        (bad-clause clause))
      (let [f (case op
                subclass* (list* descends-fn (:token env) args)
                types/matches-term? (list* matches-fn (:token env) args)
                (list* (predicates op) args))]
        [[(if (= 1 (count clause)) [f] [f out])]
         (cond-> scope (qvar? out) (bind [out]))]))))

(declare clauses)

(defn- branch
  "One branch of an `or`: a clause, or `(and clause ...)`, as `[vars form]`."
  [env scope b]
  (let [body (if (and (seq? b) (= 'and (first b))) (rest b) [b])]
    (when (empty? body) (bad-clause b))
    (let [[out _] (clauses env scope body)]
      [(vars-in body) (list* 'and out)])))

(defn- join-vars! [vars clause]
  (when-not (and (vector? vars) (seq vars) (every? qvar? vars))
    (bad-clause clause))
  vars)

(defn- negation
  "`(not-join vars body...)`; `(not ...)` joins what the query has bound of its body."
  [env scope clause vars body]
  (when (empty? body) (bad-clause clause))
  (when (empty? vars)
    (fail :datalog/invalid-clause
          (str "`not` needs a variable bound before it: " (pr-str clause)) {:clause clause}))
  (let [[out _] (clauses env scope body)]
    [[(list* 'not-join (vec vars) out)] scope]))

(defn- rule-call [env scope clause]
  (let [[rname & args] clause]
    (when-not (every? term? args) (bad-clause clause))
    (cond
      (contains? (:rules env) rname)
      [[clause] (bind scope (vars-in args))]

      (and (= 'subclass* rname) (= 2 (count args)))
      ;; the built-in relation: constants and a repeated variable go through fresh ones
      (let [[before cols after]
            (reduce (fn [[before cols after] a]
                      (cond
                        (= '_ a) [before (conj cols a) after]
                        (and (qvar? a) (not (some #{a} cols))) [before (conj cols a) after]
                        (qvar? a) (let [v (fresh env)]
                                    [before (conj cols v) (conj after [(list '= v a)])])
                        :else (let [v (fresh env)]
                                [(conj before [(list 'ground a) v]) (conj cols v) after])))
                    [[] [] []]
                    args)]
        [(vec (concat before [[(list pairs-fn (:token env)) [cols]]] after))
         (bind scope (vars-in args))])

      :else
      (fail :datalog/unknown-rule (str "unknown Datalog rule: " rname) {:rule rname}))))

(defn- one-clause
  "`[datomic-clauses scope]` of one clause."
  [env scope clause]
  (cond
    (vector? clause)
    (cond
      (empty? clause) (bad-clause clause)
      (seq? (first clause)) (predicate env scope clause)
      :else (pattern env scope clause))

    (and (seq? clause) (symbol? (first clause)))
    (let [[head & more] clause]
      (case head
        not (negation env scope clause (set/intersection (vars-in more) (:bound scope)) more)
        not-join (let [[vars & body] more]
                   (negation env scope clause (join-vars! vars clause) body))
        or (let [bs (mapv #(branch env scope %) more)
                 vars (ffirst bs)]
             (when-not (and (seq bs) (seq vars) (apply = (map first bs)))
               (fail :datalog/invalid-clause
                     (str "every branch of `or` must name the same variables: " (pr-str clause))
                     {:clause clause}))
             [[(list* 'or-join (vec vars) (map second bs))] (bind scope vars)])
        or-join (let [[vars & body] more
                      vars (join-vars! vars clause)]
                  (when (empty? body) (bad-clause clause))
                  [[(list* 'or-join vars (map #(second (branch env scope %)) body))]
                   (bind scope vars)])
        (if (contains? reserved head)
          (bad-clause clause)
          (rule-call env scope clause))))

    :else (bad-clause clause)))

(defn- clauses
  "`[datomic-clauses scope]` of `forms`, one after the other."
  [env scope forms]
  (reduce (fn [[out scope] c]
            (let [[more scope] (one-clause env scope c)]
              [(into out more) scope]))
          [[] scope]
          forms))

(defn- rule-heads
  "`#{name}` of the rules `forms`, checking their heads."
  [forms]
  (when-not (and (sequential? forms) (every? #(and (vector? %) (seq (rest %))) forms))
    (fail :datalog/invalid-in "the rules of % must be [[(name ?arg ...) clause ...] ...]" {}))
  (into #{}
        (for [[head] forms]
          (let [[rname & params] (when (seq? head) head)]
            (when-not (and (symbol? rname) (nil? (namespace rname))
                           (not (contains? reserved rname)) (not (qvar? rname))
                           (re-matches #"[A-Za-z][A-Za-z0-9_*+!?<>=-]*" (name rname))
                           (seq params) (every? qvar? params))
              (fail :datalog/invalid-in (str "unsupported rule head: " (pr-str head)) {:head head}))
            rname))))

(defn- rules-of [env forms]
  (vec (for [[head & body] forms
             :let [[out _] (clauses env {:bound (set (rest head)) :known #{}} body)]]
         (vec (cons head out)))))

;; ---------------------------------------------------------------------------
;; The check of what Datomic receives

(def ^:private callable
  "Every function a translated query may call."
  (into #{descends-fn matches-fn pairs-fn 'ground 'not=} (vals predicates)))

(defn- check-clause [rule-names c]
  (let [ok
        (cond
          (vector? c)
          (if (seq? (first c))
            (let [[[op & args] out] c]
              (and (<= (count c) 2)
                   (contains? callable op)
                   (every? #(or (symbol? %) (data? %)) args)
                   (every? #(or (not (symbol? %)) (str/starts-with? (name %) "?")) args)
                   (or (nil? out) (= '_ out) (symbol? out)
                       (and (vector? out) (every? vector? out) (every? symbol? (first out))))))
            (and (<= 1 (count c) 3)
                 (every? #(or (symbol? %) (scalar? %)) c)))

          (seq? c)
          (let [[head & more] c]
            (case head
              and (every? #(check-clause rule-names %) more)
              (not-join or-join) (and (every? symbol? (first more))
                                      (every? #(check-clause rule-names %) (rest more)))
              (and (contains? rule-names head)
                   (every? #(or (symbol? %) (scalar? %)) more))))

          :else false)]
    (or ok (bad-clause c))))

(defn check!
  "Raises unless the translated `query` map and `rules` call nothing but what kimun
   allows; returns nil."
  [query rule-forms]
  (let [rule-names (set (map ffirst rule-forms))]
    (when-not (and (every? #{:find :in :where :with} (keys query))
                   (every? #(or (and (symbol? %) (str/starts-with? (name %) "?"))
                                (and (seq? %) (= 2 (count %))
                                     (contains? (conj (disj aggregates 'avg) avg-fn) (first %))
                                     (symbol? (second %))))
                           (:find query))
                   (every? #(or (symbol? %) (and (vector? %) (every? symbol? %))) (:in query))
                   (every? symbol? (:with query))
                   (not-any? reserved rule-names))
      (fail :datalog/invalid-query "unsupported query" {:query query}))
    (run! #(check-clause rule-names %) (:where query))
    (doseq [[_ & body] rule-forms]
      (run! #(check-clause rule-names %) body))))

;; ---------------------------------------------------------------------------
;; The whole query

(defn- empty-answer [mode]
  (case mode :rel #{} :coll [] nil))

(defn- arguments
  "The `:in` of the query with the values of `inputs`: `{:specs :args :rules :empty?}`.
   A nil or missing value matches no pattern, so the answer is empty when a data
   pattern of the query names its variable; anywhere else it is refused."
  [specs inputs matched]
  (loop [specs specs inputs inputs out {:specs [] :args [] :rules nil :empty? false}]
    (if-not (seq specs)
      out
      (let [[kind spec] (first specs)
            value (first inputs)
            absent! (fn [out var]
                      (if (contains? matched var)
                        (assoc out :empty? true)
                        (fail :datalog/invalid-in (str "no value for `" var "`") {:var var})))
            plain! (fn [v]
                     (when-not (or (data? v) (symbol? v) (and (seq? v) (every? data? v)))
                       (fail :datalog/invalid-in "an input of a query must be plain data" {:spec spec})))
            add (fn [out v] (-> out (update :specs conj spec) (update :args conj v)))
            out (case kind
                  :db out
                  :rules (update out :rules concat value)
                  :scalar (do (plain! value)
                              (if (nil? value) (absent! out spec) (add out value)))
                  :coll (do (plain! value)
                            (let [var (first spec)
                                  present (vec (remove nil? value))]
                              (cond
                                (< (count present) (count value)) (add (absent! out var) present)
                                (empty? present) (assoc out :empty? true)
                                :else (add out present))))
                  :tuple (do (plain! value)
                             (let [vs (vec (take (count spec) (concat value (repeat nil))))]
                               (add (reduce (fn [out [var v]]
                                              (if (and (nil? v) (not= '_ var)) (absent! out var) out))
                                            out
                                            (map vector spec vs))
                                    vs))))]
        (recur (rest specs) (rest inputs) out)))))

(defn translate
  "`query` of kimun and its `inputs` as `{:mode :query :args}` for Datomic, `args`
   without the database; `{:mode :empty answer}` when it can match nothing.
   `env` is `{:types {attr value-type} :known #{attr} :token t}`: the attributes of
   the view, those a query may name, and the key of its hierarchy."
  [env query inputs]
  (let [{:keys [find in where with]} (sections query)
        [mode elems] (find-shape find)
        specs (mapv in-spec (or (seq in) '[$]))
        ;; `$` takes no input: the database is the view
        specs (vec (remove #(= :db (first %)) specs))
        where (vec where)
        matched (into #{} (comp (filter #(and (vector? %) (not (seq? (first %))))) (mapcat vars-in)) where)
        {:keys [args rules] :as given} (arguments specs inputs matched)
        env (assoc env :n (atom 0))
        env (assoc env :rules (if (seq rules) (rule-heads rules) #{}))
        in-vars (vars-in (mapv second specs))
        [out scope] (clauses env {:bound in-vars :known in-vars} where)
        rule-forms (when (seq rules) (rules-of env rules))
        find-vars (mapv #(if (seq? %) (second %) %) elems)]
    (doseq [v find-vars]
      (when-not (contains? (:bound scope) v)
        (fail :datalog/unbound-var (str "unbound variable `" v "` in :find") {:var v})))
    (doseq [v with]
      (when-not (and (qvar? v) (contains? (:bound scope) v))
        (fail :datalog/invalid-query (str "unsupported :with: " (pr-str v)) {:var v})))
    (if (:empty? given)
      {:mode mode :empty (empty-answer mode)}
      (let [with (vec (remove (set find-vars) with))
            query (cond-> {:find (mapv #(if (and (seq? %) (= 'avg (first %)))
                                          (list avg-fn (second %))
                                          %)
                                       elems)
                           :in (vec (concat ['$] (:specs given) (when rule-forms ['%])))
                           :where out}
                    (seq with) (assoc :with with))]
        (check! query rule-forms)
        {:mode mode
         :query query
         :args (cond-> (:args given) rule-forms (conj rule-forms))}))))
