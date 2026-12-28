(ns kimun.graph-store.stored
  "A kernel `db` map as the entities of `kimun.database.interface`, and back without loss.

   A state is `{:value m :seqs {prop-id n} :parts {entry-key n}}`: what is stored,
   the order of its propositions and how many pieces each other entry takes. A
   proposition, its nodes, its relation, its context and its anchorings are
   entities, and so is every declared relation and context: the relation and the
   context of a proposition are refs to the entity of the term of that name. A
   proposition taken out is taken out whole, with its entity; the one another
   proposition still names stays as the node it names, as that of any node does. Every
   other entry of `m` is stored as EDN cut in pieces. Nothing is kept beside the
   attributes: what they cannot say is not written (`:graph-store/not-storable`).
   A string the database cannot hold is stored as its stand-in, and its text in
   pieces under that name."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.database.interface :as database]
            [kimun.kernel.interface.canon :as canon]
            [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.types :as types]
            [kimun.host.interface :as host]
            [kimun.datom-mapping.interface.datalog :as datalog]))

(def ^:private piece 4000)

(def attributes
  "The attributes whose datoms rebuild a state (`read-state`)."
  [:entity/id :entity/kind :term/name :term/iri? :anchor/path :anchor/locator-edn :files/pattern
   :generated/path :literal/lexical :literal/datatype :literal/lang
   :literal/long :literal/bigint :literal/boolean :literal/keyword
   :member/id :member/of :member/seq :member/node
   :rel/name :rel/local :rel/doc :rel/kind :rel/context :rel/file :rel/line :rel/how :rel/by
   :context/name :context/iri :context/file :context/line :context/how :context/by
   :prop/id :prop/r :prop/a :prop/b :prop/context :prop/source :prop/seq
   :prop/why :prop/fingerprint :prop/reason :prop/replaces :prop/rev :prop/also-at-empty?
   :proposition/how :proposition/by
   :sourcing/id :sourcing/prop :sourcing/seq :sourcing/source
   :anchoring/id :anchoring/prop :anchoring/seq :anchoring/file :anchoring/line
   :anchoring/how :anchoring/by :anchoring/reason :anchoring/replaces :anchoring/rev
   :blob/id :blob/part :blob/text])

(def empty-state
  "The state of a database nothing was published to."
  {:value nil :seqs {} :parts {}})

(defn- edn-str [v]
  (binding [*print-length* nil *print-level* nil] (pr-str v)))

(defn- only
  "Entries of `m` whose value passes the predicate paired with its key."
  [m preds]
  (into {} (keep (fn [[k pred]] (let [v (get m k)] (when (pred v) [k v])))) preds))

(defn- some-entries [m]
  (into {} (filter (comp some? val)) m))

(defn- short-str
  "`v` as it is written, cut when long; a key that is not there says so."
  [v]
  (if (= ::none v)
    "(not there)"
    (let [s (edn-str v)]
      (if (< 200 (count s)) (str (subs s 0 200) "…") s))))

(defn- not-storable
  "Raises `:graph-store/not-storable`: the attributes read `what` back as `read`,
   not as `said`."
  [what said read]
  (let [ks (if (and (map? said) (map? read))
             (vec (sort-by str (filter #(not= (get said % ::none) (get read % ::none))
                                       (distinct (concat (keys said) (keys read))))))
             [])]
    (err/raise :graph-store/not-storable
               (str what " cannot be stored as it is"
                    (when (seq ks)
                      (str ": the database has no attribute for "
                           (str/join ", " (for [k ks] (str (pr-str k) " " (short-str (get said k ::none))))))))
               {:said said :read read :keys ks})))

;; ---------------------------------------------------------------------------
;; What is written and what is read

;; Both are entities by ref, with those that hang from another in order: a ref is
;; a lookup ref in what is about to be written and an eid in what was read.

