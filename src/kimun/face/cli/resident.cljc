(ns kimun.face.cli.resident
  "Per-project resident daemon for the `kimun` CLI: holds one warm process per
   project root (guarded by an exclusive `FileLock`), listens on a Unix domain
   socket for newline-delimited JSON requests, caches evaluated declarations,
   parsed documents, `(declare read)` responses, and live `open-project-session`
   instances keyed by fast filesystem stat signatures, and shuts down cleanly
   after an inactivity timeout."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.face.cli.args :as args]
            [kimun.face.cli.client :as client]
            [kimun.face.cli.commands.declare :as declare-cmd]
            [kimun.face.cli.errors :as errors]
            [kimun.face.cli.main :as main]
            [kimun.face.cli.out :as out]
            [kimun.face.cli.specs :as specs]
            [kimun.kernel.base.merkle :as merkle]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.default :as host]
            [kimun.lib.declare.declare :as declare]
            [kimun.lib.pkg.resolver :as pkg-resolver]
            [kimun.lib.session.engine :as engine]
            [kimun.lib.session.session :as session]
            [kimun.ops.plugins :as core-plugins])
  (:import [java.io BufferedReader BufferedWriter File PrintWriter StringWriter]
           [java.net StandardProtocolFamily UnixDomainSocketAddress]
           [java.nio.channels Channels FileChannel ServerSocketChannel]
           [java.nio.file Paths StandardOpenOption]))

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

(defn- file-stat
  "Returns `[mtime len]` for relative path `rel` under `root`."
  [root rel]
  (let [f (File. (str root) (str rel))]
    [(.lastModified f) (.length f)]))

(defn- ensure-decl-graph!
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

(defn- collect-stat-sig
  "Fast pure-Java filesystem stat walk under `root` returning
   `{:decl-stats {rel [mtime len]} :file-stats {rel [mtime len]}}`."
  [root]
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
       :decl-tree (merkle/build-tree host/host decl-stats)
       :file-tree (merkle/build-tree host/host file-stats)})))

(defn- backend-key-for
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

(defn- eval-code-of
  "Extracts S-expression string for `eval` from positional `tokens` and `opts`."
  [tokens opts cwd]
  (let [file-arg (or (:file opts) (:f opts))]
    (cond
      (and (string? file-arg) (not (str/blank? file-arg)))
      (let [raw (fs/path file-arg)
            p (if (fs/absolute? raw) raw (fs/path cwd raw))]
        (when-not (fs/regular-file? p)
          (throw (ex-info (str "S-expression file not found: " file-arg)
                          {:type :file/not-found :file file-arg})))
        (str/trim (slurp (str p))))

      :else
      (str/trim (str/join " " tokens)))))

(defn- eval-session-envelope
  "Evaluates `code` against live `session` and builds the exact `eval` envelope."
  [root session declaration-errors opts code]
  (let [before (:db (session/snapshot session))
        {:keys [value db]} (session/eval! session code)
        backend (core-plugins/session-backend session)]
    (if (and (:read-only opts) (not= before db))
      (out/failure :eval/read-only
                   "expression attempted to mutate the DB in --read-only mode"
                   {:backend backend}
                   3)
      (out/ok "eval"
              {:data (cond-> {:root (str root)
                              :backend backend
                              :value (core-plugins/safe-data value)
                              :summary (db/summary db)}
                       (seq declaration-errors)
                       (assoc :declaration-errors (core-plugins/safe-data declaration-errors)))}))))

(defn- update-session-for-files!
  "Incrementally updates `session` when only non-declaration files changed, or
   reloads/reopens when declarations or projections changed. Returns updated entry."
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

      (or no-read?
          (and same-decls?
               (let [db (:db (session/snapshot session))]
                 (empty? (db/projections db)))))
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
              _ (core-plugins/apply-incremental-files!
                 root session retract-set changed-vec
                 {:readers-cache (:readers-cache entry)
                  :tol? tol?
                  :cache-opts {:eval-cache eval-cache :reading-mem-cache reading-mem-cache}})
              updated (assoc entry :stat-sig stat-sig)]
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
                     :stat-sig stat-sig}]
          (swap! state-atom assoc-in [:sessions sess-key] fresh)
          fresh)))))

