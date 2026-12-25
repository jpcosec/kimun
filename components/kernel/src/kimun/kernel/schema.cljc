(ns kimun.kernel.schema
  "Minimal declarative EDN schema validator and JSON Schema projector (D8).
   Zero external dependencies: pure Clojure, no reader conditionals, no mutable
   state. Supports primitives (`:string`, `:non-blank-string`, `:keyword`,
   `:symbol`, `:boolean`, `:int`, `:number`, `:any`, `:nil`) and compound forms
   (`[:enum ...]`, `[:vector T]`, `[:set T]`, `[:tuple ...]`, `[:maybe T]`,
   `[:or ...]`, `[:map-of K V]`, `[:map {:closed? bool :doc s} [:k {:optional? bool :doc s} T] ...]`)."
  (:require [clojure.string :as str]
            [kimun.kernel.err :as err]))

(defn- err-entry
  "Constructs a single validation error map."
  [path schema value message]
  {:path (vec path)
   :schema schema
   :value value
   :message message})

(defn- parse-map-spec
  "Parses a `[:map opts? & entries]` schema into `{:opts m :entries [{:key :opts :schema}]}`."
  [schema]
  (let [body (rest schema)
        [opts entries] (if (and (seq body) (map? (first body)))
                         [(first body) (rest body)]
                         [{} body])]
    {:opts opts
     :entries (mapv (fn [entry]
                      (let [[k maybe-opts s] entry]
                        (if (map? maybe-opts)
                          {:key k :opts maybe-opts :schema s}
                          {:key k :opts {} :schema maybe-opts})))
                    entries)}))

(declare validate*)

(defn- validate-map
  "Validates value `v` against a `[:map ...]` schema."
  [schema v path]
  (if-not (map? v)
    [(err-entry path schema v (str "expected map, got " (pr-str v)))]
    (let [{:keys [opts entries]} (parse-map-spec schema)
          declared-keys (set (map :key entries))
          entry-errs
          (mapcat (fn [{:keys [key schema] eopts :opts}]
                    (if (contains? v key)
                      (validate* schema (get v key) (conj path key))
                      (when-not (:optional? eopts)
                        [(err-entry (conj path key) schema nil
                                    (str "missing required key " (pr-str key)))])))
                  entries)
          extra-errs
          (when (:closed? opts)
            (for [k (sort-by pr-str (remove declared-keys (keys v)))]
              (err-entry (conj path k) :closed (get v k)
                         (str "unexpected key " (pr-str k) " in closed map"))))]
      (vec (concat entry-errs extra-errs)))))

