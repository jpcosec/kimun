(ns sldb.migrate
  "Quarantined Ring 4 migrator package for retired legacy SLDB JSON formats
   (`sldb_kgdb_semantic_export` v1/v2 and native `KnowledgeNode` snapshots).
   Emits canonical Ring 0 `:assert` ops over `sldb.onto` and `dcterms` with
   explicit `:lost` catalog inside standard `kimun.ops.envelope` responses."
  (:require [clojure.string :as str]
            [kimun.ops.interface.envelope :as envelope]))

(def supported-export-versions
  "Supported versions of the legacy `sldb_kgdb_semantic_export` contract."
  #{1 2})

(def semantic-export-lost
  "Explicit catalog of fields discarded when lowering `sldb_kgdb_semantic_export` v1/v2 to Ring 0."
  [{:what :store-hash-a :reason "store runtime hash_a belongs to retired .sldb indexes"}
   {:what :byte-line-offsets :reason "section line_start/line_end live in filesystem anchors"}
   {:what :runtime-cache-paths :reason "runtime YAML cache paths are derived indexes"}])

(def knowledge-node-lost
  "Explicit catalog of fields discarded when lowering `KnowledgeNode` snapshots to Ring 0."
  [{:what :node-facets-bag :reason "raw facet JSON maps are not normalized ontologies unless typed in sldb.onto"}
   {:what :edge-metadata-bag :reason "untyped per-edge JSON metadata maps have no Ring 0 relation"}])

(defn- assert-op
  "Builds one `:declared` `:assert` operation under `sldb.migrate` context."
  [r a b]
  {:op :assert
   :r r
   :a a
   :b b
   :context "sldb.migrate"
   :how :declared
   :by "sldb/migrate"
   :at nil})

(defn migrate-semantic-export
  "Translates an `sldb_kgdb_semantic_export` v1 or v2 map `payload` into
   canonical Ring 0 `:assert` operations wrapped in `kimun.ops.envelope`.
   Rejects unknown contracts/versions via `envelope/failure`."
  [payload]
  (let [contract (when (map? payload) (get payload "contract"))
        cname (get contract "name")
        cver (get contract "version")]
    (cond
      (not (map? payload))
      (envelope/failure :sldb/bad-migration-input "semantic export payload must be a map" {} 2)

      (or (not= "sldb_kgdb_semantic_export" cname)
          (not (contains? supported-export-versions cver)))
      (envelope/failure :sldb/unsupported-export
                        (str "expected contract sldb_kgdb_semantic_export v1/v2, got "
                             (pr-str cname) " v" (pr-str cver))
                        {:contract contract}
                        2)

      :else
      (let [models (vec (get payload "models"))
            docs (vec (get payload "documents"))
            sections (vec (get payload "sections"))
            dag-nodes (vec (get-in payload ["semantic_dag" "nodes"]))
            m-ops (mapcat (fn [m]
                            (let [mid (str "sldb.onto/model:" (get m "name"))
                                  node {:term mid}]
                              (cond-> [(assert-op "vocab.rdf/type" node {:term "sldb.onto/Model"})
                                       (assert-op "sldb.onto/model-name" node (str (get m "name")))]
                                (seq (get m "path"))
                                (conj (assert-op "dcterms/identifier" node (str (get m "path")))))))
                          models)
            d-ops (mapcat (fn [d]
                            (let [path (get d "path")
                                  did (str (get d "id"))
                                  subj (if (seq path)
                                         {:anchor {:path path :locator []}}
                                         {:term (str "sldb.onto/doc:" did)})
                                  model-term {:term (str "sldb.onto/model:" (get d "model"))}]
                              (concat
                               (cond-> [(assert-op "vocab.rdf/type" subj {:term "sldb.onto/Document"})
                                        (assert-op "dcterms/identifier" subj did)
                                        (assert-op "sldb.onto/has-document" model-term subj)]
                                 (seq (get d "name"))
                                 (conj (assert-op "vocab.dcterms/title" subj (str (get d "name")))))
                               (for [t (get d "semantic_tags")]
                                 (assert-op "sldb.onto/tags" subj (str t))))))
                          docs)
            doc-path-by-id (into {} (for [d docs :when (seq (get d "path"))] [(get d "id") (get d "path")]))
            s-ops (mapcat (fn [s]
                            (let [sid (str (get s "id"))
                                  doc-id (get s "document_id")
                                  sec-node {:term (str "sldb.onto/section:" sid)}
                                  parent-node (if-let [dp (get doc-path-by-id doc-id)]
                                                {:anchor {:path dp :locator []}}
                                                {:term (str "sldb.onto/doc:" doc-id)})]
                              (cond-> [(assert-op "vocab.rdf/type" sec-node {:term "sldb.onto/Section"})
                                       (assert-op "sldb.onto/has-section" parent-node sec-node)
                                       (assert-op "dcterms/identifier" sec-node sid)]
                                (seq (get s "title"))
                                (conj (assert-op "vocab.dcterms/title" sec-node (str (get s "title"))))
                                (seq (get s "path"))
                                (conj (assert-op "sldb.onto/section-path" sec-node (str (get s "path")))))))
                          sections)
            t-ops (mapcat (fn [n]
                            (let [tid (str (get n "id"))
                                  tnode {:term (str "sldb.onto/tag:" tid)}]
                              (concat
                               [(assert-op "vocab.rdf/type" tnode {:term "sldb.onto/SemanticTag"})
                                (assert-op "dcterms/identifier" tnode tid)]
                               (for [p (get n "parents")]
                                 (assert-op "sldb.onto/semantic-parent" tnode {:term (str "sldb.onto/tag:" p)})))))
                          dag-nodes)
            ops (vec (concat m-ops d-ops s-ops t-ops))]
        (envelope/ok "sldb migrate semantic-export"
                     {:data {:contract-version cver
                             :ops ops
                             :summary {:models (count models)
                                       :documents (count docs)
                                       :sections (count sections)
                                       :tags (count dag-nodes)
                                       :ops (count ops)}
                             :lost semantic-export-lost}})))))

(defn migrate-knowledge-node
  "Translates a legacy `KnowledgeNode` native snapshot (`{\"nodes\" [...]}`)
   into canonical Ring 0 `:assert` operations wrapped in `kimun.ops.envelope`."
  [snapshot]
  (let [nodes (when (map? snapshot) (get snapshot "nodes"))]
    (if-not (and (sequential? nodes) (every? #(and (map? %) (map? (get % "identity"))) nodes))
      (envelope/failure :sldb/bad-knowledge-snapshot
                        "KnowledgeNode snapshot must carry sequential `nodes` with `identity` maps"
                        {}
                        2)
      (let [ops (vec
                 (mapcat (fn [n]
                           (let [nid (str (get-in n ["identity" "node_id"]))
                                 ntype (str (get-in n ["identity" "node_type"]))
                                 subj {:term (str "sldb.onto/knode:" nid)}]
                             (concat
                              [(assert-op "dcterms/identifier" subj nid)
                               (assert-op "sldb.onto/model-name" subj ntype)]
                              (for [e (get n "edges")
                                    :let [rel (str (get e "relation_type"))
                                          tgt (str (get e "target_id"))]]
                                (assert-op (str "sldb.onto/" rel)
                                           subj
                                           {:term (str "sldb.onto/knode:" tgt)})))))
                         nodes))]
        (envelope/ok "sldb migrate knowledge-node"
                     {:data {:ops ops
                             :summary {:nodes (count nodes) :ops (count ops)}
                             :lost knowledge-node-lost}})))))

;; ---------------------------------------------------------------------------
;; Neutral E2 compilers (store.yaml, relations, rules -> declarative EDN/Clojure)

(defn- key-str
  "Deterministic string representation for keyword, symbol, or string keys."
  [k]
  (cond
    (or (keyword? k) (symbol? k))
    (if-let [ns-p (namespace k)]
      (str ns-p "/" (name k))
      (name k))
    :else (str k)))

(defn- normalize-map
  "Converts top-level keys of `m` to deterministic sorted string keys."
  [m]
  (into (sorted-map) (for [[k v] m] [(key-str k) v])))

(defn- sanitize-sym
  "Produces a deterministic valid declaration symbol from raw name `s`."
  [s]
  (let [raw (-> (str s)
                str/trim
                (str/replace #"[^A-Za-z0-9._-]+" "-")
                (str/replace #"^-+|-+$" ""))
        safe (if (or (str/blank? raw)
                     (re-matches #"^[0-9].*" raw))
               (str "item-" (if (str/blank? raw) "unnamed" raw))
               raw)]
    (symbol safe)))

(defn- render-decl
  "Formats `(ns <ctx-sym>)` followed by `forms` into deterministic Clojure source text."
  [ctx-sym forms]
  (let [all-forms (into [(list 'ns ctx-sym)] forms)]
    (str (str/join "\n" (map pr-str all-forms)) "\n")))

(def ^:private known-store-yaml-keys
  "Normalized top-level `store.yaml` keys supported by `compile-store-yaml`."
  #{"id" "name" "title" "description" "version" "models" "tags" "semantic_tags"
    "paths" "roots" "include" "links" "linked_stores"})

(defn compile-store-yaml
  "Deterministically compiles a parsed `store.yaml` map `cfg` into neutral
   declarative Clojure/EDN forms evaluable by `kimun.lib.declare.declare/read-project`.
   Unmappable runtime keys are recorded explicitly under `:lost`."
  ([cfg] (compile-store-yaml cfg {}))
  ([cfg opts]
   (if-not (map? cfg)
     (envelope/failure :sldb/bad-store-yaml "store.yaml payload must be a map" {} 2)
     (let [ncfg (normalize-map cfg)
           ctx-sym (symbol (or (:context opts) "sldb.store"))
           raw-id (or (get ncfg "id") (get ncfg "name") "root")
           subj (sanitize-sym (str "store-" raw-id))
           rel-forms ['(relation store-id "Canonical identifier of the SLDB store." {:kind :property})
                      '(relation store-title "Title or description of the store." {:kind :property})
                      '(relation store-version "Declared store format version." {:kind :property})
                      '(relation store-model "Model enabled in the store." {:kind :object})
                      '(relation store-model-path "Source path of a store model." {:kind :property})
                      '(relation store-path "Document root/include path of the store." {:kind :property})
                      '(relation store-tag "Semantic tag carried by the store." {:kind :property})
                      '(relation store-link "Linked upstream or sibling store." {:kind :object})]
           title-val (or (get ncfg "title") (get ncfg "description"))
           ver-val (get ncfg "version")
           models-raw (or (get ncfg "models") [])
           model-entries (->> models-raw
                              (map (fn [m]
                                     (if (map? m)
                                       (let [nm (normalize-map m)
                                             mname (or (get nm "name") (get nm "id") "unnamed")]
                                         {:name (str mname) :path (get nm "path")})
                                       {:name (str m) :path nil})))
                              (sort-by :name)
                              vec)
           model-forms (mapcat (fn [{:keys [name path]}]
                                 (let [msym (sanitize-sym (str "model-" name))]
                                   (cond-> [(list 'store-model subj msym)]
                                     (and (some? path) (not (str/blank? (str path))))
                                     (conj (list 'store-model-path msym (str path))))))
                               model-entries)
           paths (->> (concat (get ncfg "paths") (get ncfg "roots") (get ncfg "include"))
                      (map str)
                      (remove str/blank?)
                      distinct
                      sort)
           tags (->> (concat (get ncfg "tags") (get ncfg "semantic_tags"))
                     (map str)
                     (remove str/blank?)
                     distinct
                     sort)
           links (->> (let [l (or (get ncfg "links") (get ncfg "linked_stores"))]
                        (cond
                          (map? l) (keys (normalize-map l))
                          (sequential? l) (map #(if (map? %) (or (get (normalize-map %) "id") (get (normalize-map %) "name")) %) l)
                          :else nil))
                      (map str)
                      (remove str/blank?)
                      distinct
                      sort)
           prop-forms (vec
                       (concat
                        [(list 'store-id subj (str raw-id))]
                        (when (and (some? title-val) (not (str/blank? (str title-val))))
                          [(list 'store-title subj (str title-val))])
                        (when (some? ver-val)
                          [(list 'store-version subj (str ver-val))])
                        model-forms
                        (map (fn [p] (list 'store-path subj p)) paths)
                        (map (fn [t] (list 'store-tag subj t)) tags)
                        (map (fn [l] (list 'store-link subj (sanitize-sym (str "link-" l)))) links)))
           lost (vec
                 (for [k (sort (keys ncfg))
                       :when (not (contains? known-store-yaml-keys k))]
                   {:what :store-yaml-field
                    :key k
                    :reason "runtime or unmappable store.yaml key is excluded from declarative EDN"}))
           forms (into rel-forms prop-forms)
           text (render-decl ctx-sym forms)]
       (envelope/ok "sldb compile store-yaml"
                    {:data {:context (str ctx-sym)
                            :forms forms
                            :text text
                            :summary {:relations (count rel-forms)
                                      :propositions (count prop-forms)
                                      :lost (count lost)}
                            :lost lost}})))))

(def ^:private known-relation-spec-keys
  "Normalized keys mapped directly by `compile-relations`."
  #{"name" "id" "doc" "description" "summary" "kind" "target_kind"})

(defn compile-relations
  "Deterministically compiles SLDB relation definitions (`specs`: map `{name spec}`
   or seq of `{name/id doc kind ...}` maps) into neutral `(relation ...)` forms
   evaluable by `kimun.lib.declare.declare/read-project`, reporting unmappable
   constraints under `:lost`."
  ([specs] (compile-relations specs {}))
  ([specs opts]
   (cond
     (not (or (map? specs) (sequential? specs)))
     (envelope/failure :sldb/bad-relations-spec "relations specs must be a map or sequence" {} 2)

     (and (sequential? specs) (not-every? map? specs))
     (envelope/failure :sldb/bad-relations-spec "every sequential relation spec entry must be a map" {} 2)

     :else
     (let [ctx-sym (symbol (or (:context opts) "sldb.relations"))
           entries (if (map? specs)
                     (->> specs
                          (map (fn [[k v]] [(key-str k) v]))
                          (sort-by first))
                     (->> specs
                          (map (fn [m]
                                 (let [nm (normalize-map m)
                                       rname (or (get nm "name") (get nm "id") "")]
                                   [(str rname) nm])))
                          (sort-by first)))
           acc (reduce
                (fn [{:keys [forms lost seen]} [rname raw-spec]]
                  (if (or (str/blank? rname) (not (map? raw-spec)))
                    {:forms forms
                     :seen seen
                     :lost (conj lost {:what :invalid-relation-entry
                                       :relation rname
                                       :reason "relation entry must carry non-blank name and map spec"})}
                    (let [nspec (normalize-map raw-spec)
                          sym (sanitize-sym rname)
                          sym-str (str sym)
                          doc (let [d (or (get nspec "doc") (get nspec "description") (get nspec "summary"))]
                                (if (and (string? d) (not (str/blank? d))) d rname))
                          raw-kind (some-> (or (get nspec "kind") (get nspec "target_kind")) key-str str/lower-case)
                          kind (if (#{"object" "ref" "entity"} raw-kind) :object :property)
                          extra-lost (for [k (sort (keys nspec))
                                           :when (not (contains? known-relation-spec-keys k))]
                                       {:what :relation-constraint
                                        :relation rname
                                        :key k
                                        :reason "constraint/metadata not part of Kimun neutral `(relation sym doc {:kind ...})`"})]
                      (if (contains? seen sym-str)
                        {:forms forms
                         :seen seen
                         :lost (into (conj lost {:what :duplicate-relation-symbol
                                                 :relation rname
                                                 :symbol sym-str
                                                 :reason "collides with already emitted sanitized symbol"})
                                     extra-lost)}
                        {:forms (conj forms (list 'relation sym doc {:kind kind}))
                         :seen (conj seen sym-str)
                         :lost (into lost extra-lost)}))))
                {:forms [] :lost [] :seen #{}}
                entries)
           text (render-decl ctx-sym (:forms acc))]
       (envelope/ok "sldb compile relations"
                    {:data {:context (str ctx-sym)
                            :forms (:forms acc)
                            :text text
                            :summary {:relations (count (:forms acc))
                                      :lost (count (:lost acc))}
                            :lost (:lost acc)}})))))

(def ^:private imperative-rule-keys
  "Normalized keys indicating imperative/Python callbacks that cannot lower to declarative EDN."
  #{"python" "callback" "fn" "handler" "script"})

(def ^:private known-rule-keys
  "Normalized declarative keys supported by `compile-rules`."
  #{"id" "name" "subject" "severity" "moment" "condition" "when" "message" "description"})

(defn compile-rules
  "Deterministically compiles SLDB rule definitions (`specs`: seq of rule maps or
   map `{rule-id spec}`) into neutral declarative EDN/Clojure propositions
   evaluable by `kimun.lib.declare.declare/read-project`, recording imperative
   callbacks and unmappable fields in `:lost`."
  ([specs] (compile-rules specs {}))
  ([specs opts]
   (cond
     (not (or (map? specs) (sequential? specs)))
     (envelope/failure :sldb/bad-rules-spec "rules specs must be a map or sequence" {} 2)

     (and (sequential? specs) (not-every? map? specs))
     (envelope/failure :sldb/bad-rules-spec "every rule spec entry must be a map" {} 2)

     :else
     (let [ctx-sym (symbol (or (:context opts) "sldb.rules"))
           entries (if (map? specs)
                     (->> specs
                          (map (fn [[k v]] [(key-str k) v]))
                          (sort-by first))
                     (->> specs
                          (map-indexed (fn [idx m]
                                         (let [nm (normalize-map m)
                                               rid (or (get nm "id") (get nm "name") (str "rule-" idx))]
                                           [(str rid) nm])))
                          (sort-by first)))
           rel-forms ['(relation rule-subject "Target subject selector of a compiled SLDB rule." {:kind :property})
                      '(relation rule-severity "Diagnostic severity of a compiled SLDB rule." {:kind :property})
                      '(relation rule-moment "Evaluation lifecycle moment of a compiled SLDB rule." {:kind :property})
                      '(relation rule-condition "Declarative condition expression of a rule." {:kind :property})
                      '(relation rule-message "Diagnostic message template of a rule." {:kind :property})]
           acc (reduce
                (fn [{:keys [props lost]} [rid raw-spec]]
                  (if-not (map? raw-spec)
                    {:props props
                     :lost (conj lost {:what :invalid-rule-entry
                                       :rule rid
                                       :reason "rule spec must be a map"})}
                    (let [nspec (normalize-map raw-spec)
                          subj (sanitize-sym (str "rule-" rid))
                          subj-v (get nspec "subject")
                          sev-v (get nspec "severity")
                          mom-v (get nspec "moment")
                          cond-v (or (get nspec "condition") (get nspec "when"))
                          msg-v (or (get nspec "message") (get nspec "description"))
                          has-decl? (some #(some? %) [subj-v sev-v mom-v cond-v msg-v])
                          imp-keys (filterv #(contains? imperative-rule-keys %) (sort (keys nspec)))
                          unk-keys (filterv #(and (not (contains? known-rule-keys %))
                                                  (not (contains? imperative-rule-keys %)))
                                            (sort (keys nspec)))]
                      (if (and (seq imp-keys) (not has-decl?))
                        {:props props
                         :lost (conj lost {:what :imperative-rule
                                           :rule rid
                                           :keys imp-keys
                                           :reason "imperative/callback rule cannot be compiled to neutral declarative EDN"})}
                        (let [r-props (cond-> []
                                        (some? subj-v) (conj (list 'rule-subject subj (str subj-v)))
                                        (some? sev-v) (conj (list 'rule-severity subj (key-str sev-v)))
                                        (some? mom-v) (conj (list 'rule-moment subj (key-str mom-v)))
                                        (some? cond-v) (conj (list 'rule-condition subj (pr-str cond-v)))
                                        (some? msg-v) (conj (list 'rule-message subj (str msg-v))))
                              imp-lost (for [k imp-keys]
                                         {:what :imperative-rule-hook
                                          :rule rid
                                          :key k
                                          :reason "imperative callback skipped from declarative compilation"})
                              unk-lost (for [k unk-keys]
                                         {:what :rule-field
                                          :rule rid
                                          :key k
                                          :reason "unmapped rule attribute"})]
                          {:props (into props r-props)
                           :lost (-> lost (into imp-lost) (into unk-lost))})))))
                {:props [] :lost []}
                entries)
           forms (into rel-forms (:props acc))
           text (render-decl ctx-sym forms)]
       (envelope/ok "sldb compile rules"
                    {:data {:context (str ctx-sym)
                            :forms forms
                            :text text
                            :summary {:relations (count rel-forms)
                                      :propositions (count (:props acc))
                                      :lost (count (:lost acc))}
                            :lost (:lost acc)}})))))
