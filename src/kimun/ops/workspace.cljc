(ns kimun.ops.workspace
  "The warm workspace of one project root: stat signatures of its files (Merkle
   trees over `[mtime len]`, so a change is seen without hashing contents), the
   declaration dependency graph, and the live sessions keyed by backend and flags,
   kept in sync with the files through `kimun.ops.plugins/apply-incremental-files!`
   or a reload when declarations change. State lives in a caller-owned atom
   (`{:sessions :decl-graph :decl-graph-stats :declare-read-cache :eval-cache
   :reading-mem-cache}`); the CLI resident is its first face."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.base.canon :as canon]
            [kimun.kernel.base.merkle :as merkle]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.default :as host]
            [kimun.lib.declare.declare :as declare]
            [kimun.lib.pkg.resolver :as pkg-resolver]
            [kimun.lib.rdf.sparql :as rdf-sparql]
            [kimun.lib.session.session :as session]
            [kimun.ops.plugins :as core-plugins])
  (:import [java.io File]))

(def ^:private ignored-dir-names
  "Directory names skipped during fast filesystem stat signature scans."
  #{".git" ".kimun" ".sldb" ".venv" "__pycache__" "node_modules" "target"})

(defn- locked-decl-stats!
  "Records mtime/len stats for `kimun.lock.edn` and resolved locked `.clj` entries into transient `acc!`."
  [root acc!]
  (let [lock-file (File. (str root) "kimun.lock.edn")]
    (when (.isFile lock-file)
      (vswap! acc! assoc! "kimun.lock.edn" [(.lastModified lock-file) (.length lock-file)])
      (doseq [{:keys [abs rel]} (pkg-resolver/locked-clj-entries root)
              :let [f (File. (str abs))]
              :when (.isFile f)]
        (vswap! acc! assoc! rel [(.lastModified f) (.length f)])))))

(defn- decl-dir-stats
  "Fast pure-Java stat walk of `kimun/**/*.clj` plus `kimun.lock.edn` locked
   entries under `root`, returning `{rel-path [mtime len]}`."
  [root]
  (let [kimun-dir (File. (str root) "kimun")
        acc (volatile! (transient {}))]
    (when (.isDirectory kimun-dir)
      (letfn [(walk-decl [^File dir ^String prefix]
                (when-let [children (.listFiles dir)]
                  (doseq [^File f children
                          :let [nm (.getName f)
                                rel (str prefix "/" nm)]]
                    (cond
                      (.isDirectory f) (walk-decl f rel)
                      (and (.isFile f) (str/ends-with? nm ".clj"))
                      (vswap! acc assoc! rel [(.lastModified f) (.length f)])))))]
        (walk-decl kimun-dir "kimun")))
    (locked-decl-stats! root acc)
    (persistent! @acc)))

(defn file-stat
  "Returns `[mtime len]` for relative path `rel` under `root`."
  [root rel]
  (let [f (File. (str root) (str rel))]
    [(.lastModified f) (.length f)]))

(defn ensure-decl-graph!
  "Returns an up-to-date declaration dependency graph for `root` from
   `state-atom`, rebuilding or patching only when `kimun/**/*.clj` stats changed."
  [root state-atom]
  (let [cur-stats (decl-dir-stats root)
        {:keys [decl-graph decl-graph-stats eval-cache]} @state-atom]
    (if (and decl-graph (= cur-stats decl-graph-stats))
      decl-graph
      (let [changed-files (when decl-graph
                            (into []
                                  (for [[rel st] cur-stats
                                        :when (not= st (get decl-graph-stats rel))]
                                    rel)))
            deleted-files (when decl-graph
                            (into []
                                  (remove #(contains? cur-stats %))
                                  (keys decl-graph-stats)))
            g (if (and decl-graph (empty? deleted-files) (<= (count changed-files) 2))
                (try
                  (reduce (fn [g-acc rel]
                            (:graph (declare/validate-file-in-graph
                                     host/host g-acc rel (slurp (str (fs/path root rel)))
                                     {:eval-cache eval-cache})))
                          decl-graph
                          (sort changed-files))
                  (catch Throwable _
                    (let [srcs (core-plugins/project-sources root)]
                      (declare/build-decl-graph host/host srcs {:eval-cache eval-cache}))))
                (let [srcs (core-plugins/project-sources root)]
                  (declare/build-decl-graph host/host srcs {:eval-cache eval-cache})))]
        (swap! state-atom assoc :decl-graph g :decl-graph-stats cur-stats)
        g))))

(defn- tree-over
  "The Merkle tree of `stats` (`{rel [mtime len]}`). With `prev-stats` and
   `prev-tree` from the previous signature: the same tree when nothing changed, else
   one where every unchanged leaf keeps its hash and only changed leaves are
   digested (the result equals `merkle/build-tree` over `stats`)."
  [stats prev-stats prev-tree]
  (cond
    (and prev-tree (= stats prev-stats)) prev-tree
    prev-tree (let [old (:leaves prev-tree)]
                (merkle/build-tree host/host
                                   (persistent!
                                    (reduce-kv (fn [m k v]
                                                 (assoc! m k (if (= v (get prev-stats k))
                                                               (or (get old k) (canon/digest host/host v))
                                                               (canon/digest host/host v))))
                                               (transient {})
                                               stats))))
    :else (merkle/build-tree host/host stats)))

(defn stat-signature
  "Fast pure-Java filesystem stat walk under `root` returning
   `{:decl-stats {rel [mtime len]} :file-stats {rel [mtime len]} :decl-tree
   :file-tree}`, the trees Merkle over the stats. With the previous signature
   `prev`, unchanged trees and leaf hashes are reused: the walk is the cost, not
   hashing every file of the repo again (2026-12-09: 22 721 files took 2.5 s)."
  ([root] (stat-signature root nil))
  ([root prev]
   (let [root-file (File. (str root))
         decl-acc (volatile! (transient {}))
         file-acc (volatile! (transient {}))]
     (letfn [(walk-dir [^File dir ^String prefix]
               (when-let [children (.listFiles dir)]
                 (doseq [^File f children
                         :let [nm (.getName f)
                               rel (if (str/blank? prefix) nm (str prefix "/" nm))]]
                   (if (.isDirectory f)
                     (when-not (contains? ignored-dir-names nm)
                       (walk-dir f rel))
                     (when (.isFile f)
                       (let [st [(.lastModified f) (.length f)]]
                         (if (and (str/starts-with? rel "kimun/") (str/ends-with? rel ".clj"))
                           (vswap! decl-acc assoc! rel st)
                           (vswap! file-acc assoc! rel st))))))))]
       (walk-dir root-file ""))
     (locked-decl-stats! root decl-acc)
     (let [decl-stats (persistent! @decl-acc)
           file-stats (persistent! @file-acc)]
       {:decl-stats decl-stats
        :file-stats file-stats
        :decl-tree (tree-over decl-stats (:decl-stats prev) (:decl-tree prev))
        :file-tree (tree-over file-stats (:file-stats prev) (:file-tree prev))}))))

(defn current-signature!
  "`stat-signature` of `root` built over the last one kept in `state-atom`
   (`:last-stat-sig`), which it replaces: what the resident computes before and
   after every request."
  [root state-atom]
  (let [sig (stat-signature root (:last-stat-sig @state-atom))]
    (swap! state-atom assoc :last-stat-sig sig)
    sig))

(defn session-key
  "Resolves cache key for a session's backend and read-only/tolerant flags."
  [root opts]
  (let [kind (cond
               (:memory opts) :memory
               (or (:datalevin opts) (fs/directory? (fs/path root ".kimun" "datalevin"))) :datalevin
               :else :auto)]
    {:kind kind
     :read-only (boolean (:read-only opts))
     :no-reading (boolean (:no-reading opts))
     :tolerant (boolean (or (:tolerant opts) (:tolerant? opts)))}))

(defn- update-session-for-files!
  "Incrementally updates `session` when only non-declaration files changed, or
   reopens when declarations changed; projections are refreshed by
   `apply-incremental-files!`. Returns updated entry."
  [root state-atom sess-key entry stat-sig opts]
  (let [{:keys [eval-cache reading-mem-cache]} @state-atom
        old-sig (:stat-sig entry)
        session (:session entry)
        tol? (:tolerant sess-key)
        no-read? (:no-reading sess-key)
        same-files? (= (get-in old-sig [:file-tree :root]) (get-in stat-sig [:file-tree :root]))
        same-decls? (= (get-in old-sig [:decl-tree :root]) (get-in stat-sig [:decl-tree :root]))]
    (cond
      (and same-files? same-decls?)
      entry

      (or no-read? same-decls?)
      (if no-read?
        (let [updated (assoc entry :stat-sig stat-sig)]
          (swap! state-atom assoc-in [:sessions sess-key] updated)
          updated)
        (let [{:keys [changed-leaves deleted-leaves]}
              (if (and (:file-tree old-sig) (:file-tree stat-sig))
                (merkle/diff-trees (:file-tree old-sig) (:file-tree stat-sig))
                (let [old-files (:file-stats old-sig)
                      new-files (:file-stats stat-sig)]
                  {:deleted-leaves (into #{} (remove #(contains? new-files %)) (keys old-files))
                   :changed-leaves (into #{} (filter #(not= (get old-files %) (get new-files %))) (keys new-files))}))
              retract-set (into deleted-leaves changed-leaves)
              changed-vec (vec (sort changed-leaves))
              {:keys [work]} (core-plugins/apply-incremental-files!
                              root session retract-set changed-vec
                              {:readers-cache (:readers-cache entry)
                               :tol? tol?
                               :cache-opts {:eval-cache eval-cache :reading-mem-cache reading-mem-cache}})
              updated (assoc entry :stat-sig stat-sig :last-sync (assoc work :path :incremental))]
          (swap! state-atom assoc-in [:sessions sess-key] updated)
          updated))

      :else
      (do
        (session/close! session)
        (let [info (core-plugins/open-project-session root (assoc opts
                                                                  :eval-cache eval-cache
                                                                  :reading-mem-cache reading-mem-cache))
              fresh {:session (:session info)
                     :declaration-errors (:declaration-errors info)
                     :readers-cache (:readers-cache info)
                     :synced-files (:synced-files info)
                     :stat-sig stat-sig
                     :last-sync {:path :reopen :reason :declarations-changed}}]
          (swap! state-atom assoc-in [:sessions sess-key] fresh)
          fresh)))))

(defn sessions-status
  "One row per live session of `state-atom`: its key and how it was last brought up to
   date (`:last-sync`: `:path` `:incremental` with the work counts of
   `kimun.ops.plugins/apply-incremental-files!`, or `:reopen` with its `:reason`)."
  [state-atom]
  (vec (for [[k e] (:sessions @state-atom)]
         {:session k :last-sync (:last-sync e)})))

(defn ensure-session!
  "Returns cached `{:session :declaration-errors :readers-cache :synced-files :stat-sig}`
   entry for `sess-key`, updating incrementally when files changed or opening one via
   `eval-cache` and `reading-mem-cache`."
  [root state-atom sess-key stat-sig opts]
  (let [{:keys [eval-cache reading-mem-cache sessions]} @state-atom]
    (if-let [existing (get sessions sess-key)]
      (update-session-for-files! root state-atom sess-key existing stat-sig opts)
      (let [info (core-plugins/open-project-session root (assoc opts
                                                                :eval-cache eval-cache
                                                                :reading-mem-cache reading-mem-cache))
            fresh {:session (:session info)
                   :declaration-errors (:declaration-errors info)
                   :readers-cache (:readers-cache info)
                   :synced-files (:synced-files info)
                   :stat-sig stat-sig}]
        (swap! state-atom assoc-in [:sessions sess-key] fresh)
        fresh))))

(defn sync-after-command!
  "Reconciles `state-atom` and `entry` after an `eval` or plugin command runs,
   skipping redundant re-reading for non-declaration files already incrementally
   synced into `(:session entry)` by `reload-fn` during execution."
  [root state-atom sess-key entry stat-sig after-sig opts]
  (when (or (not= (get-in stat-sig [:file-tree :root]) (get-in after-sig [:file-tree :root]))
            (not= (get-in stat-sig [:decl-tree :root]) (get-in after-sig [:decl-tree :root])))
    (let [decl-changed? (not= (get-in stat-sig [:decl-tree :root]) (get-in after-sig [:decl-tree :root]))
          already-synced (or (some-> (:synced-files entry) deref) #{})
          old-files (:file-stats stat-sig)
          new-files (:file-stats after-sig)
          {:keys [changed-leaves deleted-leaves]} (merkle/diff-trees (:file-tree stat-sig) (:file-tree after-sig))
          deleted deleted-leaves
          remaining-changed (into #{} (remove already-synced) changed-leaves)]
      (swap! state-atom
             (fn [s]
               (cond-> (assoc s :declare-read-cache nil)
                 decl-changed? (assoc :decl-graph nil :decl-graph-stats nil))))
      (if (and (not decl-changed?) (empty? deleted) (empty? remaining-changed))
        (swap! state-atom assoc-in [:sessions sess-key :stat-sig] after-sig)
        (let [base-file-stats (merge old-files (select-keys new-files already-synced))
              effective-old (assoc stat-sig
                                   :file-stats base-file-stats
                                   :file-tree (merkle/build-tree host/host base-file-stats))]
          (update-session-for-files! root state-atom sess-key (assoc entry :stat-sig effective-old) after-sig opts))))))

(defn patch-declare-read-cache!
  "Updates `:declare-read-cache` in place for `rel` when `after-res` added only
   relations/propositions with no warnings and affected only `rel`; otherwise clears it."
  [state-atom rel new-st add-data after-res affected-files]
  (if-let [cached (:declare-read-cache @state-atom)]
    (let [old-env (:envelope cached)
          new-decls (:declarations add-data)
          can-patch? (and after-res
                          (empty? new-decls)
                          (= #{rel} affected-files)
                          (empty? (:warnings after-res))
                          (empty? (:warnings old-env)))]
      (if-not can-patch?
        (swap! state-atom assoc :declare-read-cache nil)
        (let [old-files (get-in old-env [:data :files])
              replaced? (atom false)
              files1 (mapv (fn [entry]
                             (if (= rel (:file entry))
                               (do (reset! replaced? true) after-res)
                               entry))
                           old-files)
              files2 (if @replaced?
                       files1
                       (vec (sort-by :file (conj files1 after-res))))
              new-summary (merge (get-in old-env [:data :summary])
                                 {:files (count files2)
                                  :relations (transduce (map (comp count :relations)) + files2)
                                  :propositions (transduce (map (comp count :propositions)) + files2)})
              new-env (-> old-env
                          (assoc-in [:data :files] files2)
                          (assoc-in [:data :summary] new-summary))
              new-stat-sig (assoc-in (:stat-sig cached) [:decl-stats rel] new-st)]
          (swap! state-atom assoc :declare-read-cache {:stat-sig new-stat-sig :envelope new-env}))))
    nil))

(defn reload-session!
  "Reloads open resident `session` from current disk `root` sources and syncs its `:stat-sig`."
  [root state-atom sess-key session eval-cache reading-mem-cache]
  (let [srcs (core-plugins/project-sources root)
        tol? (:tolerant sess-key)
        rdata (when-not (:no-reading sess-key)
                (core-plugins/reading-assert-ops root srcs nil tol?
                                                 {:eval-cache eval-cache
                                                  :reading-mem-cache reading-mem-cache}))]
    (session/reload! session {:sources srcs
                              :post-source-ops (:ops rdata)
                              :post-db-fn (when-not (:no-reading sess-key)
                                            (core-plugins/projection-post-db-fn root srcs {:reading-mem-cache reading-mem-cache}))
                              :tolerant? tol?})
    (swap! state-atom assoc-in [:sessions sess-key :stat-sig] (current-signature! root state-atom))))

(defn sync-sessions-after-add!
  "Updates open resident sessions after `declare add` succeeded on `rel-file`,
   using `after-res` and `new-st` directly without scanning or reading other `.clj` files."
  [root state-atom add-data after-res new-st affected-files]
  (let [rel (:file add-data)
        new-props (:propositions add-data)
        new-rels (:relations add-data)
        new-decls (:declarations add-data)
        {:keys [eval-cache reading-mem-cache sessions]} @state-atom
        prop-ops (mapv (fn [p]
                         (cond-> {:op :assert
                                  :r (:r p)
                                  :a (:a p)
                                  :b (:b p)
                                  :context (:context p)
                                  :at (:at p)
                                  :how (:how p)
                                  :by (:by p)}
                           (:reason p) (assoc :reason (:reason p))
                           (:replaces p) (assoc :replaces (:replaces p))
                           (some? (:probability p)) (assoc :probability (:probability p))))
                       new-props)
        rel-ops (when (and (seq sessions) (empty? new-decls) (seq new-rels))
                  (let [after (or after-res
                                  (let [srcs (core-plugins/project-sources root)]
                                    (first (:results (declare/read-project-affected host/host srcs [rel] {:eval-cache eval-cache})))))
                        ctx-str (:context after)]
                    (mapv (fn [r-name]
                            (let [spec (get-in after [:relations r-name])]
                              {:op :def-relation
                               :relation r-name
                               :doc (:doc spec)
                               :kind (or (:kind spec) :property)
                               :context ctx-str
                               :at {:file rel :line 1}
                               :how (:how spec)
                               :by (:by spec)}))
                          new-rels)))
        inc-ops (into (vec rel-ops) prop-ops)
        can-inc? (and (empty? new-decls)
                      (or (nil? affected-files) (= #{rel} affected-files))
                      (seq inc-ops))]
    (doseq [[sess-key {:keys [session] :as entry}] sessions]
      (if (and can-inc?
               (not (:read-only sess-key))
               (let [db (:db (session/snapshot session))]
                 (not-any? #(= :calculated (:how %)) (:propositions db))))
        (do
          (session/transact! session inc-ops)
          (swap! state-atom assoc-in [:sessions sess-key :stat-sig :decl-stats rel] new-st))
        (reload-session! root state-atom sess-key session eval-cache reading-mem-cache)))))

(defn close-sessions!
  "Closes every open session held in `state-atom` (Datalevin included)."
  [state-atom]
  (let [sessions (:sessions @state-atom)]
    (swap! state-atom assoc :sessions {})
    (doseq [[_ {:keys [session]}] sessions]
      (try (session/close! session) (catch Throwable _ nil)))))

(defn eval-in-session
  "Evaluates `code` against the workspace `session`: `{:value :db :mutated?
   :backend :summary}` (the caller decides what a mutation means)."
  [session code]
  (let [before (:db (session/snapshot session))
        {:keys [value db]} (session/eval! session code)]
    {:value value
     :db db
     :mutated? (not= before db)
     :backend (core-plugins/session-backend session)
     :summary (db/summary db)}))

(defn summary
  "Counts of the live db of `session` (`kimun.kernel.graph.db/summary`)."
  [session]
  (db/summary (:db (session/snapshot session))))

(defn sparql
  "Read-only SPARQL `query` over the live db of `session`
   (`kimun.lib.rdf.sparql/query`; `opts` `:contexts`, `:limit`)."
  [session query opts]
  (rdf-sparql/query (:db (session/snapshot session)) query opts))
