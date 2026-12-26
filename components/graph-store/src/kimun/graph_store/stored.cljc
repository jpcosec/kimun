(ns kimun.graph-store.stored
  "A kernel `db` map as the entities of `kimun.database.interface`, and back without loss.

   A state is `{:value m :seqs {prop-id n} :parts {entry-key n}}`: what is stored,
   the order of its propositions and how many pieces each other entry takes. A
   proposition and its anchorings are queryable entities; what their attributes do
   not say is kept apart, as the difference with what they rebuild. Every other
   entry of `m` is stored as EDN cut in pieces. A string the database cannot hold
   is stored as its stand-in, and its text in pieces under that name."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.database.interface :as database]
            [kimun.kernel.interface.canon :as canon]
            [kimun.graph.interface.types :as types]
            [kimun.host.interface :as host]
            [kimun.datom-mapping.interface.datalog :as datalog]))

(def ^:private piece 4000)

(def attributes
  "The attributes whose datoms rebuild a state (`read-state`)."
  [:entity/id :entity/kind :term/name :anchor/path :anchor/locator-edn :files/pattern
   :generated/path :literal/lexical :literal/datatype :literal/lang
   :prop/id :prop/r :prop/a :prop/b :prop/context :prop/source-file :prop/seq
   :prop/extra-edn :proposition/how :proposition/by
   :anchoring/id :anchoring/prop :anchoring/seq :anchoring/file :anchoring/line
   :anchoring/how :anchoring/by :anchoring/reason :anchoring/replaces :anchoring/extra-edn
   :blob/id :blob/part :blob/text])

(def empty-state
  "The state of a database nothing was published to."
  {:value nil :seqs {} :parts {}})

(defn- edn-str [v]
  (binding [*print-length* nil *print-level* nil] (pr-str v)))

