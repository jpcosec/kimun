(ns kimun.legacy.kernel.anchor
  "Anchor states and anchor queries (docs/v2/02 §6.2, §6.3).

   An anchor is an active edge of a revision whose type is one of
   `anchor-types`; `ownership` is structure and `supersedes` is the succession
   record, so neither is one. A state is derived — recomputed from the revision
   plus the pool, never stored (invariant 18) — and the state of an edge is the
   worst of its two endpoints under `intact < superseded < orphan`."
  (:require [kimun.kernel.base.err :as err]
            [kimun.kernel.ports.core :as ports]
            [kimun.legacy.kernel.revision :as revision]
            [kimun.legacy.kernel.tree :as tree]))

(def anchor-types
  "Edge types that are anchors (docs/v2/02 §6.2)."
  #{:reference :binding :projection :semantic :derived})

(def state-order
  "Severity of each anchor state; the state of an edge is the worst of its two
   endpoints (docs/v2/02 §6.2)."
  {:intact 0 :superseded 1 :orphan 2})

;; ---------------------------------------------------------------- revision context

(defn- revision-of [store rev-id]
  (or (revision/revision store rev-id)
      (err/raise :anchor/unknown-revision (str "unknown revision " rev-id) {:revision rev-id})))

(defn placements
  "Inverse index node → positions for a revision (docs/v2/02 §6.3):
   {node-id [[tree-id path] …]}, trees by ascending id and, within a tree,
   paths in document order."
  [store rev-id]
  (reduce (fn [acc tid]
            (if-let [pos (revision/tree-at store rev-id tid)]
              (reduce (fn [a [path node]] (update a node (fnil conj []) [tid path]))
                      acc
                      (tree/positions {:root pos}))
              acc))
          {}
          (do (revision-of store rev-id) (revision/tree-ids store rev-id))))

(defn- active-edges
  "[[edge-id edge] …] of the revision, in edge-set order (ascending id)."
  [store rev-id]
  (vec (for [eid (do (revision-of store rev-id) (revision/active-edges store rev-id))
             :let [e (revision/get-object store eid)]
             :when (map? e)]
         [eid e])))

(defn- successors-index
  "{replaced #{successor …}} over the active :supersedes edges."
  [edges]
  (reduce (fn [m [_ e]] (if (= :supersedes (:type e))
                          (update m (:to e) (fnil conj #{}) (:from e))
                          m))
          {} edges))

(defn- context
  "Everything the queries of a single revision share."
  [store rev-id]
  (let [edges (active-edges store rev-id)]
    {:store store :revision rev-id :edges edges
     :placements (placements store rev-id)
     :successors (successors-index edges)}))

;; ---------------------------------------------------------------- resolution (§6.2)

(defn- resolves?
  "Whether endpoint `id` still has ground in the revision (docs/v2/02 §6.2)."
  [c id]
  (let [n (revision/get-object (:store c) id)]
    (cond
      (nil? n) false
      (= :span (:kind n))
      (let [{:keys [leaf range]} (:content n)
            lf (revision/get-object (:store c) leaf)]
        (and (resolves? c leaf)
             (map? lf) (= :text (:kind lf))
             (<= (second range)
                 (count (ports/graphemes (ports/segmenter (:host (:store c)))
                                         (get-in lf [:content :text]))))))
      (= :sign (:class n)) (contains? (:placements c) id)
      :else true)))

(defn- follow
  "Direct successors of `id` and the last node reached while every step has
   exactly one successor (docs/v2/02 §6.2). A cycle cuts the chain."
  [c id]
  (let [direct (vec (sort (get (:successors c) id)))]
    (if (empty? direct)
      {:successors [] :latest nil :ambiguous? false}
      (loop [cur id seen #{id}]
        (let [s (vec (sort (get (:successors c) cur)))]
          (cond
            (empty? s)                 {:successors direct :latest cur :ambiguous? false}
            (< 1 (count s))            {:successors direct :latest nil :ambiguous? true}
            (contains? seen (first s)) {:successors direct :latest cur :ambiguous? false}
            :else (recur (first s) (conj seen (first s)))))))))

(defn- endpoint-state* [c id]
  (let [{:keys [successors latest ambiguous?]} (follow c id)]
    {:node id
     :state (cond (seq successors) :superseded
                  (resolves? c id) :intact
                  :else :orphan)
     :successors successors
     :latest latest
     :ambiguous? ambiguous?
     :positions (vec (get (:placements c) id []))}))

(defn- state* [c eid e]
  (let [from (endpoint-state* c (:from e))
        to (endpoint-state* c (:to e))]
    {:edge eid :type (:type e)
     :state (max-key state-order (:state from) (:state to))
     :from from :to to}))

(defn- anchors-of [c]
  (filter (fn [[_ e]] (contains? anchor-types (:type e))) (:edges c)))

;; ---------------------------------------------------------------- queries (§6.3)

(defn state
  "State of one active anchor edge of a revision. Raises :anchor/not-an-anchor
   when `edge-id` is not an active edge of the revision or is not an anchor."
  [store rev-id edge-id]
  (let [c (context store rev-id)
        e (some (fn [[id x]] (when (= id edge-id) x)) (:edges c))]
    (when-not e
      (err/raise :anchor/not-an-anchor (str "not an active edge of the revision: " edge-id)
                 {:edge edge-id :revision rev-id}))
    (when-not (contains? anchor-types (:type e))
      (err/raise :anchor/not-an-anchor (str "edge type " (:type e) " is not an anchor")
                 {:edge edge-id :type (:type e)}))
    (state* c edge-id e)))

(defn states
  "Every active anchor of the revision, ordered by edge id (docs/v2/02 §6.3)."
  [store rev-id]
  (let [c (context store rev-id)]
    (mapv (fn [[eid e]] (state* c eid e)) (anchors-of c))))
