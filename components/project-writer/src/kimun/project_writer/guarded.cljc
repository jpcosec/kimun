(ns kimun.project-writer.guarded
  "Writing project files under their hooks: every save runs the `:before-write` hooks of
   the session as its guard, goes through the activity funnel and fires `:after-activity`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.action.interface.hooks :as hooks]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.languages.interface.languages :as languages]
            [kimun.host.interface :as host]
            [kimun.action.interface.executor :as exec]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.session.interface.session :as session]
            [kimun.vocabulary.interface.vocabulary :as grammar]
            [kimun.journal.interface.journal :as activity]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn session-executor
  "The `kimun.action.executor/Executor` of `session`: runs a hook's `:run`
   function, evaluated by the session's isolated sci when its `def-hook` was
   read (`kimun.session.session/hook-fn`), on the ctx it is given (binding
   `*shape-violations-fn*` when supplied). Raises `:action/no-code` when the
   session holds no code for the hook."
  ([session] (session-executor session nil))
  ([session shape-fn]
   (reify exec/Executor
     (execute [_ hook ctx]
       (let [f (session/hook-fn session (:name hook))]
         (when-not (fn? f)
           (err/raise :action/no-code (str "no code loaded for hook `" (:name hook) "`") {:hook (:name hook)}))
         (session/with-shape-violations-fn shape-fn (fn [] (f ctx))))))))