(defn- hanging
  "The members, anchorings and sourcings among `ms`, by the ref of their owner."
  [ms]
  (let [by (fn [id owner n]
             (update-vals (group-by owner (filter id ms)) #(vec (sort-by n %))))]
    {:members (by :member/id :member/of :member/seq)
     :anchorings (by :anchoring/id :anchoring/prop :anchoring/seq)
     :sourcings (by :sourcing/id :sourcing/prop :sourcing/seq)}))

(defn- written
  "The entity maps `ms` as they would be read once written."
  [ms]
  (assoc (hanging ms)
         :ents (reduce (fn [acc m]
                         (reduce (fn [acc k]
                                   (if-let [v (get m k)] (update acc [k v] merge m) acc))
                                 acc
                                 [:entity/id :prop/id]))
                       {}
                       ms)))

;; ---------------------------------------------------------------------------
;; Nodes

(defn- node-ref [node]
  [:entity/id (datalog/node-entity-id node)])

(defn- term-entity [term-name]
  {:entity/id (str "term:" term-name) :entity/kind :term :term/name term-name})

(defn- relation-stub
  "The entity of relation `r`, which is that of the term of its name."
  [r]
  (assoc (term-entity r) :rel/name r))

(defn- context-stub
  "The entity of context `c`, which is that of the term of its name."
  [c]
  (assoc (term-entity c) :context/name c))

(defn- file-entity
  "The entity of the file at `path`: that of the anchor to it."
  [path]
  {:entity/id (str "anchor:" path) :entity/kind :anchor :anchor/path path})

(defn- node-entities
  "The entities of `node`, its own first: a function of its id. A collection has
   one more per member, and those of each."
  [node]
  (let [kind (types/node-kind node)
        id (datalog/node-entity-id node)
        own (merge
             {:entity/id id :entity/kind kind}
             (case kind
               :term (cond-> (only {:term/name (:term node)} {:term/name string?})
                       (true? (:iri node)) (assoc :term/iri? true))
               :anchor (let [{:keys [path locator]} (:anchor node)]
                         (cond-> (only {:anchor/path path} {:anchor/path string?})
                           (sequential? locator) (assoc :anchor/locator-edn (edn-str (vec locator)))))
               :files (only {:files/pattern (:files node)} {:files/pattern string?})
               :generated (only {:generated/path (get-in node [:generated :path])} {:generated/path string?})
               ;; `:prop/id` is of a proposition that is said; the node of one is its id
               :proposition {}
               :literal (cond
                          (string? node) {:literal/lexical node}
                          (boolean? node) {:literal/boolean node}
                          (keyword? node) {:literal/keyword node}
                          (int? node) {:literal/long (long node)}
                          (integer? node) {:literal/bigint (biginteger node)}
                          (map? node) (only {:literal/lexical (:literal node)
                                             :literal/datatype (:datatype node)
                                             :literal/lang (:lang node)}
                                            {:literal/lexical string?
                                             :literal/datatype string?
                                             :literal/lang string?})
                          :else {})
               {}))]
    (if (= :collection kind)
      (into [own]
            (comp (map-indexed (fn [i member]
                                 (into [{:member/id (str id "#" i)
                                         :member/of [:entity/id id]
                                         :member/seq i
                                         :member/node (node-ref member)}]
                                       (node-entities member))))
                  cat)
            node)
      [own])))

(defn- node-of
  "The node the entity at `ref` says, or nil."
  [{:keys [ents members] :as u} ref]
  (let [m (get ents ref)]
    (case (:entity/kind m)
      :term (cond-> {:term (:term/name m)} (:term/iri? m) (assoc :iri true))
      :anchor {:anchor (cond-> {:path (:anchor/path m)}
                         (:anchor/locator-edn m)
                         (assoc :locator (edn/read-string (:anchor/locator-edn m))))}
      :files {:files (:files/pattern m)}
      :generated {:generated {:path (:generated/path m)}}
      :proposition {:proposition (subs (:entity/id m) (count "prop:"))}
      :collection (mapv #(node-of u (:member/node %)) (get members ref))
      :literal (let [{:literal/keys [lexical datatype lang]} m]
                 (cond
                   (or datatype lang) (some-entries {:literal lexical :datatype datatype :lang lang})
                   (contains? m :literal/long) (:literal/long m)
                   (contains? m :literal/bigint) (bigint (:literal/bigint m))
                   (contains? m :literal/boolean) (:literal/boolean m)
                   (contains? m :literal/keyword) (:literal/keyword m)
                   :else lexical))
      nil)))

;; ---------------------------------------------------------------------------
;; Declared relations and contexts

(def ^:private said-attrs
  "The attributes that say a relation or a context was declared, and how; its
   entity and its name stay when it no longer is."
  {:relations [:rel/local :rel/doc :rel/kind :rel/context :rel/file :rel/line :rel/how :rel/by]
   :contexts [:context/iri :context/file :context/line :context/how :context/by]})

(defn- relation-entities
  "The entities of the relation declared as `v` under the name `k`."
  [k v]
  (let [context (:context v)]
    (cond-> [(merge (relation-stub k)
                    (only {:rel/local (:name v)
                           :rel/doc (:doc v)
                           :rel/kind (:kind v)
                           :rel/context (when (string? context) [:entity/id (str "term:" context)])
                           :rel/file (get-in v [:at :file])
                           :rel/line (get-in v [:at :line])
                           :rel/how (:how v)
                           :rel/by (:by v)}
                          {:rel/local string? :rel/doc string? :rel/kind keyword? :rel/context some?
                           :rel/file string? :rel/line int? :rel/how keyword? :rel/by string?}))]
      (string? context) (->> (cons (context-stub context)) vec))))

(defn- relation-of
  "The declared relation the entity `m` says."
  [{:keys [ents]} m]
  {:relation (:rel/name m)
   :name (:rel/local m)
   :context (:context/name (get ents (:rel/context m)))
   :doc (:rel/doc m)
   :kind (:rel/kind m)
   :at (not-empty (some-entries {:file (:rel/file m) :line (:rel/line m)}))
   :how (:rel/how m)
   :by (:rel/by m)})

(defn- context-entities
  "The entities of the context declared as `v` under the name `k`."
  [k v]
  [(merge (context-stub k)
          (only {:context/iri (:iri v)
                 :context/file (get-in v [:at :file])
                 :context/line (get-in v [:at :line])
                 :context/how (:how v)
                 :context/by (:by v)}
                {:context/iri string? :context/file string? :context/line int?
                 :context/how keyword? :context/by string?}))])

(defn- context-of
  "The declared context the entity `m` says."
  [_ m]
  {:context (:context/name m)
   :iri (:context/iri m)
   :at (not-empty (some-entries {:file (:context/file m) :line (:context/line m)}))
   :how (:context/how m)
   :by (:context/by m)})

(def ^:private declared
  "How the entries of `:relations` and `:contexts` are entities: `[entities-fn
   of-fn name-attr mark]`, `mark` being the attribute only a declared one has."
  {:relations [relation-entities relation-of :rel/name :rel/doc]
   :contexts [context-entities context-of :context/name :context/iri]})

(defn- declared-entities
  "The entities of the entry `k` `v` of `kind`, once they read back as `v`."
  [kind k v]
  (let [[entities-fn of-fn] (declared kind)
        ms (when (and (string? k) (map? v)) (entities-fn k v))
        u (written ms)
        read (when ms (of-fn u (get (:ents u) [:entity/id (str "term:" k)])))]
    (when-not (and ms (= v read))
      (not-storable (str "the entry " (pr-str k) " of " kind) v read))
    ms))

(defn- gone
  "Ops taking out of entity `id-ref` the attributes `old` had and `new` has not."
  [id-ref old new]
  (for [k (keys old) :when (not (contains? new k))]
    [:db/retract id-ref k]))

(defn- declared-ops
  "Ops that turn the declared relations and contexts of `before` into those of `after`."
  [before after]
  (vec
   (for [kind (keys declared)
         :let [entries-of #(let [m (get % kind)] (if (map? m) m {}))
               old (entries-of before)
               new (entries-of after)
               [entities-fn] (declared kind)]
         k (distinct (concat (keys old) (keys new)))
         :let [ref [:entity/id (str "term:" k)]
               was (get old k)
               now (get new k)]
         :when (not= was now)
         op (let [had (when (and (string? k) (map? was))
                        (select-keys (last (entities-fn k was)) (said-attrs kind)))]
              (if (contains? new k)
                (let [ms (declared-entities kind k now)]
                  (concat ms (gone ref had (last ms))))
                (gone ref had {})))]
     op)))

(defn- declared-of
  "`{name v}` of the relations or contexts (`kind`) declared in what was read."
  [kind {:keys [ents] :as u}]
  (let [[_ of-fn name-attr mark] (declared kind)]
    (into {} (for [m (vals ents) :when (contains? m mark)] [(get m name-attr) (of-fn u m)]))))

;; ---------------------------------------------------------------------------
;; Propositions

(def ^:private notes
  "The notes of a proposition that are a value of their own, and what each takes."
  {:prop/why [:why string?]
   :prop/fingerprint [:fingerprint string?]
   :prop/reason [:reason string?]
   :prop/replaces [:replaces string?]
   :prop/rev [:rev int?]})

(defn- at-of [attrs]
  (some-entries {:file (:anchoring/file attrs) :line (:anchoring/line attrs)}))

;; a place it was said again always says how and by whom, the place it was first
;; said never does: that is said by the proposition
(defn- also-of [attrs]
  (merge (some-entries {:file (:anchoring/file attrs)
                        :line (:anchoring/line attrs)
                        :reason (:anchoring/reason attrs)
                        :replaces (:anchoring/replaces attrs)
                        :rev (:anchoring/rev attrs)})
         {:how (:anchoring/how attrs) :by (:anchoring/by attrs)}))

(defn- anchoring
  "The anchoring number `i` of proposition `id`, from the entry `e`, and `how` and
   `by` for the first one, which is where the proposition was first said."
  [id i e how by]
  (merge {:anchoring/id (str id "#" i)
          :anchoring/prop [:prop/id id]
          :anchoring/seq i}
         (only {:anchoring/file (:file e)
                :anchoring/line (:line e)
                :anchoring/how how
                :anchoring/by by
                :anchoring/reason (:reason e)
                :anchoring/replaces (:replaces e)
                :anchoring/rev (:rev e)}
               {:anchoring/file string?
                :anchoring/line int?
                :anchoring/how keyword?
                :anchoring/by string?
                :anchoring/reason string?
                :anchoring/replaces string?
                :anchoring/rev int?})))

(defn- prop-anchorings [{:keys [id at also-at how by]}]
  (into (if (map? at) [(anchoring id 0 at how by)] [])
        (map-indexed (fn [i e] (anchoring id (inc i) e (:how e) (:by e))))
        (when (sequential? also-at) (filter map? also-at))))

(defn- prop-of
  "The proposition the entity at `ref` says, with its anchorings and sourcings."
  [{:keys [ents anchorings sourcings] :as u} ref]
  (let [m (get ents ref)
        as (get anchorings ref)
        first-a (first (filter #(zero? (:anchoring/seq %)) as))
        also (mapv also-of (remove #(zero? (:anchoring/seq %)) as))
        path #(:anchor/path (get ents %))
        sources (mapv (fn [s] {:path (path (:sourcing/source s))}) (get sourcings ref))]
    (cond-> (into {:r (:rel/name (get ents (:prop/r m)))
                   :a (node-of u (:prop/a m))
                   :b (node-of u (:prop/b m))
                   :context (:context/name (get ents (:prop/context m)))
                   :at (when first-a (at-of first-a))
                   :id (:prop/id m)
                   :how (:proposition/how m)
                   :by (:proposition/by m)}
                  (for [[attr [k]] notes :when (contains? m attr)] [k (get m attr)]))
      (or (seq also) (:prop/also-at-empty? m)) (assoc :also-at also)
      (:prop/source m) (assoc :source {:path (path (:prop/source m))})
      (seq sources) (assoc :sources sources))))

(defn- prop-entities
  "`{:nodes [..] :prop m :anchorings [..] :sourcings [..]}` of proposition `p` at
   position `n`."
  [{:keys [id r a b context how by also-at] :as p} n]
  (let [source (get-in p [:source :path])
        paths (when (sequential? (:sources p)) (filterv string? (map :path (:sources p))))]
    {:nodes (cond-> (into (node-entities a) (node-entities b))
              (string? r) (conj (relation-stub r))
              (string? context) (conj (context-stub context))
              (string? source) (conj (file-entity source))
              (seq paths) (into (map file-entity) paths))
     :prop (merge {:prop/id id
                   :entity/id (str "prop:" id)
                   :entity/kind :proposition
                   :prop/a (node-ref a)
                   :prop/b (node-ref b)
                   :prop/seq n}
                  (only {:prop/r (when (string? r) [:entity/id (str "term:" r)])
                         :prop/context (when (string? context) [:entity/id (str "term:" context)])
                         :prop/source (when (string? source) [:entity/id (str "anchor:" source)])
                         :prop/also-at-empty? (and (sequential? also-at) (empty? also-at))
                         :proposition/how how
                         :proposition/by by}
                        {:prop/r some?
                         :prop/context some?
                         :prop/source some?
                         :prop/also-at-empty? true?
                         :proposition/how keyword?
                         :proposition/by string?})
                  (into {} (for [[attr [k ok?]] notes :let [v (get p k)] :when (ok? v)] [attr v])))
     :anchorings (prop-anchorings p)
     :sourcings (vec (map-indexed (fn [i path]
                                    {:sourcing/id (str id "@" i)
                                     :sourcing/prop [:prop/id id]
                                     :sourcing/seq i
                                     :sourcing/source [:entity/id (str "anchor:" path)]})
                                  paths))}))

(defn- storable
  "The entities `es` of proposition `p`, once they read back as `p`."
  [p {:keys [nodes prop anchorings sourcings] :as es}]
  (let [read (prop-of (written (concat nodes [prop] anchorings sourcings)) [:prop/id (:id p)])]
    (when-not (= p read)
      (not-storable (str "the proposition " (:id p)) p read))
    es))

(defn- check-nodes!
  "Raises when two nodes among `props` are one entity and say different things of
   it: a name written as a term and as an IRI, a file anchored with an empty
   locator and with none."
  [props]
  (let [terms (java.util.HashMap.)
        files (java.util.HashMap.)
        once (fn [^java.util.HashMap seen k node id]
               (let [[was was-id :as before] (.put seen k [node id])]
                 (when (and before (not= was node))
                   (.put seen k before)
                   (not-storable (str "the node " (short-str node) " of proposition " id
                                      ", which is one entity with " (short-str was) " of proposition " was-id ",")
                                 node was))))]
    (doseq [p props
            node [(:a p) (:b p)]
            n (tree-seq vector? seq node)
            :when (map? n)]
      (cond
        (contains? n :term) (once terms (:term n) n (:id p))
        (and (contains? n :anchor) (empty? (get-in n [:anchor :locator])))
        (once files (get-in n [:anchor :path]) n (:id p))))))

(defn- hung-ops
  "Ops for the anchorings or sourcings `was` (identified by `id`) once they are `now`."
  [id was now]
  (let [by-id (into {} (map (juxt id identity)) now)]
    (mapcat (fn [a]
              (if-let [b (by-id (id a))]
                (gone [id (id a)] a b)
                [[:db/retractEntity [id (id a)]]]))
            was)))

(defn- named-ids
  "The ids of the propositions that the nodes of `props` name."
  [props]
  (into #{}
        (comp (mapcat (juxt :a :b))
              (mapcat #(tree-seq vector? seq %))
              (keep #(when (map? %) (:proposition %))))
        props))

(defn- prop-ops
  "Ops and positions that turn the propositions of `state` into `props`. Positions
   only grow along `props`; a stored one is kept while it does. One that is no
   longer there is taken out with its entity, which takes with it every ref to it;
   the one `props` still name as a node keeps its entity, and nothing else."
  [{:keys [value seqs]} props]
  (let [before (into {} (map (juxt :id identity)) (:propositions value))
        seen (java.util.HashSet.)
        named (delay (named-ids props))]
    (loop [ps (seq props), last-n -1, ops (transient []), seqs' (transient {})]
      (if-not ps
        (let [seqs' (persistent! seqs')]
          {:seqs seqs'
           :ops (into (persistent! ops)
                      (mapcat (fn [[id p]]
                                (when-not (contains? seqs' id)
                                  (let [{m :prop as :anchorings ss :sourcings} (prop-entities p (get seqs id 0))]
                                    (concat
                                     (if (contains? @named id)
                                       (gone [:prop/id id] (dissoc m :entity/id :entity/kind) {})
                                       [[:db/retractEntity [:prop/id id]]])
                                     (hung-ops :anchoring/id as [])
                                     (hung-ops :sourcing/id ss []))))))
                      before)})
        (let [p (first ps)
              id (:id p)
              stored (get seqs id)
              n (if (and stored (< last-n stored)) stored (inc last-n))
              old (get before id)
              ops (cond
                    (and old (or (identical? old p) (= old p)))
                    (if (= n stored) ops (conj! ops {:prop/id id :prop/seq n}))

                    :else
                    (let [new (storable p (prop-entities p n))
                          was (when old (prop-entities old n))]
                      (as-> ops o
                        (reduce (fn [o node] (if (.add seen node) (conj! o node) o)) o (:nodes new))
                        (reduce conj! (conj! o (:prop new)) (:anchorings new))
                        (reduce conj! o (:sourcings new))
                        (reduce conj! o (gone [:prop/id id] (:prop was) (:prop new)))
                        (reduce conj! o (hung-ops :anchoring/id (:anchorings was) (:anchorings new)))
                        (reduce conj! o (hung-ops :sourcing/id (:sourcings was) (:sourcings new))))))]
          (recur (next ps) (long n) ops (assoc! seqs' id n)))))))

;; ---------------------------------------------------------------------------
;; The other entries

(defn- entries
  "`value` without its propositions nor its declared relations and contexts, one
   entry per thing that can change alone."
  [value]
  (reduce-kv (fn [acc k v]
               (cond
                 (not (map? v)) (assoc acc [:key k] v)
                 (contains? declared k) (assoc acc [:key k] (empty v))
                 :else (reduce-kv (fn [acc k2 v2] (assoc acc [:entry k k2] v2))
                                  (assoc acc [:key k] (empty v))
                                  v)))
             {}
             (dissoc value :propositions :prop-index)))

(defn- blob-id [k]
  (host/sha256-hex (host/utf8-bytes (try (canon/canon-str host/host k)
                                         (catch Exception _ (edn-str k))))))

(defn- pieces
  "`s` cut in pieces of `piece` characters at most, never inside a surrogate pair."
  [^String s]
  (loop [from 0 out []]
    (if (<= (- (count s) from) piece)
      (conj out (subs s from))
      (let [to (+ from piece)
            to (if (Character/isHighSurrogate (.charAt s (dec to))) (dec to) to)]
        (recur to (conj out (subs s from to)))))))

(defn- entry-ops
  [{:keys [value parts]} new]
  (let [before (if value (entries value) {})
        after (entries new)
        part-ref (fn [id i] [:db/retractEntity [:blob/id (str id "#" i)]])]
    (reduce
     (fn [{:keys [ops parts]} k]
       (let [n (get parts k 0)
             id (blob-id k)]
         (cond
           (not (contains? after k))
           {:ops (into ops (map #(part-ref id %)) (range n))
            :parts (dissoc parts k)}

           (and (contains? before k) (= (get before k) (get after k)))
           {:ops ops :parts parts}

           :else
           (let [texts (pieces (edn-str [k (get after k)]))]
             {:ops (-> ops
                       (into (map-indexed (fn [i t] {:blob/id (str id "#" i) :blob/part i :blob/text t}))
                             texts)
                       (into (map #(part-ref id %)) (range (count texts) n)))
              :parts (assoc parts k (count texts))}))))
     {:ops [] :parts parts}
     (distinct (concat (keys before) (keys after))))))

;; ---------------------------------------------------------------------------
;; Strings the database cannot hold

;; Their pieces are named by their content, so they are never rewritten; like the
;; nodes, they stay when nothing names them any more.
(defn- fitted
  "`ops` with their stand-in in place of the strings that do not fit, and the ops
   that keep those texts."
  [ops]
  (let [texts (java.util.HashMap.)
        fit (fn fit [v]
              (cond
                (string? v) (let [s (database/stand-in v)]
                              (when-not (identical? s v) (.put texts s v))
                              s)
                (vector? v) (mapv fit v)
                :else v))
        ops (mapv (fn [op] (if (map? op) (update-vals op fit) (fit op))) ops)]
    (into ops
          (for [[id text] texts
                [i t] (map-indexed vector (pieces text))]
            {:blob/id (str id "#" i) :blob/part i :blob/text t}))))

(defn- joined
  "The text of the `[id part text]` rows of one blob."
  [rows]
  (str/join (map #(nth % 2) (sort-by second rows))))

(defn- unfitted
  "`entities` with every stand-in replaced by its text, and the other blob rows."
  [entities]
  (let [rows (for [b (vals entities) :when (:blob/id b)] [(:blob/id b) (:blob/part b) (:blob/text b)])
        by-id (group-by #(subs (first %) 0 (.lastIndexOf ^String (first %) "#")) rows)
        long? #(str/starts-with? % database/long-mark)
        texts (into {} (for [[id rows] by-id :when (long? id)] [id (joined rows)]))]
    {:entities (if (empty? texts)
                 entities
                 (update-vals entities (fn [m] (update-vals m #(get texts % %)))))
     :blobs (into {} (remove (comp long? key)) by-id)}))

;; ---------------------------------------------------------------------------
;; Both ways

(defn publication
  "`{:ops [..] :state state'}` that turns what `state` says is stored into `value`.
   Raises `:graph-store/not-storable` when the attributes cannot say `value`."
  [state value]
  (when-not (identical? (:propositions value) (:propositions (:value state)))
    (check-nodes! (:propositions value)))
  (let [props (prop-ops state (:propositions value))
        said (declared-ops (:value state) value)
        others (entry-ops state value)]
    {:ops (fitted (-> (vec (:ops others)) (into said) (into (:ops props))))
     :state {:value value :seqs (:seqs props) :parts (:parts others)}}))

(defn read-state
  "The state stored, from `entities`, `{eid {attr value}}` of the datoms of
   `attributes` with a ref as its eid; `empty-state` when there is none."
  [entities]
  (let [{:keys [entities blobs]} (unfitted entities)
        u (assoc (hanging (vals entities)) :ents entities)
        stored (->> entities
                    (filter (comp :prop/r val))
                    (sort-by (fn [[_ m]] [(:prop/seq m) (:prop/id m)])))]
    (if (and (empty? stored) (empty? blobs))
      empty-state
      (let [ps (mapv #(prop-of u (key %)) stored)
            texts (for [[id rows] blobs]
                    [(edn/read-string (joined rows)) (count rows) id])
            ordered (sort-by (fn [[[[tag]] _ _]] (if (= :key tag) 0 1)) texts)
            value (reduce (fn [acc [[[tag k k2] v] _ _]]
                            (if (= :key tag)
                              (assoc acc k v)
                              (assoc-in acc [k k2] v)))
                          {}
                          ordered)
            value (reduce (fn [acc kind]
                            (if (map? (get acc kind))
                              (update acc kind into (declared-of kind u))
                              acc))
                          value
                          (keys declared))]
        {:value (assoc value
                       :propositions ps
                       :prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) ps))
         :seqs (into {} (map (fn [[_ m]] [(:prop/id m) (:prop/seq m)])) stored)
         :parts (into {} (map (fn [[[k _] n _]] [k n])) texts)}))))
