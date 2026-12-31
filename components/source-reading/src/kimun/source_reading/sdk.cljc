(ns kimun.source-reading.sdk
  "SDK functions that measure the anchors of the propositions: anchors, certainty, consequences and views."
  (:require [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.git.interface :as git]
            [kimun.graph-store.interface :as graph-store]
            [kimun.host.interface :as host]
            [kimun.include.interface :as include]
            [kimun.kernel.interface.ref :as ref]
            [kimun.languages.interface.languages :as languages]
            [kimun.proposition.interface :as props]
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
  [{:name "readings"
    :signature "(readings) | (readings {:files true})"
    :category "readings"
    :read-only true
    :doc "What the session knows of each `(reading …)` of the project, without reading any document again: {:known? true :readings [{:pattern :at :context :matched n :read n :failed [row…]}] :reading-errors [row…] :summary {:readings n :documents-matched m :documents-read m :documents-failed f}}, with the same field names as `kimun declare read`. Per reading: :pattern, :at (where it is declared) and :context, :matched files its pattern reached, :read of them its reader read, and :failed the rows of :reading-errors of that reading ({:path :pattern :at :type :message}, the line in :message as declaration-file:line:). With {:files true} each reading also carries :matched-files, the full list of files that matched. A reading that matched no file is listed with :matched 0, not omitted. :summary counts the distinct documents (the files the readers reach; :documents-failed the ones some reader failed on). It answers from what the session kept: after refresh! and when reopened from the saved database of the project; a `:sources` folder's files (`@name/…`) are among the matched. {:known? false :reason …} when this session knows no reading (--no-reading, or a database whose saved problems say none): nothing is invented."
    :example "(readings {:files true})"}
   {:name "anchors"
    :signature "(anchors) | (anchors {:path p :since commit})"
    :category "anchors"
    :read-only true
    :doc "Resolve all declared and reader anchors against workspace files (optionally filtered by :path or diffed against :since). A row whose proposition another one :replaces (reanchor!) carries :replaced true."
    :example "(anchors {:path \"src/kimun/kernel/graph/db.cljc\"})"}
   {:name "view-data"
    :signature "(view-data spec) | (view-data name)"
    :category "views"
    :read-only true
    :doc "Subgraph of a view: spec {:focus ref :depth n :direction :out|:in|:both}, {:query datalog} or {:hierarchy prefix}, with optional :relations, :types and :limit (default 200); a {:query … :standing true} runs over only what stands and answers :not-in-force; or the name of a (def-view ...). Returns {:spec :nodes :edges :groups :truncated} (+ :rows for a query); each node has its :parent in the dotted hierarchy and each edge its :relation-ancestors."
    :example "(view-data {:focus \"PureNamespace\" :depth 1})"}
   {:name "certainty"
    :signature "(certainty) | (certainty ref)"
    :category "support"
    :read-only true
    :doc "How firmly each node stands on its anchors, calculated now and never stored (principle 7). The supports of a node are the at: anchors joined to it by a proposition in either direction, each :missing when it is not found now, else :changed or :resolved against the stored fingerprint: the commit of stores seen (.kimun/seen.edn), else HEAD (no comparison outside a git repository). A re-anchored support found now but different from that commit is :pending (mark it seen with stores seen, or commit). Without arguments {ref -> :firm|:moved|:loose} for every node with supports (:firm all resolved, :moved some resolved and some not, :loose none resolved); a node without supports is absent. With ref {:ref :state :supports [{:ref :status :pending?}]} plus :pending true when it is not firm only because of pending supports, or nil when it has no supports. A statement (prop:ID) also has :statement, :said-since and, in each support, :since: the publication since which the project says it without interruption, {:n :at :commit :batch}. They need the database of the project: a session in memory (--memory) has none of them. A prop:ID the project does not say now is never nil: {:ref :state :not-said :statement :said-since :last-said :stopped-at :history} when a publication said it, :stopped-at the first publication that no longer did and :history one entry per publication where it began, stopped or changed the files it is read from ({:publication :said :sources}); {:ref :state :never-said} when no publication of the database said it (they start when the database was made); {:ref :state :not-said :history :unavailable} in memory. Not said means that no source says it now, not that it is false. A prop:ID takes the id whole or the start of it, six characters or more, as the answers in text show it: it names the same statement; the start of several is the error proposition/ambiguous, which names them, and fewer than six characters proposition/short-id. The file, part, lines and text of each support: (backing {:node ref})."
    :example "(certainty \"Decision\")"}
   {:name "backing"
    :signature "(backing) | (backing {:node ref}) | (backing {:path p}) | (backing {:node ref :publication pub})"
    :category "support"
    :read-only true
    :doc "What backs each node, down to the source: one row per at: anchor joined to a node by a standing proposition, [{:of :file :part :lines :text :status :since :ref :proposition :declared-at}]. :of is the node backed (a term, or prop:ID for a statement), :file and :part the file and the part of it ([] is the whole file), :lines its first and last line counted from 1 and :text what those lines say now (both absent when the part is not found now; a :text longer than 2000 characters is cut and says :text-cut true), :status as in certainty (:resolved, :changed, :missing), :since the publication since which the project says it without interruption ({:n :at :commit :batch}: the first time kimun read it so, and the commit git was at; absent in a session without database, --memory), :proposition the id of the statement that joins them and :declared-at where a declaration says it. :node keeps the supports of one node, :path those in one file. Why a statement holds in one answer: (backing {:node \"prop:ID\"}), ID whole or shortened as in certainty. With :publication (its number, its batch or the start of its commit, as in publication) the answer is what backed the node THEN, for a statement the project no longer says: the rows are those of the propositions that publication held, and :lines and :text are read from each file as it was at the commit of that publication, never from the files as they are now (without a commit a row has only :file and :part, :status :missing); those rows have no :since, and it needs the database of the project. What would be left if a source stopped saying it: (backing-without {:path p})."
    :example "(backing {:path \"README.md\"})"}
   {:name "backing-without"
    :signature "(backing-without {:path p}) | (backing-without {:path p :part locator}) | (backing-without {:path p :node ref})"
    :category "support"
    :read-only true
    :doc "If a source stopped saying it: which of the nodes it backs would be left without backing and which would still be backed, and by which other source. :path is the file that goes silent and :part one part of it (the :part a row of backing shows; without it, the whole file with every part); :node keeps one node (prop:ID for a statement, ID whole or shortened as in certainty). It is a count over the backings kimun already knows, the rows of (backing): the ones of that source are taken away and the certainty of each node is measured again over the ones left. Nothing is read again, nothing is written, no rule (shape) runs and nothing here says whether a statement is true or would be accepted: it does not try a new statement. Returns {:source {:path :part?} :facts [{:of :statement :context :answer :state-now :state-without :silenced [row] :remaining [row]}] :summary {:backed-by-it n :still-backed n :without-backing n} :counted text}: :answer is :still-backed when a support from another source is left (:remaining, each row as in backing: its file, part, lines, text, status) and :without-backing when none is; :state-now and :state-without are the certainty with every support and with the ones left (:firm, :moved, :loose; absent when none is left); :silenced are the supports that source gives now. A node the source does not back is not in :facts; a source that backs nothing answers :facts []."
    :example "(backing-without {:path \"README.md\"})"}
   {:name "consequences"
    :signature "(consequences) | (consequences ref)"
    :category "support"
    :read-only true
    :doc "Where a change goes: from every node whose certainty is not :firm, the nodes with a path from it over the propositions that are not anchor relations (both directions, breadth first, no repeats): [{:from ref :state :reaches [refs]}]. With ref, only from that node (empty when it is firm or has no supports); a prop:ID whole or shortened as in certainty."
    :example "(consequences)"}])

(defn- readings-answer
  "The answer of `(readings …)` over the session of `session-box`: per reading, what its
   pattern matched, what was read and what failed, from what the session remembered
   (`:reading-files`, `:reading-rows`); {:known? false …} when it remembers no reading."
  [session-box files?]
  (let [remembered (some-> @session-box session/remembered)
        rows (:reading-files remembered)
        errors (vec (or (:reading-rows remembered) []))]
    (if (nil? rows)
      {:known? false
       :reason "this session knows no reading: it read no document (--no-reading), or it reopened a database whose saved problems say none"}
      ;; two readings may share a pattern: a failure is of the one declared where it says
      (let [readings (mapv (fn [{:keys [pattern at context matched]}]
                             (let [matched (vec matched)
                                   mset (set matched)
                                   failed (filterv #(= [pattern at] [(:pattern %) (:at %)]) errors)
                                   failed-matched (count (into #{} (comp (map :path) (filter mset)) failed))]
                               (cond-> {:pattern pattern :at at :context context
                                        :matched (count matched)
                                        :read (- (count matched) failed-matched)
                                        :failed failed}
                                 files? (assoc :matched-files matched))))
                           rows)
            docs (into #{} (mapcat :matched) rows)
            failed-docs (into #{} (map :path) errors)]
        {:known? true
         :readings readings
         :reading-errors errors
         :summary {:readings (count readings)
                   :documents-matched (count docs)
                   :documents-read (count (remove failed-docs docs))
                   :documents-failed (count failed-docs)}}))))

(defn- fns
  "The functions of the `support` group over the session context."
  [{:keys [root session-box cache-opts]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        file-exists? (fn [p] (sdk-files/readable-file? root p))
        support-input #(project/support-input root cache-opts)
        ;; a prop: reference with its id whole: the shortened id an answer shows names the
        ;; same statement, one no longer said too (the publications are asked for a start)
        whole (fn [node propositions]
                (props/whole-ref (cond-> node (some? node) str) (map :id propositions)
                                 #(some-> (session/box-store session-box) (graph-store/ids-starting %))))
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
                                          (disj nil)
                                          ;; a `@name/…` anchor has no baseline in this repo's git
                                          (into (props/source-anchor-paths propositions))))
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
      {'readings
       (fn
         ([] (readings-answer session-box false))
         ([opts] (readings-answer session-box (boolean (:files opts)))))

       'anchors anchors-fn

       'view-data
       (fn [x]
         (with-certainty (views/view-data (current-db) x {:exists? file-exists?
                                                   :query-fn (session/query-fn @session-box)
                                                   :standing-fn (session/standing-fn @session-box)})
           (support/certainty (second (support-input)))))

       'certainty
       (fn
         ([] (support/certainty (second (support-input))))
         ([node] (let [[ps rows] (support-input)]
                   (certainty-of ps rows (whole node ps) (session/box-store session-box)))))

       'backing
       (let [dated (fn [told ids]
                     (support/dated-supports told (said-since (session/box-store session-box) (set ids))))
             then (fn [node pub]
                    (let [store (or (session/box-store session-box)
                                    (err/raise :publication/no-database
                                               (str "what backed a node at a publication is read from the database of the project, and this session keeps none: "
                                                    "it runs in memory (`--memory`, `--no-reading`, or another process holds the database)")
                                               {}))
                          {:keys [publication propositions]} (graph-store/propositions-at store pub)]
                      (project/backing-at root propositions node (:commit publication))))
             told (fn [{:keys [node path publication]}]
                    (if (some? publication)
                      (then (or (some-> node (whole (first (support-input))))
                                (err/raise :support/bad-node "(backing {:publication pub}) needs the node it is asked of: {:node \"prop:ID\" :publication pub}" {}))
                            publication)
                      (let [[ps rows] (support-input)
                            of (when (some? node) (ref/render (ref/parse (whole node ps))))
                            norm (when (and (string? path) (not (str/blank? path))) (authoring/normalize-rel-path path))
                            rows (cond->> (filter :other-ref rows)
                                   of (filter #(= of (:other-ref %)))
                                   norm (filter #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path])))))]
                        (dated (project/told-supports rows read-now) (map :proposition rows)))))]
         (fn
           ([] (told {}))
           ([opts] (told (or opts {})))))

       'backing-without
       (fn [opts]
         (let [{:keys [path part node]} (when (map? opts) opts)
               _ (when-not (and (string? path) (not (str/blank? path)))
                   (err/raise :support/no-source
                              "(backing-without {:path p}) needs the file that goes silent: {:path \"README.md\"}, with :part to name one part of it"
                              {:given opts}))
               norm (authoring/normalize-rel-path path)
               part (when (some? part) (vec part))
               [ps rows] (support-input)
               told (project/told-supports (filter :other-ref rows) read-now)
               of (when (some? node) (ref/render (ref/parse (whole node ps))))
               silent? (fn [row] (and (= norm (authoring/normalize-rel-path (:file row)))
                                      (or (nil? part) (= part (:part row)))))
               history (said-since (session/box-store session-box) (set (map :proposition told)))
               told (support/dated-supports told history)
               facts (cond->> (support/without told silent?)
                       of (filter #(= of (:of %))))
               said (into {} (map (juxt :id identity)) (graph-store/told-statements ps))
               facts (mapv (fn [{node :of :as fact}]
                             (let [st (some->> (proposition-id node) (get said))]
                               ;; in the order it is read
                               (merge (array-map :of node)
                                      (when st (select-keys st [:statement :context]))
                                      (dissoc fact :of))))
                           facts)]
           (array-map
            :source (cond-> {:path norm} part (assoc :part part))
            :summary (array-map :backed-by-it (count facts)
                                :still-backed (count (filter #(= :still-backed (:answer %)) facts))
                                :without-backing (count (filter #(= :without-backing (:answer %)) facts)))
            :facts facts
            :counted (str "a count over the backings kimun knows now: the supports of this source are left out and what is left is counted. "
                          "Nothing was read again or written, no rule ran, and it does not say whether a statement is true or would be accepted"))))

       'consequences
       (fn
         ([] (apply support/consequences (support-input)))
         ([node] (let [[ps rows] (support-input)] (support/consequences ps rows (whole node ps)))))}))

(def group
  "The `support` functions of the SDK, and `readings` (what each reading matched, read and
   failed on): `{:name :catalog :fns}`."
  {:name "support"
   :catalog catalog
   :fns fns})