(defn- anchor-fingerprint
  "`(fn [anchor-node] hash-or-nil)` over `read-now`: the hash anchoring gives
   now of the part an `(at ...)` node names (`kimun.anchoring.declared/states`),
   nil when it does not resolve. The fingerprint of what an `:observe` hook
   observes."
  [read-now]
  (fn [node]
    (let [row (first (declared-anchors/states
                      host/host
                      [{:id "observe" :r "observe" :at {:file "observe" :line 0}
                        :a node :b {:term "observe"}}]
                      {:read-now read-now :languages languages/default}))]
      (when (#{:resolved :anchored} (:status row))
        (:hash row)))))

(defn- hook-shape-violations
  "Validates SHACL `shape-name` against the live `session` overlaid with the
   pending `:subject`/`:text` of a `:before-write` event `hctx`."
  [root session]
  (let [read-base (sdk-files/project-reader root)]
    (fn [hctx shape-name]
      (let [raw-subj (:subject hctx)
            subj (when (string? raw-subj) (authoring/normalize-rel-path raw-subj))
            txt (:text hctx)
            overlaid (fn [rel]
                       (if (and subj (= rel subj) (string? txt))
                         txt
                         (read-base rel)))
            target-db (if (and subj
                               (str/starts-with? subj "kimun/")
                               (str/ends-with? subj ".clj")
                               (string? txt))
                        (let [base-srcs (remove #(= subj (:file %)) (sdk-files/project-sources root))
                              srcs (vec (sort-by :file (conj base-srcs {:file subj :text txt})))
                              s (session/open {:root (str root) :sources srcs})]
                          (try (:db (session/snapshot s))
                               (finally (session/close! s))))
                        (:db (session/snapshot session)))]
        (:results (shacl/validate-shapes
                   host/host
                   target-db
                   (semantic/engine)
                   {:shape (when shape-name (str shape-name))
                    :read-now overlaid
                    :paths (cond-> (sdk-files/repo-file-list root) subj (conj subj))
                    :grammar-db (grammar/grammar-db)}))))))

(defn hook-opts
  "The options `kimun.action.hooks/run!` gets from the SDK over `session`
   and the project at `root`: its executor (with `shape-violations`), the host
   and the fingerprint of an observed anchor."
  [session root]
  {:execute (session-executor session (hook-shape-violations root session))
   :query-fn (session/query-fn session)
   :host host/host
   :fingerprint (anchor-fingerprint (sdk-files/project-reader root))})

(defn invoke-reload!
  "Invokes `reload-fn` passing `paths` when it accepts 1-arity, falling back to
   0-arity `(reload-fn)` for legacy callers."
  [reload-fn paths]
  (when reload-fn
    (try
      (reload-fn paths)
      (catch clojure.lang.ArityException _
        (reload-fn)))))

(defn after-activity-fn
  "The `:after-activity` hook firing of the funnel over `session` at `root`:
   runs the session's `:after-activity` hooks (subject = the activity id)
   through `hook-opts` and transacts what they calculated/observed/proposed."
  [session root]
  (when session
    (fn [act]
      (let [db (:db (session/snapshot session))
            results (mapv (fn [hook]
                            (hooks/run! db hook {:type :after-activity :subject (:id act)}
                                        (hook-opts session root)))
                          (hooks/select db :after-activity))]
        (when-let [ops (seq (hooks/session-ops results))]
          (session/transact! session ops))
        results))))

(defn funnel-opts
  "The `record-write!` opts of a guarded save: provenance meta plus the
   session (prov mirror), its `:after-activity` firing and external roots."
  [session root meta]
  (cond-> {:op (or (:op meta) :write)
           :session session
           :after-activity-fn (after-activity-fn session root)}
    (:actor meta) (assoc :actor (:actor meta))
    (:reason meta) (assoc :reason (:reason meta))
    (:group meta) (assoc :group (:group meta))
    (:external-roots meta) (assoc :external-roots (:external-roots meta))))

(defn- content-of-entry
  "The text an external-roots funnel entry of the project at `root` writes: its
   `:content`, or its `:blocks` recomposed (`authoring/blocks-text`)."
  [root entry]
  (cond
    (string? (:content entry)) (:content entry)
    (bytes? (:content entry)) (:content entry)
    (sequential? (:blocks entry)) (let [rel (str (:path entry))]
                                    (authoring/blocks-text (fs/path root rel) rel (authoring/classify-kind rel) (:blocks entry)))
    :else (err/raise :author/invalid-body "save requires string :content or sequential :blocks" {:path (str (:path entry))})))

(defn- check-external!
  "Raises as `authoring/read-text` when the external file `path` cannot be edited."
  [root path external-roots]
  (let [{:keys [abs]} (activity/resolve-entry root {:path path} {:external-roots external-roots})]
    (when (fs/regular-file? abs)
      (authoring/read-text abs path))))

(defn guarded-save!
  "`kimun.document-editor.core/save-document!` of `body` to `rel` with the
   `:before-write` hooks of `session` as its `:guard` (after the declarations
   check; a rejection raises `:action/rejected` and nothing is written), then
   `reload-fn` (when given), then what those hooks calculated, observed or
   proposed added to the session. The write itself goes through the activity
   funnel (`kimun.journal.core/record-write!`): the answer gains `:activity`,
   and a path outside the root goes through the funnel onto a declared
   external root (`:write/outside-roots` otherwise, nothing written)."
  ([session reload-fn root rel body] (guarded-save! session reload-fn root rel body {}))
  ([session reload-fn root rel body meta]
   (if (activity/outside-project? root rel {:external-roots (:external-roots meta)})
     (let [_ (check-external! root rel (:external-roots meta))
           content (content-of-entry root (assoc body :path rel))
           res (activity/record-write! root [{:path rel :content content :expected-hash (:expected-hash body)}]
                                         (funnel-opts session root meta))]
       {:path (get-in res [:activity :entries 0 :path] (str rel))
        :kind (authoring/classify-kind (str rel))
        :bytes (count (.getBytes (str content) "UTF-8"))
        :line-count (count (str/split-lines (str content)))
        :merged false
        :activity (:activity res)})
     (let [sink (atom [])
           guard (fn [rel' text]
                   (let [db (:db (session/snapshot session))]
                     (when (seq (hooks/select db :before-write))
                       (swap! sink into (hooks/guard-write! db rel' text (hook-opts session root))))))
           res (activity/record-write!
                root [{:path rel}]
                (assoc (funnel-opts session root meta)
                       :write-fn (fn [prepared]
                                   (let [r (authoring/save-document! root rel (cond-> (assoc body :locked-sources (delay (sdk-files/locked-sources root)))
                                                                               session (assoc :guard guard)))]
                                     ;; a file written through a link has its own name too
                                     (invoke-reload! reload-fn (vec (distinct (cons (:path r) (map :path prepared)))))
                                     (when-let [ops (seq (hooks/session-ops @sink))]
                                       (session/transact! session ops))
                                     r))))]
       res))))

(defn guarded-save-many!
  "Atomically saves multiple document `entries` through `authoring/save-documents!`,
   running `:before-write` hooks on every pending file before any disk mutation,
   then reloading, transacting hook session ops, and recording the activity
   through the funnel (which also mirrors it as `prov:Activity`)."
  [session reload-fn root entries {:keys [actor reason group op timeout-ms lock-path external-roots]}]
  (let [meta {:op (or op :save-many!) :actor actor :reason reason :group group :external-roots external-roots}]
    (if (some #(activity/outside-project? root (:path %) {:external-roots external-roots :delete? (:delete? %)})
              entries)
      (let [res (activity/record-write!
                 root (mapv (fn [e]
                              (cond-> {:path (:path e) :expected-hash (:expected-hash e)}
                                (:delete? e) (assoc :delete? true)
                                (not (:delete? e)) (assoc :content (content-of-entry root e))))
                            entries)
                 (funnel-opts session root meta))]
        (assoc res :ok true :files (mapv (fn [e] {:path (str (:path e))}) entries)))
      (let [sink (atom [])
            guard (when session
                    (fn [rel' text]
                      (let [db (:db (session/snapshot session))]
                        (when (seq (hooks/select db :before-write))
                          (try (swap! sink into (hooks/guard-write! db rel' text (hook-opts session root)))
                               (catch clojure.lang.ExceptionInfo e
                                 (throw (ex-info (ex-message e) (assoc (ex-data e) :path rel') e))))))))
            res (activity/record-write!
                 root (mapv #(select-keys % [:path :delete?]) entries)
                 (assoc (funnel-opts session root meta)
                        :timeout-ms timeout-ms
                        :lock-path lock-path
                        :write-fn (fn [prepared]
                                    (let [r (authoring/save-documents! root entries (cond-> {:locked-sources (delay (sdk-files/locked-sources root))}
                                                                                      guard (assoc :guard guard)
                                                                                      timeout-ms (assoc :timeout-ms timeout-ms)
                                                                                      lock-path (assoc :lock-path lock-path)))]
                                      ;; a file written through a link has its own name too
                                      (invoke-reload! reload-fn (vec (distinct (map :path (concat (:files r) prepared)))))
                                      (when (and session (seq @sink))
                                        (when-let [ops (seq (hooks/session-ops @sink))]
                                          (session/transact! session ops)))
                                      r))))]
        res))))
