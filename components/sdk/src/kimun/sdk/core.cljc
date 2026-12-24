(ns kimun.sdk.core
  "Ring 3 S-expression SDK injected into `kimun.lib.session.session`: exposes
   project files, declared/reading anchors, universal type checks, AST
   compaction, Kernel DB graph queries/analytics, generated previews/writers,
   block decomposition/recomposition authoring, and atomic declaration appends
   so Clojure, Python, JS, MCP, and HTTP clients can compose every Kimun
   capability via S-expressions."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.session.interface.session :as session]
            [kimun.workspace-io.interface.author :as author]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.git :as git]
            [kimun.ports.interface.seen :as seen]
            [kimun.graph.interface.db :as db]
            [kimun.action.interface.hooks :as hooks]
            [kimun.action.interface.contributions :as contributions]
            [kimun.ports.interface.contributor :as contributor]
            [kimun.contributor.interface :as contrib]
            [kimun.base.interface.err :as err]
            [kimun.base.interface.ref :as ref]
            [kimun.session.interface.repl :as repl]
            [kimun.declare.interface.amend :as amend]
            [kimun.declare.interface.authoring :as authoring]
            [kimun.declare.interface.propagate :as propagate]
            [kimun.support.interface.support :as support]
            [kimun.typing.interface.typing :as typing]
            [kimun.views.interface.views :as views]
            [kimun.projection.interface.write :as write-seen]
            [kimun.declare.interface.declare :as declare]
            [kimun.declaration-files.interface :as ops-decl]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.languages.interface.languages :as languages]
            [kimun.declare.interface.generate :as generate]
            [kimun.declare.interface.propositions :as props]
            [kimun.declare.interface.reading :as reading]
            [kimun.declare.interface.reading-cache :as reading-cache]
            [kimun.models.interface.extract :as extract]
            [kimun.models.interface.projection :as projection]
            [kimun.rdf.interface.process :as rdf-process]
            [kimun.rdf.interface.shapes :as rdf-shapes]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.pkg.interface.create :as ops-pkg]
            [kimun.sdk.graph :as sdk-graph]
            [kimun.sdk.rdf :as sdk-rdf]
            [kimun.search.interface :as sdk-corpus]
            [kimun.sdk.scxml :as sdk-scxml]
            [kimun.sdk.types :as sdk-types]
            [kimun.sdk.catalog :as sdk-catalog]
            [kimun.workspace-io.interface.files :as sdk-files]
            [kimun.workspace-io.interface.grep :as sdk-grep]
            [kimun.vocabulary.interface :as grammar]
            [kimun.workspace-io.interface.activity :as activity]
            [kimun.workspace-io.interface.edit :as edit-ops]
            [kimun.project-writer.interface :as writer]
            [kimun.reference.interface :as reference]))

(def contributions-file
  "The contribution log of a project: proposals and every decision about them, in
   order (`kimun.kernel.action.contributions`); versioned with the project."
  "kimun/contributions.edn")

(def default-contributions-target
  "Where an accepted model contribution is declared unless `:to` says otherwise."
  "kimun/contributions.clj")

(def default-corrections-target
  "Where `correct!` writes `(correction prop:<id> ...)` unless `:to` says otherwise."
  "kimun/corrections.clj")