(defn- ensure-resident-session!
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

(defn- sync-after-command!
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

(defn- handle-eval
  "Handles `eval` / `'(...)'` inside the resident using a warm session."
  [root state-atom tokens opts cwd]
  (let [code (eval-code-of tokens opts cwd)]
    (if (str/blank? code)
      (main/run (into ["eval"] tokens) {} cwd)
      (let [sess-key (backend-key-for root opts)
            stat-sig (collect-stat-sig root)
            entry (ensure-resident-session! root state-atom sess-key stat-sig opts)
            _ (when-let [sf (:synced-files entry)] (reset! sf #{}))
            env (eval-session-envelope root (:session entry) (:declaration-errors entry) opts code)
            after-sig (collect-stat-sig root)]
        (sync-after-command! root state-atom sess-key entry stat-sig after-sig opts)
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- handle-governed-plugin
  "Executes governed plugin command (`group` / `sub`) against the resident's
   warm session for `opts`. Returns nil when `group` is not a declared plugin."
  [root state-atom group sub args opts ctx]
  (let [sess-key (backend-key-for root opts)
        stat-sig (collect-stat-sig root)
        entry (ensure-resident-session! root state-atom sess-key stat-sig opts)
        _ (when-let [sf (:synced-files entry)] (reset! sf #{}))]
    (when-let [env (core-plugins/dispatch-governed-in-session (:session entry) group sub args opts ctx)]
      (let [after-sig (collect-stat-sig root)]
        (sync-after-command! root state-atom sess-key entry stat-sig after-sig opts)
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- handle-declare-read
  "Handles project-wide `declare read` via cached envelope + stat signature."
  [root state-atom ctx opts]
  (let [stat-sig (collect-stat-sig root)
        cached (:declare-read-cache @state-atom)]
    (if (and cached (= stat-sig (:stat-sig cached)))
      {:envelope (:envelope cached) :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}
      (let [{:keys [eval-cache reading-mem-cache]} @state-atom
            env (declare-cmd/read-files [] opts (assoc ctx
                                                        :eval-cache eval-cache
                                                        :reading-mem-cache reading-mem-cache))]
        (swap! state-atom assoc :declare-read-cache {:stat-sig stat-sig :envelope env})
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- patch-declare-read-cache!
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

(defn- reload-session!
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
    (swap! state-atom assoc-in [:sessions sess-key :stat-sig] (collect-stat-sig root))))

(defn- sync-sessions-after-add!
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

(defn- handle-declare-add
  "Handles `declare add` inside the resident using the local `decl-graph`,
   incremental `:declare-read-cache` patching, and incremental session sync."
  [root state-atom pos-args opts ctx]
  (let [graph (ensure-decl-graph! root state-atom)
        {:keys [eval-cache]} @state-atom
        env (declare-cmd/add-form pos-args opts (assoc ctx :eval-cache eval-cache :decl-graph graph))]
    (when (true? (get-in env [:data :added]))
      (let [m (meta env)
            add-data (:data env)
            rel (:file add-data)
            new-st (file-stat root rel)
            after-res (:kimun.declare/after m)
            updated-graph (:kimun.declare/graph m)
            affected-files (:kimun.declare/affected-files m)]
        (when updated-graph
          (swap! state-atom (fn [s]
                              (-> s
                                  (assoc :decl-graph updated-graph)
                                  (assoc-in [:decl-graph-stats rel] new-st)))))
        (patch-declare-read-cache! state-atom rel new-st add-data after-res affected-files)
        (sync-sessions-after-add! root state-atom add-data after-res new-st affected-files)))
    {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))

(defn- handle-declare-remove
  "Handles `declare remove` inside the resident using the local `decl-graph`,
   `:declare-read-cache` patching/invalidation, and open-session reload."
  [root state-atom pos-args opts ctx]
  (let [graph (ensure-decl-graph! root state-atom)
        {:keys [eval-cache reading-mem-cache sessions]} @state-atom
        env (declare-cmd/remove-form pos-args opts (assoc ctx :eval-cache eval-cache :decl-graph graph))]
    (when (true? (get-in env [:data :removed]))
      (let [m (meta env)
            rem-data (:data env)
            rel (:file rem-data)
            new-st (file-stat root rel)
            after-res (:kimun.declare/after m)
            updated-graph (:kimun.declare/graph m)
            affected-files (:kimun.declare/affected-files m)]
        (when updated-graph
          (swap! state-atom (fn [s]
                              (-> s
                                  (assoc :decl-graph updated-graph)
                                  (assoc-in [:decl-graph-stats rel] new-st)))))
        (patch-declare-read-cache! state-atom rel new-st rem-data after-res affected-files)
        (doseq [[sess-key {:keys [session]}] sessions]
          (reload-session! root state-atom sess-key session eval-cache reading-mem-cache))))
    {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))

(defn- render-run-result
  "Converts `{:envelope :fmt :debug}` into `{:output :err :exit :streamed}`."
  [{:keys [envelope fmt debug]}]
  (let [err-str (when-let [t (and debug (:throwable (meta envelope)))]
                  (let [sw (StringWriter.)]
                    (.printStackTrace ^Throwable t (PrintWriter. sw true))
                    (str sw)))
        streamed? (boolean (:streamed (meta envelope)))
        output (if streamed? "" (out/emit envelope fmt))]
    (cond-> {:output output
             :exit (out/exit-code envelope)
             :streamed streamed?}
      err-str (assoc :err err-str))))

(defn- run-in-resident
  "Executes one forwarded CLI request `{:argv :env :cwd}` inside the resident."
  [root state-atom {:keys [argv env cwd]}]
  (let [argv (vec argv)
        env-m (into {} (for [[k v] env] [(name k) (str v)]))
        cwd-str (or cwd root)
        parsed (errors/wrap #(args/parse argv env-m specs/group-specs))]
    (if (false? (:ok parsed))
      (render-run-result {:envelope parsed
                          :fmt (let [v (second (drop-while #(not= "--format" %) argv))]
                                 (if (contains? args/formats v) v "json"))
                          :debug false})
      (let [{:keys [args opts]} parsed
            [group sub] args
            ctx {:env env-m :cwd cwd-str}
            res (errors/wrap
                 #(cond
                    (and (= "eval" group) (not (:stdin opts)))
                    (handle-eval root state-atom (if (some? sub) (vec (cons sub (drop 2 args))) (vec (drop 2 args))) opts cwd-str)

                    (and (string? group) (str/starts-with? (str/triml group) "(") (not (:stdin opts)))
                    (handle-eval root state-atom (vec args) opts cwd-str)

                    (and (= "declare" group) (= "read" sub) (empty? (drop 2 args)) (not (:declared-only opts)))
                    (handle-declare-read root state-atom ctx opts)

                    (and (= "declare" group) (= "add" sub))
                    (handle-declare-add root state-atom (vec (drop 2 args)) opts ctx)

                    (and (= "declare" group) (= "remove" sub))
                    (handle-declare-remove root state-atom (vec (drop 2 args)) opts ctx)

                    (and (string? group)
                         (not (contains? main/groups group))
                         (not= "help" group)
                         (not (str/starts-with? (str/triml group) "("))
                         (core-plugins/has-project-sources? root))
                    (or (handle-governed-plugin root state-atom group sub (vec (drop 2 args)) opts ctx)
                        (main/run argv env-m cwd-str))

                    :else
                    (main/run argv env-m cwd-str)))]
        (if (contains? res :envelope)
          (render-run-result res)
          (render-run-result {:envelope res :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))))

(defn- close-all-sessions!
  "Closes every open session held in `state-atom` (Datalevin included)."
  [state-atom]
  (let [sessions (:sessions @state-atom)]
    (swap! state-atom assoc :sessions {})
    (doseq [[_ {:keys [session]}] sessions]
      (try (session/close! session) (catch Throwable _ nil)))))

(defn serve-loop
  "Starts and runs the single-instance Unix socket server for `root` until
   stopped or idle for `idle-ms`. Returns 0 on clean exit or 1 if another
   resident already owns `lock-path`."
  [{:keys [root socket-path lock-path meta-path idle-ms]}]
  (let [root (str (fs/real-path (fs/absolutize (or root "."))))
        sock-file (fs/path socket-path)
        lock-file (fs/path lock-path)
        meta-file (when meta-path (fs/path meta-path))
        idle-ms (long (or idle-ms client/default-idle-ms))]
    (fs/create-dirs (fs/parent lock-file))
    (fs/create-dirs (fs/parent sock-file))
    (let [lock-ch (FileChannel/open (Paths/get (str lock-file) (into-array String []))
                                    (into-array StandardOpenOption [StandardOpenOption/CREATE StandardOpenOption/WRITE]))
          flock (.tryLock lock-ch)]
      (if-not flock
        (do (.close lock-ch) 1)
        (let [state-atom (atom {:eval-cache (atom {})
                                :reading-mem-cache (atom {})
                                :decl-graph nil
                                :decl-graph-stats nil
                                :declare-read-cache nil
                                :sessions {}
                                :last-active (System/currentTimeMillis)
                                :running true})
              _ (fs/delete-if-exists sock-file)
              server (ServerSocketChannel/open StandardProtocolFamily/UNIX)
              cleanup! (fn []
                         (swap! state-atom assoc :running false)
                         (try (.close server) (catch Throwable _ nil))
                         (close-all-sessions! state-atom)
                         (try (fs/delete-if-exists sock-file) (catch Throwable _ nil))
                         (when meta-file
                           (try (fs/delete-if-exists meta-file) (catch Throwable _ nil)))
                         (try (.release flock) (catch Throwable _ nil))
                         (try (.close lock-ch) (catch Throwable _ nil)))]
          (try
            (.bind server (UnixDomainSocketAddress/of (str sock-file)))
            (when meta-file
              (spit (str meta-file) (pr-str {:pid (.pid (java.lang.ProcessHandle/current))
                                             :root root
                                             :socket (str sock-file)
                                             :started-at (str (java.time.Instant/now))
                                             :idle-ms idle-ms})))
            (.addShutdownHook (Runtime/getRuntime) (Thread. ^Runnable cleanup!))
            (doto (Thread. ^Runnable
                           (fn []
                             (loop []
                               (Thread/sleep (max 50 (min 1000 (quot idle-ms 4))))
                               (when (:running @state-atom)
                                 (let [elapsed (- (System/currentTimeMillis) (:last-active @state-atom))]
                                   (if (>= elapsed idle-ms)
                                     (cleanup!)
                                     (recur))))))
                           "kimun-resident-idle")
              (.setDaemon true)
              (.start))
            (loop []
              (when (:running @state-atom)
                (let [conn (try (.accept server) (catch Throwable _ nil))]
                  (when conn
                    (try
                      (swap! state-atom assoc :last-active (System/currentTimeMillis))
                      (let [r (BufferedReader. (Channels/newReader conn "UTF-8"))
                            w (BufferedWriter. (Channels/newWriter conn "UTF-8"))
                            line (.readLine r)
                            req (when line (json/parse-string line true))
                            op (:op req)]
                        (cond
                          (= "ping" op)
                          (do (.write w (str (json/generate-string {:ok true :pid (.pid (java.lang.ProcessHandle/current))}) "\n"))
                              (.flush w))

                          (= "status" op)
                          (let [{:keys [sessions last-active]} @state-atom]
                            (.write w (str (json/generate-string
                                            {:ok true
                                             :pid (.pid (java.lang.ProcessHandle/current))
                                             :root root
                                             :sessions (count sessions)
                                             :idle-ms idle-ms
                                             :idle-elapsed-ms (- (System/currentTimeMillis) last-active)})
                                           "\n"))
                            (.flush w))

                          (= "stop" op)
                          (do (.write w (str (json/generate-string {:ok true :stopped true}) "\n"))
                              (.flush w)
                              (swap! state-atom assoc :running false))

                          (= "run" op)
                          (let [resp (run-in-resident root state-atom req)]
                            (.write w (str (json/generate-string resp) "\n"))
                            (.flush w))

                          :else
                          (do (.write w (str (json/generate-string {:ok false :exit 6 :error "unknown resident op"}) "\n"))
                              (.flush w))))
                      (catch Throwable t
                        (try
                          (let [w (BufferedWriter. (Channels/newWriter conn "UTF-8"))]
                            (.write w (str (json/generate-string {:ok false :exit 70 :error (or (ex-message t) (str t))}) "\n"))
                            (.flush w))
                          (catch Throwable _ nil)))
                      (finally
                        (try (.close conn) (catch Throwable _ nil))
                        (swap! state-atom assoc :last-active (System/currentTimeMillis))))
                    (when (:running @state-atom)
                      (recur))))))
            0
            (finally
              (cleanup!))))))))

(defn- resolve-paths
  "Computes resident root and runtime paths from `opts` and `ctx`."
  [opts {:keys [env cwd]}]
  (let [root (or (when-let [r (:root opts)]
                   (str (fs/real-path (fs/absolutize r))))
                 (client/project-root-fast [] (or cwd ".")))
        paths (client/runtime-paths (or env {}) root)]
    {:root root
     :socket (or (:socket opts) (:socket paths))
     :lock (or (:lock opts) (:lock paths))
     :meta (when-not (:socket opts) (:meta paths))}))

(defn dispatch
  "Dispatches `kimun resident [status|stop|start]`."
  [sub _args opts ctx]
  (let [action (or sub "status")
        {:keys [root socket lock meta]} (resolve-paths opts ctx)]
    (case action
      "status"
      (let [resp (try (client/send-request socket {:op "status"}) (catch Throwable _ nil))]
        (out/ok "resident status"
                {:data (if resp
                         (assoc resp :running true :socket socket)
                         {:running false :root root :socket socket})}))

      "stop"
      (let [resp (try (client/send-request socket {:op "stop"}) (catch Throwable _ nil))]
        (out/ok "resident stop"
                {:data (if resp
                         {:stopped true :root root :socket socket}
                         {:stopped false :running false :root root :socket socket})}))

      "start"
      (let [idle-ms (if-let [v (:idle-ms opts)]
                      (Long/parseLong (str v))
                      client/default-idle-ms)
            code (serve-loop {:root root :socket-path socket :lock-path lock :meta-path meta :idle-ms idle-ms})]
        (if (zero? code)
          (out/ok "resident start" {:data {:root root :socket socket :stopped true}})
          (out/failure :resident/already-running
                       (str "a resident is already running for " root)
                       {:root root :socket socket :lock lock}
                       4)))

      (out/failure :cli/usage
                   (str "unknown subcommand `resident " action "`; expected: status, stop, start")
                   {:group "resident" :subcommand action :known ["status" "stop" "start"]}
                   6))))

(defn -main
  "CLI entry point when spawned as `bb -m kimun.face.cli.resident`."
  [& argv]
  (let [env (System/getenv)
        cwd (System/getProperty "user.dir")
        {:keys [opts]} (args/parse (vec argv) env specs/group-specs)
        {:keys [root socket lock meta]} (resolve-paths opts {:env env :cwd cwd})
        idle-ms (if-let [v (:idle-ms opts)]
                  (Long/parseLong (str v))
                  client/default-idle-ms)
        code (serve-loop {:root root :socket-path socket :lock-path lock :meta-path meta :idle-ms idle-ms})]
    (System/exit code)))
