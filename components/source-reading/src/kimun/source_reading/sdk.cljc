(ns kimun.source-reading.sdk
  "SDK functions that measure the anchors of the propositions: anchors, certainty, consequences and views."
  (:require [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.git.interface :as git]
            [kimun.graph-store.interface :as graph-store]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.ref :as ref]
            [kimun.languages.interface.languages :as languages]
            [kimun.rdf.interface.turtle :as rdf]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]
            [kimun.views.interface.views :as views]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn- with-certainty
  "Annotates the answer `vd` of `views/view-data` with the certainty map `cert`
   (`support/certainty`): every node with supports carries `:certainty` and
   `:looked` the certainty of the zone over the nodes, `{:firm n :moved n :loose
   n :none n}` (principle 7)."
  [vd cert]
  (-> vd
      (update :looked assoc :certainty (support/zone cert (map :id (:nodes vd))))
      (update :nodes (fn [nodes]
                       (mapv (fn [n] (cond-> n (get cert (:id n)) (assoc :certainty (get cert (:id n)))))
                             nodes)))))

(def ^:private text-limit
  "The characters of the text of a support an answer carries."
  2000)

(defn- found-now?
  "True when the anchor row `row` places its part in the file as it is now."
  [row]
  (not= :missing (support/anchor-status (:status row))))

