(ns sldb.migrate
  "Quarantined Ring 4 migrator package for retired legacy SLDB JSON formats
   (`sldb_kgdb_semantic_export` v1/v2 and native `KnowledgeNode` snapshots).
   Emits canonical Ring 0 `:assert` ops over `sldb.onto` and `dcterms` with
   explicit `:lost` catalog inside standard `kimun.ops.envelope` responses."
  (:require [kimun.ops.envelope :as envelope]))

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
