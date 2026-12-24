(ns kimun.ontology-bridge.bridge
  "Declarative ontology bridges (`def-bridge`, T6): specializes the Ring 3
   projection contract (`kimun.package-contract.core`) to transform propositions from
   a source ontology context `:from` to a target ontology context `:to`,
   computing `:lost` automatically from uncovered source propositions and
   optionally validating the target RDF via `pyshacl`."
  (:require [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.package-contract.interface :as contracts]
            [kimun.rdf.interface.engine :as rdf-engine]
            [kimun.rdf.interface.process :as rdf-process]))

(defn make-bridge
  "Constructs a normalized declarative bridge map:
   `{:id :from :to :rules :target-shapes-turtle :status :doc}`."
  [{:keys [id from to rules target-shapes-turtle status doc]
    :or {status :declared rules []}}]
  (when-not (or (symbol? id) (keyword? id) (string? id))
    (err/raise :bridge/invalid "bridge requires `:id` (symbol, keyword, or string)" {:id id}))
  (when (str/blank? (str from))
    (err/raise :bridge/invalid "bridge requires non-blank `:from` context" {:id id :from from}))
  (when (str/blank? (str to))
    (err/raise :bridge/invalid "bridge requires non-blank `:to` context" {:id id :to to}))
  (when-not (contains? #{:declared :proposed :calculated} status)
    (err/raise :bridge/invalid "bridge `:status` must be :declared, :proposed, or :calculated"
               {:id id :status status}))
  {:id id
   :from (if (keyword? from) (name from) (str from))
   :to (if (keyword? to) (name to) (str to))
   :rules (vec rules)
   :target-shapes-turtle target-shapes-turtle
   :status status
   :doc (or doc (str "Bridge " id " (" from " -> " to ")"))})

(defn validate-bridge
  "Validates `bridge` structure and (when given) checks that every rule's
   `:match-r` exists in `source-vocab` and every `:emit-r` exists in
   `target-vocab` (Rule L3 style). Returns a vector of finding strings."
  ([bridge] (validate-bridge bridge nil nil))
  ([bridge source-vocab target-vocab]
   (if-not (map? bridge)
     ["bridge must be a map"]
     (let [base-errs (cond-> []
                       (nil? (:id bridge)) (conj "bridge missing :id")
                       (str/blank? (str (:from bridge))) (conj "bridge missing :from")
                       (str/blank? (str (:to bridge))) (conj "bridge missing :to")
                       (not (sequential? (:rules bridge))) (conj "bridge :rules must be sequential"))
           rule-errs (mapcat
                      (fn [idx rule]
                        (cond-> []
                          (str/blank? (str (:match-r rule)))
                          (conj (str "rule[" idx "] missing :match-r"))
                          (str/blank? (str (:emit-r rule)))
                          (conj (str "rule[" idx "] missing :emit-r"))
                          (and source-vocab (:match-r rule) (not (contains? source-vocab (:match-r rule))))
                          (conj (str "rule[" idx "] references unknown source term: " (:match-r rule)))
                          (and target-vocab (:emit-r rule) (not (contains? target-vocab (:emit-r rule))))
                          (conj (str "rule[" idx "] emits unknown target term: " (:emit-r rule)))))
                      (range)
                      (:rules bridge))]
       (vec (concat base-errs rule-errs))))))

(defn- node-to-turtle
  "Formats a proposition node as Turtle object/subject."
  [target-ns n]
  (cond
    (and (map? n) (contains? n :term))
    (str "<" target-ns (str/replace (:term n) #"[^A-Za-z0-9._:/-]" "_") ">")
    (string? n)
    (str "\"" (-> n (str/replace "\\" "\\\\") (str/replace "\"" "\\\"")) "\"")
    (or (integer? n) (boolean? n)) (str n)
    :else (str "\"" (pr-str n) "\"")))

(defn- props->turtle
  "Renders target propositions into deterministic Turtle using `to-ctx` namespace."
  [to-ctx props]
  (let [base-iri (str "urn:kimun:ctx:" to-ctx "/")
        lines (for [p (sort-by (juxt :r #(pr-str (:a %)) #(pr-str (:b %))) props)
                    :let [pred-local (last (str/split (:r p) #"/" -1))]]
                (str (node-to-turtle base-iri (:a p)) " "
                     "<" base-iri pred-local "> "
                     (node-to-turtle base-iri (:b p)) " ."))]
    (str "@prefix sh: <http://www.w3.org/ns/shacl#> .\n"
         "@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .\n"
         "@prefix tgt: <" base-iri "> .\n\n"
         (str/join "\n" lines)
         (when (seq lines) "\n"))))

(defn- apply-rule-to-prop
  "Applies one bridge rule to proposition `p`, returning emitted op maps."
  [to-ctx how by rule p]
  (let [a-val (if-let [f (:map-a rule)] (f (:a p)) (:a p))
        b-val (if-let [f (:map-b rule)] (f (:b p)) (:b p))
        primary {:op :assert
                 :r (:emit-r rule)
                 :a a-val
                 :b b-val
                 :context to-ctx
                 :how how
                 :by by}
        extras (when-let [ef (:emit-extra rule)]
                 (map (fn [op] (merge {:context to-ctx :how how :by by :op :assert} op))
                      (ef p)))]
    (vec (cons primary extras))))

(defn apply-bridge
  "Applies declarative `bridge` over the `:from` context subgraph of `source-db`.
   Returns a uniform Ring 3 envelope:
   `{:data {:db target-db :propositions [...] :turtle str}
     :projection (:id bridge)
     :lost [{:relation :count :sample-ids}]
     :looked {...}
     :empty-reason ...
     :shacl ...}`."
  ([host bridge source-db] (apply-bridge host bridge source-db {}))
  ([host bridge source-db {:keys [validate-shacl? engine target-rels]}]
   (let [{:keys [id from to rules status target-shapes-turtle]} bridge
         src-props (->> (:propositions source-db)
                        (filter #(= from (:context %)))
                        vec)
         how (or status :calculated)
         by (str "bridge " id)]
     (if (empty? src-props)
       (contracts/ring3-envelope
        {:data {:db (db/empty-db) :propositions [] :turtle ""}
         :projection id
         :lost []
         :looked {:from from :to to :source-propositions 0 :matched 0}
         :empty-reason (str "no propositions in source context " from)})
       (let [by-rel (group-by :match-r rules)
             matched-res (map (fn [p]
                                (if-let [rs (seq (get by-rel (:r p)))]
                                  {:matched? true
                                   :ops (vec (mapcat #(apply-rule-to-prop to how by % p) rs))}
                                  {:matched? false
                                   :prop p}))
                              src-props)
             all-ops (vec (mapcat :ops matched-res))
             uncovered (map :prop (remove :matched? matched-res))
             lost (->> (group-by :r uncovered)
                       (sort-by key)
                       (mapv (fn [[r ps]]
                               {:relation r
                                :count (count ps)
                                :sample-ids (vec (take 3 (keep :id ps)))})))
             rel-names (distinct (concat target-rels (map :r all-ops)))
             rel-ops (mapv (fn [r]
                             {:op :def-relation
                              :relation r
                              :doc (str "Target relation emitted by bridge " id)
                              :kind :property
                              :context to
                              :how :declared})
                           rel-names)
             target-db (db/transact (db/empty-db) host (into rel-ops all-ops))
             tgt-props (vec (:propositions target-db))
             turtle (props->turtle to tgt-props)
             shacl-res (when (and validate-shacl? target-shapes-turtle)
                         (let [eng (or engine (rdf-process/engine))]
                           (rdf-engine/validate eng
                                                {:text turtle :format :turtle}
                                                {:text target-shapes-turtle :format :turtle})))]
         (cond-> (contracts/ring3-envelope
                  {:data {:db target-db :propositions tgt-props :turtle turtle}
                   :projection id
                   :lost lost
                   :looked {:from from
                            :to to
                            :source-propositions (count src-props)
                            :matched (- (count src-props) (count uncovered))
                            :emitted-propositions (count tgt-props)}
                   :empty-reason nil})
           shacl-res (assoc :shacl {:conforms (boolean (:conforms shacl-res))
                                    :results (vec (:results shacl-res))
                                    :engine (:engine shacl-res)})))))))

(defn bridge->ring3-descriptor
  "Adapts `bridge` into a Ring 3 descriptor compatible with
   `kimun.package-contract.core/verify-ring3-projection`."
  [host bridge]
  {:id (:id bridge)
   :requires-ontologies [(:from bridge)]
   :rules (:rules bridge)
   :keeps (vec (distinct (map :emit-r (:rules bridge))))
   :project (fn [d opts] (apply-bridge host bridge d opts))})