(defn- support-rows
  "The anchor `rows` Sostén measures (`project/support-input`) as supports told down to
   the source: `{:of :file :part :lines :text :status :ref :proposition :declared-at}`
   each, in their order. The text and the lines of a part are the ones the RDF export
   gives (`kimun.rdf.turtle/resolved-anchors`), the lines counted from 1 with the last
   one included; a whole file is all its lines."
  [rows read-now]
  (let [texts (into {} (for [path (distinct (keep (comp :path :anchor) (filter found-now? rows)))
                             :let [t (read-now path)]
                             :when t]
                         [path t]))
        ;; the export places what resolves now; a row found now and changed against the
        ;; commit is placed too
        placed (rdf/resolved-anchors (map #(cond-> % (found-now? %) (assoc :status :resolved)) rows) texts)
        cut (fn [m text]
              (let [text (str/trim-newline text)]
                (if (< text-limit (count text))
                  (assoc m :text (subs text 0 text-limit) :text-cut true)
                  (assoc m :text text))))]
    (vec (for [{r :ref :keys [anchor kind other-ref proposition declared-at status pending] :as row} rows
               :when other-ref
               :let [whole (when (and (= :file kind) (found-now? row)) (get texts (:path anchor)))
                     {:keys [lines exact]} (get placed r)]]
           (cond-> (array-map :of other-ref :file (:path anchor) :part (vec (:locator anchor)))
             lines (assoc :lines [(inc (first lines)) (max (inc (first lines)) (second lines))])
             exact (cut exact)
             (seq whole) (-> (assoc :lines [1 (count (str/split-lines whole))]) (cut whole))
             true (assoc :status (support/anchor-status status))
             pending (assoc :pending true)
             true (assoc :ref r :proposition proposition)
             declared-at (assoc :declared-at declared-at))))))

(defn- said-since
  "`{proposition-id history}` (`kimun.graph-store.interface/statement-history`) of
   `ids` in the database `store`; nil without one."
  [store ids]
  (when store
    (if (seq ids) (graph-store/statement-history store ids) {})))

(defn- proposition-id
  "The id of the proposition the reference `node` names, nil when it names something else."
  [node]
  (let [m (err/rescue-any (fn [_] nil) (ref/parse (str node)))]
    (when (= :proposition (:kind m)) (:id m))))

(defn- certainty-of
  "`(certainty node)`: `support/certainty` of `node` over `rows`; a statement (a
   `prop:` node) with what the database `store` says of it (`support/dated-certainty`:
   its `:statement`, `:said-since` and `:since` in each support), and for one that is
   not among `propositions`, since when it is not said (`support/unsaid`) in place of
   nil. A term is answered as always: it is asked in loops, and looking into the
   publications costs."
  [propositions rows node store]
  (let [base (support/certainty rows node)
        id (proposition-id node)]
    (cond
      (and base id)
      (let [by-ref (into {} (for [r rows :when (= (:ref base) (:other-ref r))] [(:ref r) (:proposition r)]))]
        (support/dated-certainty base id by-ref (or (said-since store (conj (set (vals by-ref)) id)) {})))

      base base

      (and id (not-any? #(= id (:id %)) propositions))
      (support/unsaid (ref/render (ref/parse (str node))) id (said-since store [id])))))

(def ^:private catalog
  [{:name "anchors"
    :signature "(anchors) | (anchors {:path p :since commit})"
    :category "anchors"
    :read-only true
    :doc "Resolve all declared and reader anchors against workspace files (optionally filtered by :path or diffed against :since). A row whose proposition another one :replaces (reanchor!) carries :replaced true."
    :example "(anchors {:path \"src/kimun/kernel/graph/db.cljc\"})"}
   {:name "view-data"
    :signature "(view-data spec) | (view-data name)"
    :category "views"
    :read-only true
    :doc "Subgraph of a view: spec {:focus ref :depth n :direction :out|:in|:both}, {:query datalog} or {:hierarchy prefix}, with optional :relations, :types and :limit (default 200); or the name of a (def-view ...). Returns {:spec :nodes :edges :groups :truncated} (+ :rows for a query); each node has its :parent in the dotted hierarchy and each edge its :relation-ancestors."
    :example "(view-data {:focus \"PureNamespace\" :depth 1})"}
   {:name "certainty"
    :signature "(certainty) | (certainty ref)"
    :category "support"
    :read-only true
    :doc "How firmly each node stands on its anchors, calculated now and never stored (principle 7). The supports of a node are the at: anchors joined to it by a proposition in either direction, each :missing when it is not found now, else :changed or :resolved against the stored fingerprint: the commit of stores seen (.kimun/seen.edn), else HEAD (no comparison outside a git repository). A re-anchored support found now but different from that commit is :pending (mark it seen with stores seen, or commit). Without arguments {ref -> :firm|:moved|:loose} for every node with supports (:firm all resolved, :moved some resolved and some not, :loose none resolved); a node without supports is absent. With ref {:ref :state :supports [{:ref :status :pending?}]} plus :pending true when it is not firm only because of pending supports, or nil when it has no supports. A statement (prop:ID) also has :statement, :said-since and, in each support, :since: the publication since which the project says it without interruption, {:n :at :commit :batch}. They need the database of the project: a session in memory (--memory) has none of them. A prop:ID the project does not say now is never nil: {:ref :state :not-said :statement :said-since :last-said :stopped-at :history} when a publication said it, :stopped-at the first publication that no longer did and :history one entry per publication where it began, stopped or changed the files it is read from ({:publication :said :sources}); {:ref :state :never-said} when no publication of the database said it (they start when the database was made); {:ref :state :not-said :history :unavailable} in memory. Not said means that no source says it now, not that it is false. The file, part, lines and text of each support: (backing {:node ref})."
    :example "(certainty \"Decision\")"}
   {:name "backing"
    :signature "(backing) | (backing {:node ref}) | (backing {:path p})"
    :category "support"
    :read-only true
    :doc "What backs each node, down to the source: one row per at: anchor joined to a node by a standing proposition, [{:of :file :part :lines :text :status :since :ref :proposition :declared-at}]. :of is the node backed (a term, or prop:ID for a statement), :file and :part the file and the part of it ([] is the whole file), :lines its first and last line counted from 1 and :text what those lines say now (both absent when the part is not found now; a :text longer than 2000 characters is cut and says :text-cut true), :status as in certainty (:resolved, :changed, :missing), :since the publication since which the project says it without interruption ({:n :at :commit :batch}: the first time kimun read it so, and the commit git was at; absent in a session without database, --memory), :proposition the id of the statement that joins them and :declared-at where a declaration says it. :node keeps the supports of one node, :path those in one file. Why a statement holds in one answer: (backing {:node \"prop:ID\"})."
    :example "(backing {:path \"README.md\"})"}
   {:name "consequences"
    :signature "(consequences) | (consequences ref)"
    :category "support"
    :read-only true
    :doc "Where a change goes: from every node whose certainty is not :firm, the nodes with a path from it over the propositions that are not anchor relations (both directions, breadth first, no repeats): [{:from ref :state :reaches [refs]}]. With ref, only from that node (empty when it is firm or has no supports)."
    :example "(consequences)"}])

(defn- fns
  "The functions of the `support` group over the session context."
  [{:keys [root session-box cache-opts]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        file-exists? (fn [p]
                       (boolean (err/rescue-any (fn [_] false)
                                            (:abs (authoring/safe-project-path root p {:must-exist? true})))))
        support-input #(project/support-input root cache-opts)
        anchors-fn (fn
                     ([] (let [{:keys [propositions]} (project/read-all-propositions root cache-opts)]
                           (project/mark-replaced propositions (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default}))))
                     ([opts]
                      (let [{:keys [path since]} opts
                            {:keys [propositions]} (project/read-all-propositions root cache-opts)
                            sha (when (and (string? since) (not (str/blank? since)))
                                  (git/resolve-commit root since))
                            changed (when sha
                                      (-> (into #{} (mapcat (juxt :path :from))
                                                (remove nil? (git/changed-since root sha [".kimun"])))
                                          (disj nil)))
                            rows (project/mark-replaced propositions
                                                (declared-anchors/states host/host propositions
                                                                         {:read-now read-now
                                                                          :languages languages/default
                                                                          :read-then (when sha #(git/show root sha %))
                                                                          :changed changed}))]
                        (if (and (string? path) (not (str/blank? path)))
                          (let [norm (authoring/normalize-rel-path path)]
                            (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path]))) rows))
                          rows))))]
      {'anchors anchors-fn

       'view-data
       (fn [x]
         (with-certainty (views/view-data (current-db) x {:exists? file-exists?
                                                   :query-fn (session/query-fn @session-box)})
           (support/certainty (second (support-input)))))

       'certainty
       (fn
         ([] (support/certainty (second (support-input))))
         ([node] (let [[ps rows] (support-input)]
                   (certainty-of ps rows node (session/box-store session-box)))))

       'backing
       (let [told (fn [{:keys [node path]}]
                    (let [[_ rows] (support-input)
                          of (when (some? node) (ref/render (ref/parse (str node))))
                          norm (when (and (string? path) (not (str/blank? path))) (authoring/normalize-rel-path path))
                          rows (cond->> (filter :other-ref rows)
                                 of (filter #(= of (:other-ref %)))
                                 norm (filter #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path])))))]
                      (support/dated-supports
                       (support-rows rows read-now)
                       (said-since (session/box-store session-box) (set (map :proposition rows))))))]
         (fn
           ([] (told {}))
           ([opts] (told (or opts {})))))

       'consequences
       (fn
         ([] (apply support/consequences (support-input)))
         ([node] (let [[ps rows] (support-input)] (support/consequences ps rows node))))}))

(def group
  "The `support` functions of the SDK: `{:name :catalog :fns}`."
  {:name "support"
   :catalog catalog
   :fns fns})