;; `rebuilt` is what the attributes say; `actual` what was asserted.
(defn- overrides
  "What `actual` says and `rebuilt` does not, as `{:set m :del ks}`, or nil."
  [rebuilt actual]
  (let [s (into {} (remove (fn [[k v]] (and (contains? rebuilt k) (= v (get rebuilt k))))) actual)
        d (vec (remove #(contains? actual %) (keys rebuilt)))]
    (when (or (seq s) (seq d))
      (cond-> {} (seq s) (assoc :set s) (seq d) (assoc :del d)))))

(defn- override [rebuilt extra-edn]
  (if extra-edn
    (let [{s :set d :del} (edn/read-string extra-edn)]
      (apply dissoc (merge rebuilt s) d))
    rebuilt))

(defn- only
  "Entries of `m` whose value passes the predicate paired with its key."
  [m preds]
  (into {} (keep (fn [[k pred]] (let [v (get m k)] (when (pred v) [k v])))) preds))

(defn- some-entries [m]
  (into {} (filter (comp some? val)) m))

;; ---------------------------------------------------------------------------
;; Nodes

(defn- node-attrs
  "The attributes of the entity of `node`: a function of its id."
  [node]
  (let [kind (types/node-kind node)]
    (merge
     {:entity/id (datalog/node-entity-id node) :entity/kind kind}
     (case kind
       :term (only {:term/name (:term node)} {:term/name string?})
       :anchor (let [{:keys [path locator]} (:anchor node)]
                 (cond-> (only {:anchor/path path} {:anchor/path string?})
                   (seq locator) (assoc :anchor/locator-edn (edn-str (vec locator)))))
       :files (only {:files/pattern (:files node)} {:files/pattern string?})
       :generated (only {:generated/path (get-in node [:generated :path])} {:generated/path string?})
       :proposition (only {:prop/id (:proposition node)} {:prop/id string?})
       :literal (cond
                  (string? node) {:literal/lexical node}
                  (map? node) (only {:literal/lexical (:literal node)
                                     :literal/datatype (:datatype node)
                                     :literal/lang (:lang node)}
                                    {:literal/lexical string?
                                     :literal/datatype string?
                                     :literal/lang string?})
                  :else {})
       {}))))

(defn- attrs->node
  "The node the entity `m` says, or nil."
  [m]
  (case (:entity/kind m)
    :term {:term (:term/name m)}
    :anchor {:anchor (cond-> {:path (:anchor/path m)}
                       (:anchor/locator-edn m)
                       (assoc :locator (edn/read-string (:anchor/locator-edn m))))}
    :files {:files (:files/pattern m)}
    :generated {:generated {:path (:generated/path m)}}
    :proposition {:proposition (:prop/id m)}
    :literal (let [{:literal/keys [lexical datatype lang]} m]
               (cond
                 (or datatype lang) (some-entries {:literal lexical :datatype datatype :lang lang})
                 :else lexical))
    nil))

;; ---------------------------------------------------------------------------
;; Propositions

(defn- at-of [attrs]
  (some-entries {:file (:anchoring/file attrs) :line (:anchoring/line attrs)}))

(defn- also-of [attrs]
  (some-entries {:file (:anchoring/file attrs)
                 :line (:anchoring/line attrs)
                 :how (:anchoring/how attrs)
                 :by (:anchoring/by attrs)
                 :reason (:anchoring/reason attrs)
                 :replaces (:anchoring/replaces attrs)}))

(defn- anchoring
  "The anchoring number `i` of proposition `id`, from the entry `e`, and `how` and
   `by` for the first one, which is where the proposition was first said."
  [id i rebuild e how by]
  (let [attrs (merge {:anchoring/id (str id "#" i)
                      :anchoring/prop [:prop/id id]
                      :anchoring/seq i}
                     (only {:anchoring/file (:file e)
                            :anchoring/line (:line e)
                            :anchoring/how how
                            :anchoring/by by
                            :anchoring/reason (:reason e)
                            :anchoring/replaces (:replaces e)}
                           {:anchoring/file string?
                            :anchoring/line int?
                            :anchoring/how keyword?
                            :anchoring/by string?
                            :anchoring/reason string?
                            :anchoring/replaces string?}))
        extra (overrides (rebuild attrs) e)]
    (cond-> attrs extra (assoc :anchoring/extra-edn (edn-str extra)))))

(defn- prop-anchorings [{:keys [id at also-at how by]}]
  (into (if (map? at) [(anchoring id 0 at-of at how by)] [])
        (map-indexed (fn [i e] (anchoring id (inc i) also-of e (:how e) (:by e))))
        also-at))

(defn- rebuild-prop
  "The proposition of the pulled entity `m` and its anchorings `as`."
  [m as]
  (let [as (sort-by :anchoring/seq as)
        first-a (first (filter #(zero? (:anchoring/seq %)) as))
        also (mapv #(override (also-of %) (:anchoring/extra-edn %))
                   (remove #(zero? (:anchoring/seq %)) as))]
    (override
     (cond-> {:r (:prop/r m)
              :a (attrs->node (:prop/a m))
              :b (attrs->node (:prop/b m))
              :context (:prop/context m)
              :at (when first-a (override (at-of first-a) (:anchoring/extra-edn first-a)))
              :id (:prop/id m)
              :how (:proposition/how m)
              :by (:proposition/by m)}
       (seq also) (assoc :also-at also))
     (:prop/extra-edn m))))

(defn- prop-entities
  "`{:nodes [..] :prop m :anchorings [..]}` of proposition `p` at position `n`."
  [{:keys [id r a b context how by] :as p} n]
  (let [na (node-attrs a)
        nb (node-attrs b)
        anchorings (prop-anchorings p)
        m (merge {:prop/id id
                  :entity/id (str "prop:" id)
                  :entity/kind :proposition
                  :prop/r r
                  :prop/a [:entity/id (:entity/id na)]
                  :prop/b [:entity/id (:entity/id nb)]
                  :prop/seq n}
                 (only {:prop/context context
                        :prop/source-file (if (= :declared how)
                                            (get-in p [:at :file])
                                            (or (get-in p [:source :path]) (get-in p [:at :file])))
                        :proposition/how how
                        :proposition/by by}
                       {:prop/context string?
                        :prop/source-file string?
                        :proposition/how keyword?
                        :proposition/by string?}))
        rebuilt (rebuild-prop (assoc m :prop/a na :prop/b nb) anchorings)
        extra (overrides rebuilt p)]
    {:nodes [na nb]
     :prop (cond-> m extra (assoc :prop/extra-edn (edn-str extra)))
     :anchorings anchorings}))

(defn- gone
  "Ops taking out of entity `id-ref` the attributes `old` had and `new` has not."
  [id-ref old new]
  (for [k (keys old) :when (not (contains? new k))]
    [:db/retract id-ref k]))

(defn- prop-ops
  "Ops and positions that turn the propositions of `state` into `props`. Positions
   only grow along `props`; a stored one is kept while it does."
  [{:keys [value seqs]} props]
  (let [before (into {} (map (juxt :id identity)) (:propositions value))]
    (loop [ps (seq props), last-n -1, ops (transient []), seqs' (transient {})]
      (if-not ps
        (let [seqs' (persistent! seqs')]
          {:seqs seqs'
           :ops (into (persistent! ops)
                      (mapcat (fn [[id p]]
                                (when-not (contains? seqs' id)
                                  (let [{m :prop as :anchorings} (prop-entities p (get seqs id 0))]
                                    (concat
                                     (gone [:prop/id id] (dissoc m :prop/id :entity/id :entity/kind) {})
                                     (for [a as]
                                       [:db/retractEntity [:anchoring/id (:anchoring/id a)]]))))))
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
                    (let [new (prop-entities p n)
                          was (when old (prop-entities old n))
                          ids (into #{} (map :anchoring/id) (:anchorings new))]
                      (as-> ops o
                        (reduce conj! o (:nodes new))
                        (reduce conj! (conj! o (:prop new)) (:anchorings new))
                        (reduce conj! o (gone [:prop/id id] (:prop was) (:prop new)))
                        (reduce (fn [o a]
                                  (if (ids (:anchoring/id a))
                                    (let [b (first (filter #(= (:anchoring/id %) (:anchoring/id a))
                                                           (:anchorings new)))]
                                      (reduce conj! o (gone [:anchoring/id (:anchoring/id a)] a b)))
                                    (conj! o [:db/retractEntity [:anchoring/id (:anchoring/id a)]])))
                                o
                                (:anchorings was)))))]
          (recur (next ps) (long n) ops (assoc! seqs' id n)))))))

;; ---------------------------------------------------------------------------
;; The other entries

(defn- entries
  "`value` without its propositions, one entry per thing that can change alone."
  [value]
  (reduce-kv (fn [acc k v]
               (if (map? v)
                 (reduce-kv (fn [acc k2 v2] (assoc acc [:entry k k2] v2))
                            (assoc acc [:key k] (empty v))
                            v)
                 (assoc acc [:key k] v)))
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
  "`{:ops [..] :state state'}` that turns what `state` says is stored into `value`."
  [state value]
  (let [props (prop-ops state (:propositions value))
        others (entry-ops state value)]
    {:ops (fitted (into (vec (:ops others)) (:ops props)))
     :state {:value value :seqs (:seqs props) :parts (:parts others)}}))

(defn read-state
  "The state stored, from `entities`, `{eid {attr value}}` of the datoms of
   `attributes` with a ref as its eid; `empty-state` when there is none."
  [entities]
  (let [{:keys [entities blobs]} (unfitted entities)
        all (vals entities)
        ms (->> all
                (filter :prop/r)
                (map #(assoc % :prop/a (get entities (:prop/a %)) :prop/b (get entities (:prop/b %))))
                (sort-by (juxt :prop/seq :prop/id)))
        by-prop (group-by #(:prop/id (get entities (:anchoring/prop %))) (filter :anchoring/id all))]
   (if (and (empty? ms) (empty? blobs))
    empty-state
    (let [ps (mapv #(rebuild-prop % (get by-prop (:prop/id %))) ms)
          texts (for [[id rows] blobs]
                  [(edn/read-string (joined rows)) (count rows) id])
          ordered (sort-by (fn [[[[tag]] _ _]] (if (= :key tag) 0 1)) texts)
          value (reduce (fn [acc [[[tag k k2] v] _ _]]
                          (if (= :key tag)
                            (assoc acc k v)
                            (assoc-in acc [k k2] v)))
                        {}
                        ordered)]
      {:value (assoc value
                     :propositions ps
                     :prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) ps))
       :seqs (into {} (map (juxt :prop/id :prop/seq)) ms)
       :parts (into {} (map (fn [[[k _] n _]] [k n])) texts)}))))