(defn- read-all-propositions
  "Evaluates project declarations and optional `(reading ...)` assertions for
   `anchors`, `preview`, and `generate!`, reusing optional `:eval-cache` and
   `:reading-mem-cache` atoms when provided."
  ([root] (read-all-propositions root {}))
  ([root cache-opts]
   (let [sources (sdk-files/project-sources root)]
     (if (empty? sources)
       {:results [] :propositions [] :recipes [] :reading-errors [] :paths (sdk-files/repo-file-list root)}
       (let [eval-opts {:eval-cache (or (:eval-cache cache-opts) declare/eval-cache*)}
             results (declare/read-project host/host sources eval-opts)
             declared (vec (mapcat :propositions results))
             rs (declare/readers results)
             recs (declare/recipes results)
             all-ps (sdk-files/repo-file-list root)]
         (if (empty? rs)
           {:results results :propositions declared :recipes recs :reading-errors [] :paths all-ps}
           (let [gen-paths (into #{} (map :path) recs)
                 rcache (reading-cache/open-cache root sources
                                                  (cond-> {}
                                                    (:reading-mem-cache cache-opts) (assoc :mem-cache (:reading-mem-cache cache-opts))))
                 {:keys [emitted errors]} (reading/run rs all-ps {:read-now (sdk-files/project-reader root)
                                                                  :exclude gen-paths
                                                                  :cache (:cache-opt rcache)})]
             ((:flush! rcache))
             {:results results
              :propositions (reading/combine declared emitted)
              :recipes recs
              :reading-errors errors
              :paths (vec (remove gen-paths all-ps))})))))))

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

(defn- seen-baseline
  "The commit Sostén compares the anchors with, the same one `declare anchors` uses
   without `--since`: the pointer of `stores seen` (`<root>/.kimun/seen.edn` of a
   store; a damaged one is `git/bad-pointer`, never ignored), else HEAD; nil when
   `root` is not a git repository or has no commits (then nothing is compared)."
  [root]
  (let [store-dir (str (fs/path root ".kimun"))]
    (or (seen/read-pointer store-dir root)
        (try (git/repo-head root)
             (catch clojure.lang.ExceptionInfo e
               (if (#{:git/not-a-repository :git/no-commits} (:type (ex-data e))) nil (throw e)))))))

(defn- support-rows
  "The anchor rows of `propositions` as Sostén measures them (`support/compared-rows`):
   resolved now and compared with `seen-baseline`."
  [root read-now propositions]
  (let [now (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default})
        sha (seen-baseline root)
        cmp (when sha
              (declared-anchors/states host/host propositions
                                       {:read-now read-now
                                        :languages languages/default
                                        :read-then #(git/show root sha %)
                                        :changed (-> (into #{} (mapcat (juxt :path :from))
                                                           (remove nil? (git/changed-since root sha [".kimun"])))
                                                     (disj nil))}))]
    (support/compared-rows propositions now cmp)))

(defn anchor-standing
  "The Sostén rows of `propositions` (resolved now, compared with the seen
   baseline, standing after re-anchoring) that `(certainty)` and
   `(consequences)` measure, for propositions a caller already holds (the
   tolerant session of `kimun doctor`)."
  [root propositions]
  (support/standing propositions (support-rows root (sdk-files/project-reader root) propositions)))

;; ------------------------------------------ graph analysis and text links
;; The FALTA operations of taxonomia-vs-kimun.md that kimun already had as
;; libraries (`kimun.lib.analysis.analysis`, `kimun.lib.links`).

(defn- node-has-anchor-on?
  "True when proposition node `node` (or any element inside a collection node)
   is an `:anchor` referencing normalized path `norm`."
  [norm node]
  (cond
    (map? node)
    (when-let [ap (get-in node [:anchor :path])]
      (= norm (authoring/normalize-rel-path ap)))

    (vector? node)
    (boolean (some #(node-has-anchor-on? norm %) node))

    :else false))

(defn- has-anchor-on?
  "True when any proposition in `db` holds an `:anchor` pointing at `norm`."
  [db norm]
  (boolean (some (fn [p]
                   (or (node-has-anchor-on? norm (:a p))
                       (node-has-anchor-on? norm (:b p))))
                 (:propositions db))))

(defn make-sdk-fns
  "Constructs the symbol -> function map injected as `:extra-fns` into
   `kimun.lib.session.session/open`. Enforces path confinement and blocks mutating
   calls when `allow-writes?` is false."
  [{:keys [root session-box allow-writes? reload-fn contributors cache-opts external-roots]}]
(let [reload-fn (when reload-fn
                    (fn [& args]
                      (let [r (apply reload-fn args)]
                        (when @session-box
                          (activity/rebuild-mirror! root @session-box))
                        r)))
        ensure-writable! (fn [op]
                           (when-not allow-writes?
                             (err/raise :eval/read-only
                                        (str "`" op "` is blocked in --read-only mode")
                                        {:op op})))
        read-now (sdk-files/project-reader root)
        current-db #(:db (session/snapshot @session-box))
        file-exists? (fn [p]
                       (boolean (err/rescue-any (fn [_] false)
                                            (:abs (authoring/safe-project-path root p {:must-exist? true})))))
        ;; A row whose proposition another one :replaces (reanchor!) says so.
        mark-replaced (fn [propositions rows]
                        (let [gone (support/replaced-ids propositions)]
                          (mapv #(cond-> % (contains? gone (:proposition %)) (assoc :replaced true)) rows)))
        anchors-fn (fn
                     ([] (let [{:keys [propositions]} (read-all-propositions root cache-opts)]
                           (mark-replaced propositions (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default}))))
                     ([opts]
                      (let [{:keys [path since]} opts
                            {:keys [propositions]} (read-all-propositions root cache-opts)
                            sha (when (and (string? since) (not (str/blank? since)))
                                  (git/resolve-commit root since))
                            changed (when sha
                                      (-> (into #{} (mapcat (juxt :path :from))
                                                (remove nil? (git/changed-since root sha [".kimun"])))
                                          (disj nil)))
                            rows (mark-replaced propositions
                                                (declared-anchors/states host/host propositions
                                                                         {:read-now read-now
                                                                          :languages languages/default
                                                                          :read-then (when sha #(git/show root sha %))
                                                                          :changed changed}))]
                        (if (and (string? path) (not (str/blank? path)))
                          (let [norm (authoring/normalize-rel-path path)]
                            (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path]))) rows))
                          rows))))
        run-generate! (fn [check]
                        (when-not check (ensure-writable! "generate!"))
                        (let [{:keys [recipes propositions paths]} (read-all-propositions root cache-opts)
                              ask-ctx {:propositions propositions :paths paths :read-now read-now}
                              _ (doseq [r recipes]
                                  (when-let [why (generate/forbidden (:path r))]
                                    (err/raise :declare/bad-generated why {:path (:path r)})))
                              texts (generate/run host/host recipes ask-ctx {})]
                          (if check
                            (mapv (fn [{:keys [path text]}]
                                    (let [old (read-now path)]
                                      {:path path
                                       :status (cond (nil? old) :missing (= old text) :same :else :differs)}))
                                  texts)
                            (if (seq texts)
                              (:files (writer/guarded-save-many! @session-box nil root
                                                          (mapv (fn [{:keys [path text]}]
                                                                  {:path path :content text})
                                                                texts)
                                                          {:actor "kimun/generate" :op :generate!}))
                              []))))
        decompose-fn (fn [rel-path]
                       (let [db (current-db)
                             norm (authoring/normalize-rel-path rel-path)
                             ;; The reader shows the anchors as Sostén measures them; skip scanning when db holds no anchor on norm.
                             ancs (if (has-anchor-on? db norm)
                                    (let [ps (:propositions (read-all-propositions root cache-opts))]
                                      (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path])))
                                               (mark-replaced ps (support-rows root read-now ps))))
                                    [])
                             t-res (:results (typing/validate host/host db {:read-now read-now}))]
                         (authoring/decompose-document host/host root db ancs t-res norm)))
        ;; Sostén reads the declarations as written (with :reason/:replaces) and the
        ;; anchors as they are now; nothing is kept between calls.
        support-input (fn []
                        (let [ps (:propositions (read-all-propositions root cache-opts))]
                          [ps (support/standing ps (support-rows root read-now ps))]))
        save! (fn [op rel-path body opts]
                (ensure-writable! op)
                (let [res (writer/guarded-save! @session-box reload-fn root rel-path
                                         (assoc body
                                                :expected-hash (:expected-hash opts)
                                                :base (:base opts))
                                         {:op (keyword op)
                                          :actor (:actor opts)
                                          :reason (:reason opts)
                                          :group (:group opts)
                                          :external-roots (or (:external-roots opts) external-roots)})]
                  (assoc res :written true :document (when-not (activity/outside-project? root (:path res) {:external-roots external-roots})
                                                       (decompose-fn (:path res))))))
        write-file! (fn [rel-path content opts]
                      (save! "write-file!" rel-path {:content content} opts))
        save-blocks! (fn [rel-path blocks opts]
                       (save! "save-blocks!" rel-path {:blocks blocks} opts))
        edit-file! (fn [rel-path edits opts]
                     (ensure-writable! "edit-file!")
                     (let [opts (or opts {})
                           expected (:expected-hash opts)]
                       (when (str/blank? (str expected))
                         (err/raise :edit/expected-hash-required
                                    "edit-file! requires :expected-hash (the :content-hash read before editing)"
                                    {:path (str rel-path)}))
                       (let [{:keys [abs path]} (activity/resolve-entry root {:path rel-path}
                                                                      {:external-roots (or (:external-roots opts) external-roots)})
                             _ (when-not (fs/regular-file? abs)
                                 (err/raise :edit/missing (str "no such file: " path) {:path path}))
                             content (slurp (str abs))
                             actual (write-seen/content-hash (.getBytes ^String content "UTF-8"))]
                         (when-not (= (str expected) actual)
                           (err/raise :authoring/conflict
                                      (str "file changed on disk since it was read: " path)
                                      {:path path :expected (str expected) :actual actual}))
                         (let [{:keys [text matchers replacements diff]}
                               (edit-ops/apply-edits content edits {:path (str path)})
                               res (save! "edit-file!" rel-path {:content text} opts)]
                           (assoc res :matchers matchers :replacements replacements :diff diff)))))
        str-key (fn [k] (if (keyword? k) (name k) (str k)))
        projection-report-fn
        (fn [proj-name]
          (let [db (current-db)
                projs (db/projections db)
                target (when proj-name
                         (let [pn (str proj-name)]
                           (or (some #(when (= pn (:name %)) %) projs)
                               (err/raise :projection/unknown
                                          (str "no projection named `" pn "`")
                                          {:projection pn}))))
                st @(:state @session-box)
                cached-rep (:projection-report st)
                cached-rts (:projection-roundtrips st)
                computed (when (or (nil? cached-rep) (nil? cached-rts))
                           (when (seq projs)
                             (projection/ingest-project db (sdk-files/repo-file-list root) read-now {:roundtrip? true})))
                base-rep (or cached-rep
                             (when computed (dissoc computed :ops :docs))
                             {:files 0 :read 0 :findings [] :per-projection []})
                all-rts (or cached-rts
                            (when computed (mapv :roundtrip (:docs computed)))
                            [])
                shape-res (when (and (seq projs) (fs/exists? (rdf-process/python-path)))
                            (rdf-shapes/validate-shapes
                             host/host db (rdf-process/engine)
                             {:read-now read-now
                              :shape (when target (get-in target [:spec :shape]))
                              :grammar-db (grammar/grammar-db)}))
                violations (vec (or (:results shape-res) []))]
            (if target
              (let [pn (:name target)
                    linked (set (projection/linked-files db (sdk-files/repo-file-list root) target))
                    rts (filterv #(contains? linked (:path %)) all-rts)
                    per (filterv #(= pn (:projection %)) (:per-projection base-rep))
                    findings (filterv #(= pn (:projection %)) (:findings base-rep))]
                {:projection pn
                 :files (reduce + 0 (map :files per))
                 :read (reduce + 0 (map :read per))
                 :findings findings
                 :per-projection per
                 :violations violations
                 :conforms (if shape-res (:conforms shape-res) true)
                 :roundtrips rts
                 :roundtrip-summary {:total (count rts)
                                     :exact (count (filter :exact? rts))
                                     :with-losses (count (remove :exact? rts))
                                     :losses-by-kind (frequencies (mapcat :losses rts))}})
              (assoc base-rep
                     :violations violations
                     :conforms (if shape-res (:conforms shape-res) true)
                     :roundtrips all-rts
                     :roundtrip-summary {:total (count all-rts)
                                         :exact (count (filter :exact? all-rts))
                                         :with-losses (count (remove :exact? all-rts))
                                         :losses-by-kind (frequencies (mapcat :losses all-rts))}))))
        write-projection-fn
        (fn [rel-path fields opts]
          (ensure-writable! "write-projection!")
          (let [db (current-db)
                norm (authoring/normalize-rel-path rel-path)
                proj (if-let [pn (:projection opts)]
                       (let [pn-str (str pn)]
                         (or (some #(when (= pn-str (:name %)) %) (db/projections db))
                             (err/raise :projection/unknown
                                        (str "no projection named `" pn-str "`")
                                        {:projection pn-str})))
                       (or (projection/find-projection-for-path db (sdk-files/repo-file-list root) norm)
                           (err/raise :projection/unknown
                                      (str "no projection matches path `" norm "`")
                                      {:path norm})))
                _ (when (and (= false (get-in proj [:spec :edit-policy :allow-direct?]))
                             (not (:force? opts)))
                    (err/raise :projection/policy-denied
                               (str "direct write denied by `:edit-policy` on projection `" (:name proj) "` (pass {:force? true} to override)")
                               {:projection (:name proj) :path norm :edit-policy (get-in proj [:spec :edit-policy])}))
                _ (when-not (map? fields)
                    (err/raise :projection/bad-value
                               "write-projection! fields must be a map"
                               {:path norm :fields (pr-str fields)}))
                patch (into {} (map (fn [[k v]] [(str-key k) v])) (or fields {}))
                remove-keys (map str-key (or (:remove opts) []))
                base-src (cond
                           (string? (:base opts)) (:base opts)
                           :else (read-now norm))
                base-raw (if (string? base-src)
                           (->> (extract/extract-raw (get-in proj [:spec :template]) base-src)
                                (remove (fn [[_ v]] (or (nil? v) (= "" v))))
                                (into {}))
                           {})
                base-cleaned (reduce dissoc base-raw remove-keys)
                merged (reduce-kv (fn [m k v]
                                    (if (nil? v) (dissoc m k) (assoc m k v)))
                                  base-cleaned
                                  patch)
                new-text (projection/render db (:name proj) merged)
                save-res (writer/guarded-save! @session-box reload-fn root norm
                                        {:content new-text
                                         :expected-hash (:expected-hash opts)
                                         :base (:base opts)}
                                        {:op :write-projection!
                                         :actor (:actor opts)
                                         :reason (:reason opts)
                                         :group (:group opts)})
                final-bytes (let [txt-now (or (read-now norm) new-text)]
                              (.getBytes txt-now "UTF-8"))]
            (assoc save-res
                   :written true
                   :projection (:name proj)
                   :content-hash (write-seen/content-hash final-bytes))))
        ;; The contribution log, kimun/contributions.edn: proposals and every
        ;; decision, in order (kimun.kernel.action.contributions).
        log-rel contributions-file
        read-events (fn [] (contributions/read-log (read-now log-rel) log-rel))
        log! (fn [events]
               (when (seq events)
                 (let [all (into (read-events) events)]
                   (writer/guarded-save! @session-box nil root log-rel {:content (contributions/render all)}
                                  {:op :contribution-log :actor (:actor (first events))})))
               events)
        log-hook-proposals! (fn [results]
                              ;; what :propose hooks proposed, unless that hook's
                              ;; proposal is already pending (a react that fires
                              ;; again does not repeat it)
                              (let [open (into #{} (map (juxt :id :by)) (contributions/pending (read-events)))
                                    at (author/now-iso)]
                                (log! (vec (distinct
                                            (for [r results
                                                  :when (= :proposed (:status r))
                                                  p (:propositions r)
                                                  :when (not (contains? open [(:id p) (:by p)]))]
                                              (contributions/event :proposed (assoc p :author-kind :hook :at at))))))))
        run-hook (fn [hook-name subject]
                   (let [s @session-box
                         db (current-db)
                         k (if (string? hook-name) hook-name (str hook-name))
                         hook (get-in db [:hooks k])
                         _ (when-not hook
                             (err/raise :action/unknown-hook (str "no hook named `" k "` is declared") {:hook k}))
                         res (hooks/run! db hook {:type :manual :subject subject} (writer/hook-opts s root))]
                     (when-let [ops (seq (hooks/session-ops [res]))]
                       (ensure-writable! "run-hook")
                       (session/transact! s ops))
                     (log-hook-proposals! [res])
                     res))
        react (fn []
                (let [s @session-box
                      db (current-db)
                      cert (support/certainty (second (support-input)))
                      results (hooks/on-support db cert (writer/hook-opts s root))]
                  (when-let [ops (seq (hooks/session-ops results))]
                    (ensure-writable! "react")
                    (session/transact! s ops))
                  (log-hook-proposals! results)
                  {:certainty cert :hooks results}))
        author-of (fn [by] (author/resolve-author by (into {} (System/getenv)) (str root) "kimun-sdk"))
        context-file (fn [ctx]
                       ;; the kimun/*.clj file whose ns is ctx, else the path that ns names
                       (or (first (filter #(= ctx (writer/file-context % (read-now %))) (sdk-files/kimun-files root)))
                           (str (str/replace (str/replace ctx "." "/") "-" "_") ".clj")))
        target-context (fn [to]
                         (let [{:keys [rel]} (authoring/safe-project-path root to {:must-exist? false})]
                           (when-not (and (str/ends-with? rel ".clj") (str/starts-with? rel "kimun/"))
                             (err/raise :declare/bad-target "declaration target must be a *.clj file under kimun/" {:to rel}))
                           (writer/file-context rel (read-now rel))))
        ;; Declares (r a b) of `p` in `to` as writer/add-declaration! does, keeping what
        ;; lived only in the session (hooks' propositions, closing facts) across
        ;; the reload, and requiring the relation's context when it is another.
        declare-keeping! (fn [to p note extra-ops]
                           (let [db (current-db)
                                 tctx (target-context to)
                                 rctx (get-in (db/relations db) [(:r p) :context])
                                 kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                                             (-> q (dissoc :id :also-at) (assoc :op :assert))))
                                 res (writer/add-declaration! root @session-box reload-fn to
                                                       (hooks/proposal-form (assoc p :context tctx))
                                                       (cond-> note
                                                         (and rctx (not= rctx tctx)) (assoc :require-context rctx)))]
                             (session/transact! @session-box (into kept extra-ops))
                             res))
        proposal-target (fn [p opts]
                          (or (:to opts)
                              (when (= :hook (:author-kind p))
                                (get-in (first (filter #(= (:by p) (hooks/origin %)) (db/hooks (current-db))))
                                        [:at :file]))
                              (when (:context p) (context-file (:context p)))
                              (err/raise :cli/usage (str "no file to declare proposal " (:id p) " in: give {:to \"kimun/….clj\"}")
                                         {:id (:id p)})))
        accept-proposal (fn [id opts]
                          (ensure-writable! "accept-proposal")
                          (let [p (contributions/proposal (read-events) id)
                                to (proposal-target p opts)
                                by (author-of (:by opts))
                                res (declare-keeping! to p {:by by :reason (str "accepted proposal " id)}
                                                      [(hooks/acceptance id by)])]
                            (log! [(contributions/event :accepted (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :at (author/now-iso)))])
                            (assoc res :accepted id :by by)))
        dismiss-proposal (fn [id reason opts]
                           (ensure-writable! "dismiss-proposal")
                           (let [p (contributions/proposal (read-events) id)
                                 by (author-of (:by opts))
                                 fact (hooks/dismissal id reason by)]
                             (session/transact! @session-box [fact])
                             (log! [(contributions/event :dismissed (assoc (select-keys p [:id :r :a :b :context])
                                                                         :by by :reason reason :at (author/now-iso)))])
                             {:dismissed id :by by :reason reason}))
        replace-proposal (fn [id replacement reason opts]
                           (ensure-writable! "replace-proposal")
                           (when-not (and (string? reason) (not (str/blank? reason)))
                             (err/raise :action/no-reason "replacing a proposal needs a reason" {:id id}))
                           (let [p (contributions/proposal (read-events) id)
                                 to (proposal-target p opts)
                                 by (author-of (:by opts))
                                 q (assoc (contributions/check-proposition (current-db) replacement)
                                          :context (target-context to))
                                 new-id (db/proposition-id host/host q)
                                 res (declare-keeping! to q {:by by :reason reason} [])]
                             (log! [(contributions/event :replaced (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :reason reason :replacement new-id
                                                                        :at (author/now-iso)))])
                             (assoc res :replaced id :replacement new-id :by by)))
        contribute! (fn [c opts]
                      (ensure-writable! "contribute!")
                      (let [db (current-db)
                            checked (contributions/check db c)
                            to (or (:to opts) default-contributions-target)
                            p (assoc checked :context (target-context to))
                            id (db/proposition-id host/host p)
                            {:keys [decision reason decided-by]} (hooks/decide db checked (writer/hook-opts @session-box root))
                            ev (assoc p :id id :author-kind :model :at (author/now-iso)
                                      :decided-by decided-by :reason reason)]
                        (case decision
                          :accept (do (declare-keeping! to p {:by (:by p) :reason (:why p) :probability (:probability p)} [])
                                      (log! [(contributions/event :auto-accepted ev)]))
                          :propose (log! [(contributions/event :proposed ev)])
                          :discard (log! [(contributions/event :auto-discarded ev)]))
                        {:id id :decision decision :reason reason :decided-by decided-by}))
        correct! (fn [prop-id reason opts]
                   (ensure-writable! "correct!")
                   (when-not (and (string? reason) (not (str/blank? reason)))
                     (err/raise :action/no-reason "correcting a calculated proposition needs a reason" {:id prop-id}))
                   (let [raw (str prop-id)
                         id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                         db (current-db)
                         p (first (filter #(= id (:id %)) (:propositions db)))]
                     (when-not p
                       (err/raise :action/unknown-proposal (str "no proposition " (pr-str id)) {:id id}))
                     (when (not= :calculated (:how p))
                       (err/raise :action/not-calculated
                                  (str "only :calculated propositions can be corrected, got " (pr-str (:how p)))
                                  {:id id :how (:how p)}))
                     (let [to (or (:to opts) default-corrections-target)
                           tctx (target-context to)
                           {:keys [abs rel]} (authoring/safe-project-path root to {:must-exist? false})
                           by (author-of (:by opts))
                           kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                                       (-> q (dissoc :id :also-at) (assoc :op :assert))))
                           has-rel? (some #(and (= (str (or tctx (writer/default-decl-context rel))) (:context %))
                                                (= "correction" (:name %)))
                                          (vals (:relations db)))
                           _ (when (or (not (fs/regular-file? abs)) (not has-rel?))
                               (writer/add-declaration! root @session-box reload-fn rel
                                                 "(relation correction \"Marks a calculated proposition as rejected by a person.\" {:kind :annotation})"
                                                 {:context (or tctx (writer/default-decl-context rel)) :by by}))
                           res (writer/add-declaration! root @session-box reload-fn rel
                                                 (str "(correction prop:" id " " (pr-str reason) ")")
                                                 {:by by :reason reason})]
                       (when (seq kept)
                         (session/transact! @session-box kept))
                       (assoc res :corrected id :by by :reason reason))))
        ;; assert! (K5): a session assertion persisted as a declaration. Unlike
        ;; assert-prop (session only, dropped by reload!), assert! writes the
        ;; (r a b) form into the declaration file of the proposition's context
        ;; through writer/add-declaration! (the K1 activity funnel), so it survives
        ;; reload!, is versioned by git and can be reverted with revert!.
        ;; retract! removes that form again (ops.declare/remove-form!).
        assert-impl! (fn [prop-map opts]
                       (ensure-writable! "assert!")
                       (let [db (current-db)
                             checked (contributions/check-proposition db prop-map)
                             by (author-of (or (:by opts) (:actor opts)))
                             to (or (:to opts)
                                    (let [ctx (or (:context opts) (get-in db [:relations (:r checked) :context]))]
                                      (when-not (and ctx (seq (str ctx)) (not (str/starts-with? (str ctx) "vocab.")))
                                        (err/raise :persist/no-context
                                                   (str "assert! cannot tell where to declare " (pr-str (:r checked))
                                                        ": its relation has no context; give {:context ctx} or {:to \"kimun/….clj\"}")
                                                   {:r (:r checked)}))
                                      (or (first (filter #(= (str ctx) (writer/file-context % (read-now %))) (sdk-files/kimun-files root)))
                                          (str "kimun/" (-> (str ctx) (str/replace "." "/") (str/replace "-" "_")) ".clj"))))
                             tctx (target-context to)
                             rctx (get-in db [:relations (:r checked) :context])
                             p (assoc checked :context tctx)
                             id (db/proposition-id host/host p)
                             res (writer/add-declaration! root @session-box reload-fn to
                                                   (hooks/proposal-form p)
                                                   (cond-> {:by by :reason (:reason opts) :group (:group opts)
                                                            :replaces (:replaces opts)
                                                            :op :assert!
                                                            :ns-docstring (str "Propositions asserted from a session with assert! in context " tctx ".")}
                                                     (and rctx (not= rctx tctx)) (assoc :require-context rctx)
                                                     (:context opts) (assoc :context (str (:context opts)))
                                                     (:expected-hash opts) (assoc :expected-hash (:expected-hash opts))))]
                         (assoc res :persisted true :id id
                                :proposition (first (filter #(= id (:id %)) (:propositions (current-db)))))))
        retract-impl! (fn [prop-id opts]
                        (ensure-writable! "retract!")
                        (let [raw (str prop-id)
                              id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                              db (current-db)
                              p (first (filter #(= id (:id %)) (:propositions db)))]
                          (when-not p
                            (err/raise :action/unknown-proposal (str "no proposition " (pr-str id)) {:id id}))
                          (let [file (get-in p [:at :file])]
                            (when-not file
                              (err/raise :persist/not-persisted
                                         (str "proposition " id " is not declared in any kimun/*.clj file: it lives only in this session (assert! persists a proposition; assert-prop is session-only)")
                                         {:id id}))
                            (let [tctx (target-context file)
                                  form (hooks/proposal-form (assoc p :context tctx))
                                  by (author-of (or (:by opts) (:actor opts)))
                                  res (ops-decl/remove-form! [form]
                                                             {:to file :by by :actor by :reason (:reason opts)
                                                              :group (:group opts) :op :retract!}
                                                             {:cwd (str root) :env (into {} (System/getenv))})
                                  data (:data res)]
                              (when-not (:removed data)
                                (err/raise :persist/not-persisted
                                           (str "the form declaring " id " was not found in " file)
                                           {:id id :file file :form form}))
                              (writer/invoke-reload! reload-fn [file])
                              (-> data (dissoc :root) (assoc :retracted id :removed true :proposition p))))))
        ask-contributor! (fn [nm request]
                           (ensure-writable! "ask-contributor!")
                           (let [c (contrib/lookup contributors nm)
                                 answers (contributor/contribute c (contributor/check-request request))]
                             (when-not (sequential? answers)
                               (err/raise :action/bad-contributor
                                          (str "contributor `" nm "` must answer a sequence of contributions, got " (pr-str answers))
                                          {:name (str nm)}))
                             (mapv #(contribute! % {}) answers)))
        vocab-overlay (atom nil)
        ref-ctx {:file? (fn [rel]
                          (fs/regular-file? (:abs (authoring/safe-project-path root rel {:must-exist? false}))))
                 :members (fn [pattern] (props/members (str pattern) (sdk-files/repo-file-list root)))
                 :generated-paths (fn [] (map :path (:recipes (read-all-propositions root cache-opts))))
                 :load-vocab-db (fn [prefixes]
                                  (let [vs (or @vocab-overlay
                                               (let [s (session/open {:root root})]
                                                 (reset! vocab-overlay s)
                                                 s))]
                                    (doseq [p prefixes]
                                      (session/ensure-vocab! vs p))
                                    (:db (session/snapshot vs))))
                 :anchor-state (fn [path locator]
                                 (:status (first (declared-anchors/states
                                                  host/host
                                                  [{:id "resolve-ref" :r "resolve-ref" :at {:file "resolve-ref" :line 0}
                                                    :a {:anchor {:path path :locator locator}} :b {:term "resolve-ref"}}]
                                                  {:read-now read-now :languages languages/default}))))}]
    (merge
     (let [ctx {:root root :current-db current-db :read-now read-now
                :ensure-writable! ensure-writable! :session-box session-box
                :repo-files #(sdk-files/repo-file-list root)}]
       (merge (sdk-graph/fns ctx) (sdk-rdf/fns ctx) (sdk-corpus/fns ctx) (sdk-scxml/fns ctx) (sdk-types/fns ctx)))
    {'sdk-catalog
     (fn []
       {:repl repl/help-entries
        :sdk sdk-catalog/entries})

     'list-files
     (fn
       ([] (sdk-files/repo-file-list root))
       ([pattern]
        (props/members (str pattern) (sdk-files/repo-file-list root))))

     'grep
     (fn
       ([pattern] (sdk-grep/grep-project root pattern {}))
       ([pattern opts] (sdk-grep/grep-project root pattern (or opts {}))))

     'read-file
     (fn [rel-path]
       (let [{:keys [abs rel kind]} (authoring/safe-project-path root rel-path {:must-exist? true})
             content (slurp (str abs))
             lines (str/split-lines content)]
         {:path rel
          :kind kind
          :content content
          :line-count (if (empty? content) 0 (count lines))}))

     'anchors anchors-fn

     'projection-rules
     (fn [proj-name]
       (projection/projection-rules (current-db) (str proj-name)))

     'projection-report
     (fn
       ([] (projection-report-fn nil))
       ([proj-name] (projection-report-fn proj-name)))

     'write-projection!
     (fn
       ([rel-path fields] (write-projection-fn rel-path fields {}))
       ([rel-path fields opts] (write-projection-fn rel-path fields (or opts {}))))

     'fields-remove!
     (fn
       ([rel-path remove-keys]
        (let [ks (if (coll? remove-keys) remove-keys [remove-keys])]
          (write-projection-fn rel-path {} {:remove ks})))
       ([rel-path remove-keys opts]
        (let [ks (if (coll? remove-keys) remove-keys [remove-keys])]
          (write-projection-fn rel-path {} (assoc (or opts {}) :remove ks)))))

     'pkg-new!
     (fn [opts]
       (ensure-writable! "pkg-new!")
       (ops-pkg/create-package! root (or opts {})))

     'preview
     (fn
       ([] (let [{:keys [recipes propositions paths]} (read-all-propositions root)
                 ask-ctx {:propositions propositions :paths paths :read-now read-now}]
             (generate/preview host/host recipes ask-ctx {})))
       ([paths-arg]
        (let [{:keys [recipes propositions paths]} (read-all-propositions root)
              req (if (string? paths-arg) [paths-arg] (vec paths-arg))
              ask-ctx {:propositions propositions :paths paths :read-now read-now}]
          (generate/preview host/host recipes ask-ctx {:paths req}))))

     'view-data
     (fn [x]
       (with-certainty (views/view-data (current-db) x {:exists? file-exists?})
         (support/certainty (second (support-input)))))

     'certainty
     (fn
       ([] (support/certainty (second (support-input))))
       ([node] (support/certainty (second (support-input)) node)))

     'consequences
     (fn
       ([] (apply support/consequences (support-input)))
       ([node] (let [[ps rows] (support-input)] (support/consequences ps rows node))))

     'reanchor!
     (fn [opts]
       (ensure-writable! "reanchor!")
       (let [{:keys [to form replaces]} (support/reanchor-form (first (support-input)) opts)
             by (author/resolve-author (:by opts) (into {} (System/getenv)) (str root) "kimun-sdk")]
         (assoc (writer/add-declaration! root @session-box reload-fn to form {:by by :reason (:reason opts) :replaces replaces})
                :replaces replaces)))

     'correct!
     (fn
       ([prop-id reason] (correct! prop-id reason {}))
       ([prop-id reason opts] (correct! prop-id reason (or opts {}))))

     'pkg-check
     (fn
       ([] (pkg-resolver/check-project root {}))
       ([opts] (pkg-resolver/check-project root (or opts {}))))

     'decompose-doc decompose-fn

     'recompose-doc
     (fn [kind blocks]
       (authoring/recompose-document kind blocks))

     'write-file!
     (fn
       ([rel-path content] (write-file! rel-path content nil))
       ([rel-path content opts] (write-file! rel-path content opts)))

     'save-blocks!
     (fn
       ([rel-path blocks] (save-blocks! rel-path blocks nil))
       ([rel-path blocks opts] (save-blocks! rel-path blocks opts)))

     'edit-file!
     (fn
       ([rel-path edits] (edit-file! rel-path edits nil))
       ([rel-path edits opts] (edit-file! rel-path edits opts)))

     'author-structural-edit!
     (fn [rel-path op opts]
       (let [doc (decompose-fn rel-path)
             blocks (:blocks doc)
             edited (case op
                      :move (authoring/move-block blocks (:from-idx opts) (:to-idx opts))
                      :wrap (authoring/wrap-block blocks (:idx opts) opts)
                      :unwrap (authoring/unwrap-block blocks (:idx opts) opts)
                      :extract (authoring/extract-block blocks (:idx opts) opts)
                      (err/raise :author/invalid-op (str "unknown structural op: " (pr-str op)) {:op op}))]
         (save! "author-structural-edit!" rel-path {:blocks edited}
                {:expected-hash (or (:expected-hash opts) (:content-hash doc))
                 :base (:base opts)})))

     'propagation-plan
     (fn
       ([edited-path] (let [[ps rows] (support-input)]
                        (propagate/propagation-plan ps nil rows edited-path)))
       ([edited-path before-rows] (let [[ps rows] (support-input)]
                                    (propagate/propagation-plan ps before-rows rows edited-path))))

     'reversibility
     (fn [preview-entry]
       (generate/reversibility preview-entry))

     'writeback-plan
     (fn [preview-entry edited-blocks]
       (generate/writeback-plan read-now preview-entry edited-blocks))

     'diagram-amend-form
     (fn [prop action args]
       (case action
         :redirect (amend/redirect-form prop args (:reason args))
         :retype (amend/retype-form prop (:relation args) (:reason args) args)
         :rename (amend/rename-form prop args (:reason args))
         (err/raise :amend/unknown-action (str "unknown amend action: " (pr-str action)) {:action action})))

     'declare-add!
     (fn
       ([to-file form]
        (ensure-writable! "declare-add!")
        (writer/add-declaration! root @session-box reload-fn to-file form {}))
       ([to-file form opts]
        (ensure-writable! "declare-add!")
        (writer/add-declaration! root @session-box reload-fn to-file form (or opts {}))))

     'assert!
     (fn
       ([prop] (assert-impl! prop {}))
       ([prop opts] (assert-impl! prop (or opts {})))
       ([r a b] (assert-impl! {:r r :a a :b b} {}))
       ([r a b opts] (assert-impl! {:r r :a a :b b} (or opts {}))))

     'retract!
     (fn
       ([prop-id] (retract-impl! prop-id {}))
       ([prop-id opts] (retract-impl! prop-id (or opts {}))))

     'generate!
     (fn
       ([] (run-generate! false))
       ([{:keys [check]}] (run-generate! check)))

     'save-many!
     (fn
       ([entries]
        (ensure-writable! "save-many!")
        (writer/guarded-save-many! @session-box reload-fn root entries {}))
       ([entries opts]
        (ensure-writable! "save-many!")
        (writer/guarded-save-many! @session-box reload-fn root entries (or opts {}))))

     'ref
     (fn [x]
       (if (string? x) (ref/parse x) (ref/render x)))

     'resolve-ref
     (fn [x]
       (reference/resolve-reference (current-db) ref-ctx x))

     'hooks
     (fn []
       (mapv (fn [{:keys [name doc spec by context at]}]
               (merge {:name name :doc doc :by by :context context :at at}
                      (select-keys spec [:on :when :effect :scope :class :projection])))
             (db/hooks (current-db))))

     'policy-for
     (fn [target]
       (let [arg (cond
                   (map? target) target
                   (symbol? target) {:a target}
                   :else {:a (str target)})
             resolved (hooks/policy-for (current-db) arg)]
         (cond-> (dissoc resolved :hook)
           (:hook resolved) (assoc :hook (:name (:hook resolved))))))

     'declaration-errors
     (fn []
       (vec (or (:declaration-errors @(:state @session-box)) [])))

     'run-hook
     (fn
       ([hook-name] (run-hook hook-name nil))
       ([hook-name subject] (run-hook hook-name subject)))

     'react react

     'proposals
     (fn [] (contributions/pending (read-events)))

     'accept-proposal
     (fn
       ([id] (accept-proposal id nil))
       ([id opts] (accept-proposal id (or opts {}))))

     'dismiss-proposal
     (fn
       ([id reason] (dismiss-proposal id reason nil))
       ([id reason opts] (dismiss-proposal id reason (or opts {}))))

     'replace-proposal
     (fn
       ([id replacement reason] (replace-proposal id replacement reason {}))
       ([id replacement reason opts] (replace-proposal id replacement reason (or opts {}))))

     'contribute!
     (fn
       ([c] (contribute! c {}))
       ([c opts] (contribute! c (or opts {}))))

     'contribution-log
     (fn
       ([] (read-events))
       ([{:keys [by]}] (if (some? by) (contributions/for-author (read-events) by) (read-events))))

     'ask-contributor! ask-contributor!

     'reload!
     (fn []
       (ensure-writable! "reload!")
       (if reload-fn
         (reload-fn)
         (do (activity/rebuild-mirror! root @session-box)
             (db/summary (current-db)))))

     'activities
     (fn
       ([] (activity/filter-activities root {}))
       ([opts] (activity/filter-activities root (or opts {}))))

     'activity
     (fn [id] (activity/activity root id))

     'delete-file!
     (fn
       ([path] (ensure-writable! "delete-file!")
        (if (activity/outside-project? root path {:external-roots external-roots})
          (activity/delete-file! root path {:actor "kimun" :session @session-box :external-roots external-roots :writer/after-activity-fn (writer/after-activity-fn @session-box root)})
          (writer/guarded-save-many! @session-box reload-fn root [{:path path :delete? true}] {:op :delete-file!})))
       ([path opts] (ensure-writable! "delete-file!")
        (if (activity/outside-project? root path {:external-roots (or (:external-roots opts) external-roots)})
          (activity/delete-file! root path (writer/funnel-opts @session-box root {:op :delete-file! :actor (:actor opts) :reason (:reason opts) :group (:group opts) :external-roots (:external-roots opts)}))
          (writer/guarded-save-many! @session-box reload-fn root [{:path path :delete? true}] (assoc (or opts {}) :op :delete-file!)))))

     'revert!
     (fn
       ([target] (ensure-writable! "revert!")
        (let [res (activity/revert! root target {:actor "kimun" :session @session-box :external-roots external-roots :writer/after-activity-fn (writer/after-activity-fn @session-box root)})
              paths (mapv :path (get-in res [:activity :entries]))]
          (when (seq paths) (writer/invoke-reload! reload-fn paths))
          (activity/rebuild-mirror! root @session-box)
          res))
       ([target opts] (ensure-writable! "revert!")
        (let [res (activity/revert! root target (writer/funnel-opts @session-box root {:op :revert :actor (:actor opts) :reason (:reason opts) :group (:group opts) :external-roots (:external-roots opts)}))
              paths (mapv :path (get-in res [:activity :entries]))]
          (when (seq paths) (writer/invoke-reload! reload-fn paths))
          (activity/rebuild-mirror! root @session-box)
          res)))})))
