(ns kimun.graph.shape-form
  "The statements a `(sh/NodeShape S spec-map)` form says, shared by the two
   evaluators of declarations (`kimun.declaration.interface`, `kimun.session.interface.session`) so that both
   read the same propositions. Pure.")

(def shape-list-predicates
  "The SHACL relations whose object is an `rdf:List` of shapes or paths."
  #{"vocab.sh/or" "vocab.sh/and" "vocab.sh/xone" "vocab.sh/path" "vocab.sh/alternativePath"})

(defn shape-statements
  "The statements `[pred subj obj]` that the pair `[pred v]` of `(sh/NodeShape ...)`
   says of `subj`, in order. An expanded map (`:kimun/shape-map`) is an anonymous
   node: a symbol `_<hash>`, `hash-of` (string → string) `salt`, `pred`, its index
   and its content, followed by its own statements. A vector with maps is one RDF
   list (one statement whose object is the vector) when `pred` is in
   `shape-list-predicates` or the maps are mixed with other nodes, else one
   statement per map."
  [hash-of subj salt [pred v]]
  (let [shape-map? #(and (map? %) (contains? % :kimun/shape-map))
        ;; the label is a hash of this text: the same whoever evaluates it
        written (fn [x] (binding [*print-namespace-maps* false] (pr-str x)))
        anon (fn [content] (symbol (str "_" (hash-of (str salt "\n" pred "\n" content)))))
        within (fn [b salt m]
                 (mapcat (fn [i pair] (shape-statements hash-of b (str salt "/" i) pair)) (range) (:kimun/shape-map m)))]
    (cond
      (shape-map? v)
      (let [b (anon (written v))]
        (cons [pred subj b] (within b salt v)))

      (and (vector? v) (some shape-map? v))
      (let [nodes (map-indexed (fn [i x] (if (shape-map? x) (anon (str i "\n" (written x))) x)) v)
            inner (map (fn [i b x] (when (shape-map? x) (within b (str salt "/" i) x))) (range) nodes v)]
        (if (or (contains? shape-list-predicates pred) (not-every? shape-map? v))
          (cons [pred subj (vec nodes)] (apply concat inner))
          (mapcat (fn [b statements] (cons [pred subj b] statements)) nodes inner)))

      :else [[pred subj v]])))
