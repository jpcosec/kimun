(ns kimun.specir-core.core
  "Minimal closed Ring 1 declarative DSL over `kimun.graph.interface.db` (`D9`).
   Expands ~10 architectural primitives (`Class`, `Interface`, `Brick`, `Piece`,
   `Port`, `DataType`, `Field`, `Effect`, `Constraint`, `Anchor`) directly into
   `(R A B)` propositions in context `\"specir.core\"`.

   Strict isolation: depends only on `base` and `graph` (zero imports of
   `declare`, `pkg`, `rdf`, `views`, `typing`, `session`, `ops`, or Python)."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.schema :as schema]
            [kimun.graph.interface.db :as db]))

(def context-name
  "Canonical graph context storing all `specir.core` propositions."
  "specir.core")

(def primitive-kinds
  "The closed set of entity kinds in `specir.core` (`D9`)."
  #{"Class" "Interface" "Brick" "Piece" "Port" "DataType" "Field" "Effect" "Constraint" "Anchor"})

(def specir-relations
  "Closed relation catalog of `specir.core`: `{local-name {:kind :doc}}`."
  {"isa"            {:kind :object   :doc "Entity A is an instance of specir.core primitive kind B."}
   "extends"        {:kind :object   :doc "Class/Interface/DataType A inherits from B."}
   "implements"     {:kind :object   :doc "Brick or Piece A implements Interface B."}
   "has-port"       {:kind :object   :doc "Brick, Piece, or Interface A declares Port B."}
   "port-direction" {:kind :property :doc "Port A has direction B (`in` or `out`)."}
   "port-type"      {:kind :object   :doc "Port A carries DataType B."}
   "connects"       {:kind :object   :doc "Directed dataflow edge from output Port A to input Port B."}
   "has-field"      {:kind :object   :doc "DataType A declares Field B."}
   "field-type"     {:kind :property :doc "Field A has scalar/datatype type B."}
   "has-effect"     {:kind :property :doc "Brick, Piece, or Port A declares Effect B."}
   "has-constraint" {:kind :property :doc "Entity A carries Constraint B."}
   "anchored-at"    {:kind :property :doc "Entity A is anchored at locator/path B."}
   "doc"            {:kind :datatype :doc "Entity A has documentation string B."}})

(def primitives
  "Authoritative manifest of all `specir.core` primitive kinds and relations.
   Downstream projections (e.g. `kimun.specir-rdf.core`) must cover every
   entry here with `:lost []`."
  {:context context-name
   :kinds primitive-kinds
   :relations (set (map #(str context-name "/" %) (keys specir-relations)))})

(defn- qrel
  "Qualifies a local relation name with `specir.core/`."
  [r]
  (let [s (if (keyword? r) (name r) (str r))]
    (if (str/includes? s "/") s (str context-name "/" s))))

(defn- sym-node
  "Normalizes an entity name (symbol/keyword/string) into a canonical graph term."
  [x]
  (cond
    (and (map? x) (contains? x :term)) x
    (symbol? x) {:term (str x)}
    (keyword? x) {:term (if-let [ns-p (namespace x)] (str ns-p "/" (name x)) (name x))}
    (string? x) {:term x}
    :else (err/raise :specir/invalid-entity (str "invalid specir.core entity: " (pr-str x)) {:value x})))

(defn- assert-op
  "Builds an `:assert` transaction op in context `specir.core`: `:datatype`
   relations keep string/number/boolean literals; `:object` relations always
   wrap `b` as a `{:term ...}` node."
  [r a b]
  (let [qr (qrel r)
        local (last (str/split qr #"/" -1))
        rel-kind (get-in specir-relations [local :kind] :property)
        b-node (cond
                 (= :object rel-kind) (sym-node b)
                 (or (string? b) (number? b) (boolean? b)) b
                 :else (sym-node b))]
    {:op :assert
     :r qr
     :a (sym-node a)
     :b b-node
     :context context-name
     :how :declared}))

(defn- assert-prop-op
  "Builds an `:assert` op preserving literal/map values for `:property` relations."
  [r a b]
  {:op :assert
   :r (qrel r)
   :a (sym-node a)
   :b (if (or (symbol? b) (keyword? b)) (sym-node b) b)
   :context context-name
   :how :declared})

(defn init-db
  "Registers all closed `specir.core` relations into `db` (or a fresh `empty-db`)."
  ([host] (init-db host (db/empty-db)))
  ([host base-db]
   (let [rel-ops (for [[r {:keys [kind doc]}] (sort-by key specir-relations)
                       :let [qr (qrel r)]
                       :when (not (get-in base-db [:relations qr]))]
                   {:op :def-relation
                    :relation qr
                    :kind kind
                    :doc doc
                    :context context-name
                    :how :declared})]
     (if (seq rel-ops)
       (db/transact base-db host (vec rel-ops))
       base-db))))

(defn def-class
  "Declares a `Class` entity in `db` with optional `:extends` and `:doc`."
  ([host d name-sym] (def-class host d name-sym {}))
  ([host d name-sym {:keys [extends doc]}]
   (let [ops (cond-> [(assert-op "isa" name-sym "Class")]
               extends (into (map #(assert-op "extends" name-sym %) (if (coll? extends) extends [extends])))
               doc (conj (assert-op "doc" name-sym doc)))]
     (db/transact d host ops))))

(defn def-interface
  "Declares an `Interface` entity in `db` with optional `:extends`, `:ports`, and `:doc`."
  ([host d name-sym] (def-interface host d name-sym {}))
  ([host d name-sym {:keys [extends ports doc]}]
   (let [base-ops (cond-> [(assert-op "isa" name-sym "Interface")]
                    extends (into (map #(assert-op "extends" name-sym %) (if (coll? extends) extends [extends])))
                    doc (conj (assert-op "doc" name-sym doc)))
         port-ops (mapcat (fn [{:keys [name direction type doc]}]
                            (let [pid (str (if (symbol? name-sym) name-sym (str name-sym)) "." (clojure.core/name name))]
                              (cond-> [(assert-op "isa" pid "Port")
                                       (assert-op "has-port" name-sym pid)
                                       (assert-prop-op "port-direction" pid (clojure.core/name direction))
                                       (assert-op "port-type" pid type)]
                                doc (conj (assert-op "doc" pid doc)))))
                          ports)]
     (db/transact d host (vec (concat base-ops port-ops))))))

(defn def-port
  "Declares a `Port` belonging to `owner` with `:direction` (`:in`/`:out`), `:type`,
   optional `:effect`, `:constraint`, and `:doc`."
  [host d owner port-name {:keys [direction type effect constraint doc]}]
  (schema/assert-valid! [:enum :in :out "in" "out"] direction "port direction must be :in or :out")
  (let [pid (str (if (symbol? owner) owner (str owner)) "." (if (keyword? port-name) (name port-name) (str port-name)))
        ops (cond-> [(assert-op "isa" pid "Port")
                     (assert-op "has-port" owner pid)
                     (assert-prop-op "port-direction" pid (if (keyword? direction) (name direction) (str direction)))
                     (assert-op "port-type" pid type)]
              effect (conj (assert-prop-op "has-effect" pid effect))
              constraint (conj (assert-prop-op "has-constraint" pid (pr-str constraint)))
              doc (conj (assert-op "doc" pid doc)))]
    (db/transact d host ops)))

(defn def-brick
  "Declares a `Brick` (or `Piece` when `kind` is `\"Piece\"`) with optional
   `:implements`, `:extends`, `:ports`, `:effects`, `:constraints`, `:anchor`, and `:doc`."
  ([host d name-sym opts] (def-brick host d "Brick" name-sym opts))
  ([host d kind name-sym {:keys [implements extends ports effects constraints anchor doc]}]
   (let [base-ops (cond-> [(assert-op "isa" name-sym kind)]
                    extends (into (map #(assert-op "extends" name-sym %) (if (coll? extends) extends [extends])))
                    implements (into (map #(assert-op "implements" name-sym %) (if (coll? implements) implements [implements])))
                    effects (into (map #(assert-prop-op "has-effect" name-sym %) (if (coll? effects) effects [effects])))
                    constraints (into (map #(assert-prop-op "has-constraint" name-sym (if (string? %) % (pr-str %)))
                                           (if (coll? constraints) constraints [constraints])))
                    anchor (conj (assert-prop-op "anchored-at" name-sym anchor))
                    doc (conj (assert-op "doc" name-sym doc)))
         d1 (db/transact d host base-ops)]
     (reduce (fn [acc p]
               (def-port host acc name-sym (:name p) p))
             d1
             ports))))

(defn def-piece
  "Declares a `Piece` (atomic composable unit, analogous to a lego in `legos`)."
  [host d name-sym opts]
  (def-brick host d "Piece" name-sym opts))

(defn def-datatype
  "Declares a `DataType` entity with optional `:extends`, `:fields`, `:constraints`, and `:doc`."
  ([host d name-sym] (def-datatype host d name-sym {}))
  ([host d name-sym {:keys [extends fields constraints doc]}]
   (let [base-ops (cond-> [(assert-op "isa" name-sym "DataType")]
                    extends (into (map #(assert-op "extends" name-sym %) (if (coll? extends) extends [extends])))
                    constraints (into (map #(assert-prop-op "has-constraint" name-sym (if (string? %) % (pr-str %)))
                                           (if (coll? constraints) constraints [constraints])))
                    doc (conj (assert-op "doc" name-sym doc)))
         field-ops (mapcat (fn [{:keys [name type doc]}]
                             (let [fid (str (if (symbol? name-sym) name-sym (str name-sym)) "." (clojure.core/name name))]
                               (cond-> [(assert-op "isa" fid "Field")
                                        (assert-op "has-field" name-sym fid)
                                        (assert-prop-op "field-type" fid (if (keyword? type) (clojure.core/name type) (str type)))]
                                 doc (conj (assert-op "doc" fid doc)))))
                           fields)]
     (db/transact d host (vec (concat base-ops field-ops))))))

(defn def-field
  "Declares a standalone `Field` on `datatype` with `:type` and optional `:doc`."
  [host d datatype field-name {:keys [type doc]}]
  (let [fid (str (if (symbol? datatype) datatype (str datatype)) "." (if (keyword? field-name) (name field-name) (str field-name)))
        ops (cond-> [(assert-op "isa" fid "Field")
                     (assert-op "has-field" datatype fid)
                     (assert-prop-op "field-type" fid (if (keyword? type) (name type) (str type)))]
              doc (conj (assert-op "doc" fid doc)))]
    (db/transact d host ops)))

(defn def-effect
  "Declares an `Effect` entity and optionally binds it to `:on` entity."
  ([host d eff-name] (def-effect host d eff-name {}))
  ([host d eff-name {:keys [on doc]}]
   (let [ops (cond-> [(assert-op "isa" eff-name "Effect")]
               on (conj (assert-prop-op "has-effect" on eff-name))
               doc (conj (assert-op "doc" eff-name doc)))]
     (db/transact d host ops))))

(defn def-constraint
  "Declares a `Constraint` entity with `:expr` (EDN schema/rule) and optional `:on` entity."
  [host d c-name {:keys [on expr doc]}]
  (let [ops (cond-> [(assert-op "isa" c-name "Constraint")
                     (assert-prop-op "has-constraint" (or on c-name) (if (string? expr) expr (pr-str expr)))]
              doc (conj (assert-op "doc" c-name doc)))]
    (db/transact d host ops)))

(defn def-anchor
  "Declares an `Anchor` entity linking `:on` entity to locator string `:locator`."
  [host d a-name {:keys [on locator doc]}]
  (let [ops (cond-> [(assert-op "isa" a-name "Anchor")
                     (assert-prop-op "anchored-at" (or on a-name) locator)]
              doc (conj (assert-op "doc" a-name doc)))]
    (db/transact d host ops)))

(defn def-doc
  "Attaches documentation string `doc-str` to `entity` in `db`."
  [host d entity doc-str]
  (db/transact d host [(assert-op "doc" entity doc-str)]))

(defn connect
  "Connects output port `from-port` to input port `to-port`."
  [host d from-port to-port]
  (db/transact d host [(assert-op "connects" from-port to-port)]))

(defn compile-spec
  "Compiles a sequence of declarative spec maps `forms` into an immutable
   `specir.core` `db` (optionally extending `base-db`).
   Each form is `{:op :class|:interface|:brick|:piece|:datatype|:port|:field|:effect|:constraint|:anchor|:doc|:connect ...}`."
  ([host forms] (compile-spec host (db/empty-db) forms))
  ([host base-db forms]
   (reduce (fn [acc form]
             (case (:op form)
               :class      (def-class host acc (:name form) form)
               :interface  (def-interface host acc (:name form) form)
               :brick      (def-brick host acc (:name form) form)
               :piece      (def-piece host acc (:name form) form)
               :datatype   (def-datatype host acc (:name form) form)
               :port       (def-port host acc (:owner form) (:name form) form)
               :field      (def-field host acc (:datatype form) (:name form) form)
               :effect     (def-effect host acc (:name form) form)
               :constraint (def-constraint host acc (:name form) form)
               :anchor     (def-anchor host acc (:name form) form)
               :doc        (def-doc host acc (:entity form) (:doc form))
               :connect    (connect host acc (:from form) (:to form))
               (err/raise :specir/unknown-op (str "unknown specir.core op: " (pr-str (:op form))) {:form form})))
           (init-db host base-db)
           forms)))

;; ---------------------------------------------------------------------------
;; Static connection and interface conformance checker

(defn- node-term
  "Extracts string term name from proposition node `n`."
  [n]
  (cond
    (and (map? n) (contains? n :term)) (:term n)
    (string? n) n
    (symbol? n) (str n)
    (keyword? n) (name n)
    :else (pr-str n)))

(defn- spec-props
  "Propositions in `db` belonging to context `specir.core`."
  [d]
  (filter #(= context-name (:context %)) (:propositions d)))

(defn- rel-map
  "Groups propositions of `r-local` as `{a-term -> [b-term ...]}`."
  [props r-local]
  (let [qr (qrel r-local)]
    (reduce (fn [acc p]
              (if (= qr (:r p))
                (update acc (node-term (:a p)) (fnil conj []) (node-term (:b p)))
                acc))
            {}
            props)))

(defn- super-types
  "Transitive closure of `extends` starting from `t` (including `t`)."
  [extends-m t]
  (loop [seen #{t} queue [t]]
    (if (empty? queue)
      seen
      (let [cur (peek queue)
            nxt (remove seen (get extends-m cur))]
        (recur (into seen nxt) (into (pop queue) nxt))))))

(defn- subtype?
  "True when `sub` equals `sup` or inherits from `sup` via `extends`."
  [extends-m sub sup]
  (contains? (super-types extends-m sub) sup))

(defn- port-local-name
  "Extracts the local port name after the last `.` in `port-id`."
  [port-id]
  (let [idx (str/last-index-of port-id ".")]
    (if idx (subs port-id (inc idx)) port-id)))

(defn- all-ports-of
  "Collects all declared port ids of `owner` and its transitive `extends` supertypes."
  [has-port-m extends-m owner]
  (mapcat #(get has-port-m %) (sort (super-types extends-m owner))))

(defn check-spec
  "Statically checks a `specir.core` `db` for:
   - connection direction (`out` -> `in`),
   - connection type compatibility (`from-type` subtype of `to-type`),
   - interface port implementation completeness and type compatibility.
   Returns `{:ok? bool :violations [...]}`."
  [d]
  (let [props (spec-props d)
        extends-m (rel-map props "extends")
        impl-m (rel-map props "implements")
        has-port-m (rel-map props "has-port")
        dir-m (rel-map props "port-direction")
        ptype-m (rel-map props "port-type")
        connects-m (rel-map props "connects")
        conn-violations
        (for [[from tos] (sort-by key connects-m)
              to (sort tos)
              :let [from-dir (first (get dir-m from))
                    to-dir (first (get dir-m to))
                    from-type (first (get ptype-m from))
                    to-type (first (get ptype-m to))]
              v (cond-> []
                  (not= "out" from-dir)
                  (conj {:code :specir/port-direction-mismatch
                         :from from :to to :expected "out" :actual from-dir
                         :message (str "source port " from " must have direction out, got " from-dir)})
                  (not= "in" to-dir)
                  (conj {:code :specir/port-direction-mismatch
                         :from from :to to :expected "in" :actual to-dir
                         :message (str "target port " to " must have direction in, got " to-dir)})
                  (and from-type to-type (not (subtype? extends-m from-type to-type)))
                  (conj {:code :specir/port-type-mismatch
                         :from from :to to :from-type from-type :to-type to-type
                         :message (str "incompatible port connection " from " (" from-type ") -> " to " (" to-type ")")}))]
          v)
        impl-violations
        (for [[brick ifaces] (sort-by key impl-m)
              iface (sort ifaces)
              :let [brick-ports (into {} (map (fn [pid] [(port-local-name pid) pid])
                                              (all-ports-of has-port-m extends-m brick)))]
              iface-pid (sort (all-ports-of has-port-m extends-m iface))
              :let [lname (port-local-name iface-pid)
                    b-pid (get brick-ports lname)
                    i-dir (first (get dir-m iface-pid))
                    i-type (first (get ptype-m iface-pid))
                    b-dir (when b-pid (first (get dir-m b-pid)))
                    b-type (when b-pid (first (get ptype-m b-pid)))]
              v (cond
                  (nil? b-pid)
                  [{:code :specir/missing-interface-port
                    :brick brick :interface iface :port lname
                    :message (str brick " implements " iface " but misses port " lname)}]

                  (not= i-dir b-dir)
                  [{:code :specir/port-direction-mismatch
                    :brick brick :interface iface :port lname :expected i-dir :actual b-dir
                    :message (str brick "." lname " direction " b-dir " != interface " i-dir)}]

                  (and i-type b-type (not (subtype? extends-m b-type i-type)))
                  [{:code :specir/port-type-mismatch
                    :brick brick :interface iface :port lname :expected i-type :actual b-type
                    :message (str brick "." lname " type " b-type " is not compatible with " i-type)}]

                  :else [])]
          v)
        violations (vec (concat conn-violations impl-violations))]
    {:ok? (empty? violations)
     :violations violations}))
