(ns kimun.project-writer.sdk
  "SDK functions that write the project: documents, declarations, assertions, projections and reverts."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.action.interface.contributions :as contributions]
            [kimun.action.interface.hooks :as hooks]
            [kimun.base.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.extractor.interface :as extractor]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.projection.interface.write :as write-seen]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]
            [kimun.typed-document.interface :as typed-document]
            [kimun.typing.interface.typing :as typing]
            [kimun.vocabulary.interface.vocabulary :as grammar]
            [kimun.journal.interface.journal :as activity]
            [kimun.git.interface :as git]
            [kimun.text-edit.interface :as edit-ops]
            [kimun.project-files.interface.project-files :as sdk-files]))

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

(def ^:private catalog
  [{:name "decompose-doc"
    :signature "(decompose-doc path)"
    :category "authoring"
    :read-only true
    :doc "Decompose a Markdown, Clojure, or text file into ordered blocks with Kimun locators, AST outline, anchors, and types. The anchors are measured as certainty measures them: resolved now and compared with the commit of stores seen (else HEAD) in a git repository; a re-anchored row that differs from that commit carries :pending true."
    :example "(decompose-doc \"README.md\")"}
   {:name "write-file!"
    :signature "(write-file! path content) | (write-file! path content {:expected-hash h :base seen-text})"
    :category "authoring"
    :read-only false
    :doc "Atomically write content to a project-confined path (blocked in --read-only mode). With :expected-hash (the :content-hash of decompose-doc) and the file changed on disk: with :base (the :content that was read) the edit is merged by lines over the current file, keeping changes made elsewhere, and fails with authoring/conflict (data :conflicts, each {:base-from :base-to :ours :theirs}) without writing when both touched the same lines; without :base it fails with authoring/conflict without writing. A kimun/**/*.clj path is checked first: if the project's declarations would no longer read with the new content, the declare/* error propagates and nothing is written. Returns {:path :kind :bytes :line-count :merged :written true :document} (:merged true when a merge was written), :document being the decompose-doc of the written file (its :content-hash chains a second write)."
    :example "(write-file! \"notes/demo.md\" \"# Demo\\n\")"}
   {:name "edit-file!"
    :signature "(edit-file! path [{:old s :new s :replace-all? bool} ...] {:expected-hash h :actor a :reason r :group g})"
    :category "authoring"
    :read-only false
    :doc "Apply exact replacements to an existing file, atomically and through the provenance funnel (like write-file!: the answer carries :activity, and revert! undoes it). :expected-hash (the :content-hash of the read) is required; a mismatch fails with authoring/conflict and writes nothing. Every :old is matched against the same snapshot: exactly once (unless the edit carries :replace-all?), else edit/ambiguous; not found is edit/missing; overlapping spans are edit/overlap — always naming the edit index, and a failing edit writes nothing. When the exact match fails, fallbacks are tried in order, each still unique: :line-trimmed, :whitespace-normalized, :indentation-flexible, :typographic (quotes/dashes to ASCII); the answer's :matchers names the matcher each edit used. A fallback span with more than twice the lines of :old is refused (edit/span-too-large). Returns {:path :kind :bytes :line-count :written true :document :activity :matchers [...] :replacements n :diff}."
    :example "(edit-file! \"notes/demo.md\" [{:old \"Parrafo.\" :new \"Parrafo nuevo.\"}] {:expected-hash h})"}
   {:name "save-blocks!"
    :signature "(save-blocks! path blocks) | (save-blocks! path blocks {:expected-hash h :base seen-text})"
    :category "authoring"
    :read-only false
    :doc "Recompose and atomically save edited blocks to path, reloading Kernel DB if under kimun/. With :expected-hash and :base it merges or fails as write-file! does. A kimun/**/*.clj path is checked first: if the project's declarations would no longer read with the new content, the declare/* error propagates and nothing is written. Returns {:path :kind :bytes :line-count :merged :written true :document} (:merged true when a merge was written), :document being the decompose-doc of the written file (its :content-hash chains a second write)."
    :example "(save-blocks! \"notes/demo.md\" [{:content \"# Demo\"}])"}
   {:name "save-many!"
    :signature "(save-many! entries) | (save-many! entries {:actor actor})"
    :category "authoring"
    :read-only false
    :doc "Atomically save multiple [{:path p :content s}] or [{:path p :blocks b}] entries in one batch, running :before-write hooks on every file before writing and applying a single incremental reload."
    :example "(save-many! [{:path \"notes/a.md\" :content \"# A\\n\"} {:path \"notes/b.md\" :content \"# B\\n\"}])"}
   {:name "declare-add!"
    :signature "(declare-add! to-file form) | (declare-add! to-file form {:context ns-name :expected-hash h :by author :reason why})"
    :category "authoring"
    :read-only false
    :doc "Validate and atomically append a Clojure declaration form under kimun/*.clj, then reload the session; a missing to-file is created with an (ns ...) named after its path. With :expected-hash and to-file changed on disk, the form is appended to the file as it is now (other changes are kept) and the answer has :merged true; if the current file no longer reads, the declare/* error propagates and nothing is written. With :by (a non-blank string, the author) the form is written as ^{:by author :at <ISO instant now>} form, so its propositions are :how :declared :by author; with :reason (and :replaces, a proposition id) too, non-blank strings, the metadata also carries them, and so do its propositions as read; without :by no metadata is written. Returns :content-hash, the hash of to-file afterwards, to chain a second write."
    :example "(declare-add! \"kimun/types.clj\" '(type-of (at \"README.md\") Doc))"
    }
   {:name "assert!"
    :signature "(assert! {:r r :a a :b b} {:by author :actor author :reason why :group g :context ctx|:to file}) | (assert! r a b [opts])"
    :category "authoring"
    :read-only false
    :doc "Persist a proposition asserted in the session: validate {:r :a :b} (a declared relation; symbols are terms) and declare (r a b) in the declaration file of the proposition's context (kimun/<context path>.clj, created with (ns ctx \"…\") when missing; :context or :to override), signed ^{:by author :at now :reason …} through the K1 activity funnel (op :assert!). It survives reload! like any declaration; assert-prop, by contrast, is session-only scratch and reload! drops it. :by/:actor, :reason and :group pass to the activity; the answer is the declare-add! answer (:file :form :added :content-hash :activity) plus :persisted true, :id and :proposition."
    :example "(assert! {:r 'explica :a 'guia.intro :b 'demo.core} {:by \"jp\" :reason \"reviewed\"})"}
   {:name "assert-all!"
    :signature "(assert-all! [{:r r :a a :b b :context ctx :reason why :replaces id} ...] {:by author :actor author :reason why :group g})"
    :category "authoring"
    :read-only false
    :doc "Persist several propositions as assert! does, with one write (one activity, one reload) per declaration file instead of one per proposition. Each proposition may carry its own :context (or :to), :reason and :replaces; the options give the author, the group and the default reason. Nothing is written to a file whose forms do not all evaluate. Answers {:persisted true :ids [...] :files [...] :activities [...] :propositions [...]}: the propositions that were new, as the graph has them."
    :example "(assert-all! [{:r 'explica :a 'guia.intro :b 'demo.core} {:r 'explica :a 'guia.uso :b 'demo.cli}] {:by \"jp\" :reason \"reviewed\"})"}
   {:name "delete-file!"
    :signature "(delete-file! path) | (delete-file! path {:actor a :reason r :group g})"
    :category "authoring"
    :read-only false
    :doc "Delete a project file (or a file under a declared external root) through the provenance funnel: the deletion is an activity and can be reverted. Returns {:activity act} merged like other writes."
    :example "(delete-file! \"notes/old.md\")"}
   {:name "revert!"
    :signature "(revert! id) | (revert! [id...]) | (revert! {:group g}) | (revert! target {:actor a :reason r})"
    :category "authoring"
    :read-only false
    :doc "Revert an activity, a list of activities, or a whole :group (LIFO). Every entry is validated first (current state must equal the recorded :after); a mismatch raises :write/conflict with a unified diff per file and writes nothing. Reverting an already-reverted activity writes nothing and answers {:status :already-reverted :already-reverted [ids]}. The revert is itself an activity with :reverts."
    :example "(revert! {:group \"import\"})"}
   {:name "reanchor!"
    :signature "(reanchor! {:node ref :at \"at:...\" :reason s :to file :old \"at:...\" :by author})"
    :category "support"
    :read-only false
    :doc "Review a node: declare (as declare-add!) a new proposition joining it to the new anchor :at with the relation of its old anchor relation (the first standing proposition, by :id, joining the node to an anchor, or to the anchor :old when given; same side), written as ^{:by author :at <now> :reason s :replaces <old id>} form. The old declaration stays written; a proposition another one :replaces no longer supports anything, so certainty counts the new anchor instead. :to defaults to the file that declares the old proposition; :by to KIMUN_AUTHOR, git user.name or \"kimun-sdk\". Fails with support/no-reason (missing or blank :reason), support/bad-anchor, support/no-anchor (the node has no anchor relation), support/bad-node or support/unsupported-node. Returns the declare-add! answer plus :replaces (the id of the old proposition)."
    :example "(reanchor! {:node \"Decision\" :at \"at:docs/a.md#[[\\\"Doc\\\"] {:type :paragraph :n 1}]\" :reason \"the paragraph moved\"})"}
   {:name "projection-rules"
    :signature "(projection-rules name)"
    :category "models"
    :read-only true
    :doc "Inspect the fields, SHACL facets, target class, and template rules derived from `(def-projection name ...)`."
    :example "(projection-rules \"TaskDoc\")"}
   {:name "projection-report"
    :signature "(projection-report) | (projection-report name)"
    :category "models"
    :read-only true
    :doc "Report ingested projection files, unreadable documents, SHACL shape violations, and round-trip loss summaries."
    :example "(projection-report)"}
   {:name "write-projection!"
    :signature "(write-projection! path fields) | (write-projection! path fields {:expected-hash h :base text :projection name})"
    :category "models"
    :read-only false
    :doc "Validate, merge with existing document fields, render deterministically, check :before-write hooks and optimistic lock/3-way merge, write `path`, and reload the live session."
    :example "(write-projection! \"notes/a.md\" {:status \"active\"})"}
   {:name "author-structural-edit!"
    :signature "(author-structural-edit! rel-path op opts)"
    :category "authoring"
    :read-only false
    :doc "Apply a structural block operation (:move, :wrap, :unwrap, :extract) on `rel-path` respecting `:expected-hash` / `:base`, before-write hooks, and atomic save."
    :example "(author-structural-edit! \"docs/a.md\" :move {:from-idx 1 :to-idx 0 :expected-hash h})"}])