(defn- validate*
  "Returns a vector of validation error maps for `v` against `schema` at `path`."
  [schema v path]
  (cond
    (= :any schema) []
    (= :nil schema) (if (nil? v) [] [(err-entry path schema v "expected nil")])
    (= :string schema) (if (string? v) [] [(err-entry path schema v "expected string")])
    (= :non-blank-string schema)
    (if (and (string? v) (not (str/blank? v)))
      []
      [(err-entry path schema v "expected non-blank string")])
    (= :keyword schema) (if (keyword? v) [] [(err-entry path schema v "expected keyword")])
    (= :symbol schema) (if (symbol? v) [] [(err-entry path schema v "expected symbol")])
    (= :boolean schema) (if (boolean? v) [] [(err-entry path schema v "expected boolean")])
    (= :int schema) (if (int? v) [] [(err-entry path schema v "expected integer")])
    (= :number schema)
    (if (and (number? v) (not (and (double? v) (or (Double/isNaN v) (Double/isInfinite v)))))
      []
      [(err-entry path schema v "expected finite number")])
    (= :map schema) (if (map? v) [] [(err-entry path schema v "expected map")])

    (vector? schema)
    (let [tag (first schema)]
      (case tag
        :enum
        (let [allowed (set (rest schema))]
          (if (contains? allowed v)
            []
            [(err-entry path schema v (str "expected one of " (pr-str (vec (rest schema)))))]))

        :vector
        (if-not (vector? v)
          [(err-entry path schema v "expected vector")]
          (let [elem-schema (second schema)]
            (vec (mapcat (fn [i x] (validate* elem-schema x (conj path i)))
                         (range) v))))

        :set
        (if-not (set? v)
          [(err-entry path schema v "expected set")]
          (let [elem-schema (second schema)]
            (vec (mapcat (fn [x] (validate* elem-schema x (conj path x)))
                         (sort-by pr-str v)))))

        :tuple
        (let [elem-schemas (vec (rest schema))]
          (cond
            (not (vector? v))
            [(err-entry path schema v "expected tuple vector")]
            (not= (count elem-schemas) (count v))
            [(err-entry path schema v (str "expected tuple of length " (count elem-schemas)
                                           ", got " (count v)))]
            :else
            (vec (mapcat (fn [i s x] (validate* s x (conj path i)))
                         (range) elem-schemas v))))

        :maybe
        (if (nil? v)
          []
          (validate* (second schema) v path))

        :or
        (let [alts (rest schema)]
          (if (some #(empty? (validate* % v path)) alts)
            []
            [(err-entry path schema v (str "value matched none of " (pr-str (vec alts))))]))

        :map-of
        (if-not (map? v)
          [(err-entry path schema v "expected map")]
          (let [[_ k-schema v-schema] schema]
            (vec (mapcat (fn [[k val]]
                           (concat (validate* k-schema k (conj path [:key k]))
                                   (validate* v-schema val (conj path k))))
                         v))))

        :map
        (validate-map schema v path)

        [(err-entry path schema v (str "unknown schema combinator " (pr-str tag)))]))

    :else
    [(err-entry path schema v (str "invalid schema " (pr-str schema)))]))

(defn validate
  "Validates `value` against declarative EDN `schema`.
   Returns `{:ok? bool :errors [{:path :schema :value :message}]}`."
  [schema value]
  (let [errs (validate* schema value [])]
    {:ok? (empty? errs)
     :errors errs}))

(defn valid?
  "True when `value` conforms to declarative EDN `schema`."
  [schema value]
  (:ok? (validate schema value)))

(defn assert-valid!
  "Returns `value` when it conforms to `schema`; otherwise raises
   `:schema/invalid` with structured `:errors`."
  ([schema value] (assert-valid! schema value "schema validation failed"))
  ([schema value message]
   (let [res (validate schema value)]
     (when-not (:ok? res)
       (err/raise :schema/invalid message {:schema schema :value value :errors (:errors res)}))
     value)))

(defn- key->json-name
  "Converts a map key (keyword/symbol/string) into its JSON property name string."
  [k]
  (cond
    (keyword? k) (name k)
    (symbol? k) (name k)
    :else (str k)))

(defn schema->json-schema
  "Deterministically projects a declarative EDN `schema` into a JSON Schema map
   suitable for MCP `inputSchema` definitions."
  [schema]
  (cond
    (= :any schema) {}
    (= :nil schema) {:type "null"}
    (= :string schema) {:type "string"}
    (= :non-blank-string schema) {:type "string" :minLength 1}
    (= :keyword schema) {:type "string"}
    (= :symbol schema) {:type "string"}
    (= :boolean schema) {:type "boolean"}
    (= :int schema) {:type "integer"}
    (= :number schema) {:type "number"}
    (= :map schema) {:type "object"}

    (vector? schema)
    (case (first schema)
      :enum {:enum (mapv (fn [x]
                           (cond (keyword? x) (name x)
                                 (symbol? x) (name x)
                                 :else x))
                         (rest schema))}
      :vector {:type "array" :items (schema->json-schema (second schema))}
      :set {:type "array" :uniqueItems true :items (schema->json-schema (second schema))}
      :tuple {:type "array"
              :prefixItems (mapv schema->json-schema (rest schema))
              :minItems (count (rest schema))
              :maxItems (count (rest schema))}
      :maybe {:anyOf [(schema->json-schema (second schema)) {:type "null"}]}
      :or {:anyOf (mapv schema->json-schema (rest schema))}
      :map-of {:type "object" :additionalProperties (schema->json-schema (nth schema 2))}
      :map
      (let [{:keys [opts entries]} (parse-map-spec schema)
            props (into (sorted-map)
                        (map (fn [{:keys [key schema] eopts :opts}]
                               (let [base (schema->json-schema schema)
                                     with-doc (if-let [d (:doc eopts)]
                                                (assoc base :description d)
                                                base)]
                                 [(key->json-name key) with-doc])))
                        entries)
            required (vec (for [{:keys [key] eopts :opts} entries
                                :when (not (:optional? eopts))]
                            (key->json-name key)))]
        (cond-> {:type "object"
                 :properties props
                 :additionalProperties (if (:closed? opts) false true)}
          (seq required) (assoc :required required)
          (:doc opts) (assoc :description (:doc opts))))
      {})

    :else {}))
