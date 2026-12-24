(ns kimun.reference.core
  "What a reference (`doc:`, `at:`, a term, `prop:`, `ns:name`) names in a project: whether it
   exists, where it lives, its types and its SKOS matches."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.base.interface.ref :as ref]
            [kimun.graph.interface.db :as db]
            [kimun.support.interface.support :as support]))

(def ^:private origin-of
  "Where the thing a reference kind names lives (docs/v2/drafts/diseno-vistas-y-grafo.md §3.1)."
  {:term :own :proposition :own :relation :own :view :own
   :anchor :source :doc :source :files :source
   :generated :generated})

(def ^:private views-of
  "The views where a reference kind can be opened."
  {:doc ["graph" "document" "ide"]
   :anchor ["graph" "document" "ide"]
   :generated ["graph" "document"]})

(defn- vocab-prefixes
  "Set of compiled vocabulary prefix strings listed in `kimun/vocab/sources.edn`."
  []
  (if-let [u (io/resource "kimun/vocab/sources.edn")]
    (into #{} (map name) (keys (edn/read-string (slurp u))))
    #{}))

(defn- short-vocab-ref
  "Formats internal `vocab.<p>/<name>` as `<p>:<name>` when appropriate."
  [term-str]
  (if (and (string? term-str) (str/starts-with? term-str "vocab."))
    (let [i (str/index-of term-str "/")]
      (if i
        (str (subs term-str 6 i) ":" (subs term-str (inc i)))
        term-str))
    term-str))

(defn- skos-matches
  "Finds `vocab.skos/exactMatch` and `vocab.skos/closeMatch` links across `dbs`
   touching any term in `target-names` (in either direction)."
  [dbs target-names]
  (let [match-rels {"vocab.skos/exactMatch" "skos:exactMatch"
                    "vocab.skos/closeMatch" "skos:closeMatch"}]
    (->> (mapcat :propositions dbs)
         (keep (fn [{:keys [r a b]}]
                 (when-let [rel-str (get match-rels r)]
                   (let [ta (when (map? a) (:term a))
                         tb (when (map? b) (:term b))]
                     (cond
                       (contains? target-names ta) {:ref (short-vocab-ref (str tb)) :relation rel-str}
                       (contains? target-names tb) {:ref (short-vocab-ref (str ta)) :relation rel-str}
                       :else nil)))))
         distinct
         (sort-by (juxt :relation :ref))
         vec)))

(defn- canonical-for
  "Canonical short name of `target` from itself or its SKOS `canon:` matches."
  [target matches]
  (if (and (string? target) (str/starts-with? target "vocab.canon/"))
    (subs target 12)
    (some (fn [{:keys [ref]}]
            (when (str/starts-with? (str ref) "canon:")
              (subs ref 6)))
          matches)))

(defn resolve-reference
  "Resolves reference `r` (string or `kimun.kernel.base.ref` map) against `db`.
   `ctx` supplies `:file?`, `:members`, `:generated-paths`, `:anchor-state`, and
   optional `:load-vocab-db` `(fn [prefixes] read-only-vocab-db)`. Supports
   `ns:nombre` cross-store references (`store-namespace`, `store-link`,
   `vocab.<p>`, `canon`) with SKOS `:matches` and `:canonical`. A local term
   that names a `def-projection` exists and carries its `:projection` and
   `:class`, whatever dialect its name is written in. A concept's members are
   asked with the `members-under` op, not computed here (it walks the graph)."
  [db {:keys [file? members generated-paths anchor-state load-vocab-db]} r]
  (let [m (ref/parse (if (string? r) r (ref/render r)))
        k (:kind m)
        s (ref/render m)
        ns-str (:ns m)
        [vdb target external-link?]
        (if (and (= :term k) (some? ns-str))
          (let [own-sn (db/store-namespace db)
                links (db/store-links db)
                vpfxs (vocab-prefixes)
                nm (:name m)]
            (cond
              (= ns-str (:prefix own-sn))
              [nil nm false]

              (= ns-str "canon")
              [(when (and load-vocab-db (not (contains? (db/contexts db) "vocab.canon")))
                 (load-vocab-db ["canon"]))
               (str "vocab.canon/" nm)
               false]

              (contains? vpfxs ns-str)
              [(when (and load-vocab-db
                          (or (not (contains? (db/contexts db) (str "vocab." ns-str)))
                              (not (contains? (db/contexts db) "vocab.canon"))))
                 (load-vocab-db [ns-str "canon"]))
               (str "vocab." ns-str "/" nm)
               false]

              (contains? links ns-str)
              [nil (str ns-str ":" nm) (get links ns-str)]

              :else
              (err/raise :ref/unknown-namespace
                         (str "unknown namespace `" ns-str "` in reference " (pr-str s))
                         {:ref s :ns ns-str})))
          [nil (:name m) false])
        dbs (cond-> [db] vdb (conj vdb))
        bindings (vals (:type-bindings db))
        node-key (if (= :doc k) (str "at:" (:path m)) s)]
    (if external-link?
      (let [link-iri (str (:iri external-link?) (:name m))
            matches (skos-matches dbs #{target link-iri})
            exists? (boolean (seq matches))
            canon-name (canonical-for target matches)]
        (cond-> {:ref s
                 :kind :term
                 :ns ns-str
                 :label (ref/label m)
                 :origin :external
                 :exists exists?
                 :types []
                 :views ["graph"]
                 :matches matches}
          canon-name (assoc :canonical canon-name)))
      (let [term-exists? (fn [n]
                           (or (contains? (:projections db) n)
                               (some (fn [d]
                                       (or (contains? (db/types d) n)
                                           (contains? (db/relations d) n)
                                           (some #(= n (:type %)) (vals (:type-bindings d)))
                                           (some #(and (= n (:term %)) (not (:implicit %))) (db/terms d))))
                                     dbs)))
            exists? (case k
                      :term (term-exists? target)
                      (:anchor :doc) (file? (:path m))
                      :files (boolean (seq (members (:pattern m))))
                      :generated (contains? (set (generated-paths)) (:path m))
                      :proposition (contains? (:prop-index db) (:id m))
                      :relation (let [n (:name m)]
                                  (some #(or (= n %) (str/ends-with? % (str "/" n)))
                                        (keys (db/relations db))))
                      :view (contains? (:views db) (:name m)))]
        (when-not exists?
          (err/raise :ref/unknown (str "reference " (pr-str s) " names nothing in this project")
                     {:ref s :kind k}))
        (let [matches (when (= :term k) (skos-matches dbs #{target}))
              canon-name (when (= :term k) (canonical-for target matches))
              proj (when (= :term k) (get-in db [:projections target]))]
          (cond-> {:ref s
                   :kind k
                   :label (ref/label m)
                   :origin (origin-of k)
                   :exists true
                   :types (if (= :view k)
                            []
                            (vec (sort (distinct (keep #(when (or (= node-key (ref/node-id (:target %)))
                                                                  (and (= :term k) (= target (ref/node-id (:target %)))))
                                                          (:type %))
                                                       bindings)))))
                   :views (get views-of k ["graph"])}
            (some? ns-str) (assoc :ns ns-str)
            (seq matches) (assoc :matches matches)
            canon-name (assoc :canonical canon-name)
            proj (assoc :projection (:name proj) :class (str (get-in proj [:spec :class])))
            (= :anchor k) (assoc :status (support/anchor-status (anchor-state (:path m) (:locator m))))
            (= :doc k) (assoc :generated (contains? (set (generated-paths)) (:path m)))
            (= :view k) (assoc :doc (get-in db [:views (:name m) :doc]))
            (= :proposition k) (merge (select-keys (nth (:propositions db) (get-in db [:prop-index (:id m)]))
                                                   [:how :by]))))))))