(defn- fns
  "The functions of the `authoring` group over the session context."
  [{:keys [root session-box allow-writes? reload-fn cache-opts external-roots]}]
  (let [reload-fn (activity/mirrored-reload root session-box reload-fn)
        ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        support-input #(project/support-input root cache-opts)
        author-of (fn [by] (git/sdk-author root by))
        target-context (fn [to] (writer/target-context root read-now to))
        decompose-fn (fn [rel-path]
                       (let [db (current-db)
                             norm (authoring/normalize-rel-path rel-path)
                             ;; The reader shows the anchors as Sostén measures them; skip scanning when db holds no anchor on norm.
                             ancs (if (has-anchor-on? db norm)
                                    (let [ps (:propositions (project/read-all-propositions root cache-opts))]
                                      (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path])))
                                               (project/mark-replaced ps (project/support-rows root read-now ps))))
                                    [])
                             t-res (:results (typing/validate host/host db {:read-now read-now}))]
                         (authoring/decompose-document host/host root db ancs t-res norm)))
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
                               (typed-document/ingest-project db (sdk-files/repo-file-list root) read-now {:roundtrip? true})))
                  base-rep (or cached-rep
                               (when computed (dissoc computed :ops :docs))
                               {:files 0 :read 0 :findings [] :per-projection []})
                  all-rts (or cached-rts
                              (when computed (mapv :roundtrip (:docs computed)))
                              [])
                  shape-res (when (and (seq projs) (fs/exists? (semantic/python-path)))
                              (shacl/validate-shapes
                               host/host db (semantic/engine)
                               {:read-now read-now
                                :shape (when target (get-in target [:spec :shape]))
                                :grammar-db (grammar/grammar-db)}))
                  violations (vec (or (:results shape-res) []))]
              (if target
                (let [pn (:name target)
                      linked (set (typed-document/linked-files db (sdk-files/repo-file-list root) target))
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
                         (or (typed-document/find-projection-for-path db (sdk-files/repo-file-list root) norm)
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
                             (->> (extractor/extract-raw (get-in proj [:spec :template]) base-src)
                                  (remove (fn [[_ v]] (or (nil? v) (= "" v))))
                                  (into {}))
                             {})
                  base-cleaned (reduce dissoc base-raw remove-keys)
                  merged (reduce-kv (fn [m k v]
                                      (if (nil? v) (dissoc m k) (assoc m k v)))
                                    base-cleaned
                                    patch)
                  new-text (typed-document/render db (:name proj) merged)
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
        ;; assert! (K5): a session assertion persisted as a declaration. Unlike
        ;; assert-prop (session only, dropped by reload!), assert! writes the
        ;; (r a b) form into the declaration file of the proposition's context
        ;; through writer/add-declaration! (the K1 activity funnel), so it survives
        ;; reload!, is versioned by git and can be reverted with revert!.
        ;; retract! removes that form again (ops.declare/remove-form!).
        target-of (fn [db checked opts]
                    (or (:to opts)
                        (let [ctx (or (:context opts) (get-in db [:relations (:r checked) :context]))]
                          (when-not (and ctx (seq (str ctx)) (not (str/starts-with? (str ctx) "vocab.")))
                            (err/raise :persist/no-context
                                       (str "assert! cannot tell where to declare " (pr-str (:r checked))
                                            ": its relation has no context; give {:context ctx} or {:to \"kimun/….clj\"}")
                                       {:r (:r checked)}))
                          (or (first (filter #(= (str ctx) (writer/file-context % (read-now %))) (sdk-files/kimun-files root)))
                              (str "kimun/" (-> (str ctx) (str/replace "." "/") (str/replace "-" "_")) ".clj")))))
        assert-impl! (fn [prop-map opts]
                       (ensure-writable! "assert!")
                       (let [db (current-db)
                             checked (contributions/check-proposition db prop-map)
                             by (author-of (or (:by opts) (:actor opts)))
                             to (target-of db checked opts)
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
        ;; assert-all!: the same as assert!, for several propositions, with one write (one
        ;; activity, one reload) per declaration file instead of one per proposition. Each
        ;; proposition may carry its own :context, :to, :reason and :replaces; `opts` gives the rest.
        assert-all-impl! (fn [prop-maps opts]
                           (ensure-writable! "assert-all!")
                           (let [db (current-db)
                                 by (author-of (or (:by opts) (:actor opts)))
                                 placed (vec (for [m prop-maps]
                                               (let [o (merge opts (select-keys m [:context :to :reason :replaces]))
                                                     checked (contributions/check-proposition db (select-keys m [:r :a :b]))
                                                     to (target-of db checked o)
                                                     tctx (target-context to)
                                                     p (assoc checked :context tctx)]
                                                 {:to to :tctx tctx :p p
                                                  :rctx (get-in db [:relations (:r checked) :context])
                                                  :context (:context o) :reason (:reason o) :replaces (:replaces o)})))
                                 writes (vec (for [[to ps] (group-by :to placed)]
                                               (let [tctx (:tctx (first ps))
                                                     needs (vec (distinct (for [{:keys [rctx]} ps :when (and rctx (not= rctx tctx))] rctx)))]
                                                 (writer/add-declaration! root @session-box reload-fn to
                                                                          (mapv (fn [{:keys [p reason replaces]}]
                                                                                  {:form (hooks/proposal-form p) :reason reason :replaces replaces})
                                                                                ps)
                                                                          (cond-> {:by by :group (:group opts) :reason (:reason opts) :op :assert!
                                                                                   :ns-docstring (str "Propositions asserted from a session with assert! in context " tctx ".")}
                                                                            (seq needs) (assoc :require-context needs)
                                                                            (:context (first ps)) (assoc :context (str (:context (first ps)))))))))
                                 added (vec (mapcat :propositions writes))]
                             {:persisted true :ids (mapv :id added)
                              :files (mapv :file writes) :activities (vec (keep :activity writes))
                              :propositions added}))]
      {'write-file!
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

       'decompose-doc decompose-fn

       'save-many!
       (fn
         ([entries]
          (ensure-writable! "save-many!")
          (writer/guarded-save-many! @session-box reload-fn root entries {}))
         ([entries opts]
          (ensure-writable! "save-many!")
          (writer/guarded-save-many! @session-box reload-fn root entries (or opts {}))))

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

       'assert-all!
       (fn
         ([props] (assert-all-impl! props {}))
         ([props opts] (assert-all-impl! props (or opts {}))))

       'reanchor!
       (fn [opts]
         (ensure-writable! "reanchor!")
         (let [{:keys [to form replaces]} (support/reanchor-form (first (support-input)) opts)
               by (git/resolve-author (:by opts) (host/env-map) (str root) "kimun-sdk")]
           (assoc (writer/add-declaration! root @session-box reload-fn to form {:by by :reason (:reason opts) :replaces replaces})
                  :replaces replaces)))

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
            res)))

       'projection-rules
       (fn [proj-name]
         (typed-document/projection-rules (current-db) (str proj-name)))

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
            (write-projection-fn rel-path {} (assoc (or opts {}) :remove ks)))))}))

(def group
  "The `authoring` functions of the SDK: `{:name :catalog :fns}`."
  {:name "authoring"
   :catalog catalog
   :fns fns})
