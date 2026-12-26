(ns kimun.versioned-write.write
  "Ring 3 writing over the version that was seen (docs/v2/principios.md,
   \"Editar\"): the generic part of saving a file someone read earlier. A write
   carries the `:expected-hash` of what was read (`content-hash`) and, when the
   file moved on, the `:base` text that was read: the edit is then merged by
   lines over the current file (`kimun.versioned-write.merge/merge3`), a clash is an
   `:authoring/conflict` with the `:conflicts`, and nothing is written on a
   conflict. It knows nothing about declarations: a caller that must check what
   it is going to write does it in the `:before-write` callback of `save!`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.host.interface :as hash]
            [kimun.kernel.interface.err :as err]
            [kimun.versioned-write.merge :as merge])
  (:import [java.nio.channels FileChannel]
           [java.nio.file Files StandardOpenOption]))

(def absent
  "The `:expected-hash` of a write that only creates: there must be no file there."
  "absent")

(def ^:private ^:dynamic *before-change*
  "Called with `(abs bytes)` before a file is replaced, `(abs nil)` before it is deleted."
  (fn [_ _] nil))

(defn watching-changes
  "Runs `(thunk)` calling `(watch abs bytes)` before every file this component
   replaces, and `(watch abs nil)` before every one it deletes."
  [watch thunk]
  (binding [*before-change* watch]
    (thunk)))

(def ^:private default-lock-timeout-ms
  "Default timeout (ms) waiting for the write lock. Whoever holds it may be reloading the
   session after its write, which takes seconds in a big project."
  30000)

(defn- remaining-ms
  "Milliseconds remaining until `deadline-ms`."
  [deadline-ms]
  (- deadline-ms (System/currentTimeMillis)))

(def ^:private ^:dynamic *held-locks*
  "Lock path → the thread holding it, so a thread takes again the lock it holds.
   A thread started inside inherits the binding, not the lock: it is not in it."
  {})

(defn- acquire!
  "The OS lock of channel `ch`, waiting until `deadline-ms`."
  [^FileChannel ch lkey timeout deadline-ms]
  (loop []
    (or (try (.tryLock ch)
             (catch Throwable t
               (if (= "java.nio.channels.OverlappingFileLockException"
                      (.getName (.getClass t)))
                 nil
                 (throw t))))
        (if (<= (remaining-ms deadline-ms) 0)
          (err/raise :write/lock-timeout
                     (str "timed out acquiring file lock `" lkey "` after " timeout " ms")
                     {:lock-path lkey :timeout-ms timeout})
          (do (Thread/sleep (min 25 (max 1 (remaining-ms deadline-ms))))
              (recur))))))

(defn lock-path
  "The file every write of the project at `root` locks, outside its tree
   (`host/user-project-dir`), the same for every name of the same real root."
  [root]
  (str (fs/path (hash/user-project-dir root {} "locks") "write.lock")))

(defn with-write-lock!
  "Acquires a cooperative OS + intra-process file lock at `lock-path` (creating
   parents; default `:timeout-ms` 30000) and invokes `(f)`. Raises
   `:write/lock-timeout` if the lock cannot be obtained before the timeout expires.
   Reentrant: inside `(f)` the same thread may take the same lock again."
  [lock-path {:keys [timeout-ms]} f]
  (let [lp (fs/absolutize lock-path)
        lkey (str lp)
        timeout (long (or timeout-ms default-lock-timeout-ms))
        deadline (+ (System/currentTimeMillis) timeout)]
    (if (= (Thread/currentThread) (get *held-locks* lkey))
      (f)
      (do
        (fs/create-dirs (fs/parent lp))
        (with-open [ch (FileChannel/open (.toPath (fs/file lp))
                                         (into-array StandardOpenOption
                                                     [StandardOpenOption/CREATE StandardOpenOption/WRITE]))]
          ;; `with-open` closing `FileChannel` releases the OS/JVM `FileLock`.
          (acquire! ch lkey timeout deadline)
          (binding [*held-locks* (assoc *held-locks* lkey (Thread/currentThread))]
            (f)))))))

(defn content-hash
  "Lower-case hex SHA-256 of the exact `bytes`, the value a later write passes
   back as `:expected-hash`."
  [bytes]
  (hash/sha256-hex bytes))

(defn file-hash
  "`content-hash` of the exact bytes of `abs-path`, or nil when no regular file
   exists there."
  [abs-path]
  (when (fs/regular-file? abs-path)
    (content-hash (fs/read-all-bytes abs-path))))

(def ^:private max-link-hops
  "Links followed for one path before it is taken for a loop (the kernel's limit)."
  40)

(defn real-target
  "The `fs/Path` a write to `path` reaches: every symbolic link followed, in any
   segment and also a dangling one; the missing tail is kept as written. Raises
   `:path/forbidden` on a loop."
  [path]
  (let [p (fs/absolutize path)]
    (loop [cur (.getRoot p), todo (seq (fs/components p)), hops 0]
      (if-not todo
        cur
        (let [seg (str (first todo))
              more (next todo)]
          (case seg
            "." (recur cur more hops)
            ".." (recur (or (fs/parent cur) cur) more hops)
            (let [nxt (fs/path cur seg)]
              (if-not (fs/sym-link? nxt)
                (recur nxt more hops)
                (let [to (fs/read-link nxt)]
                  (when (>= hops max-link-hops)
                    (err/raise :path/forbidden "too many symbolic links" {:path (str path)}))
                  (recur (if (fs/absolute? to) (.getRoot to) cur)
                         (seq (concat (fs/components to) more))
                         (inc hops)))))))))))

(defn entry-path
  "The `fs/Path` of the directory entry `path` names: `real-target` of its folder
   and its own name, so a link there is the link itself, what a delete removes."
  [path]
  (let [p (fs/absolutize path)]
    (if-let [parent (fs/parent p)]
      (fs/path (real-target parent) (fs/file-name p))
      p)))

(defn- write-bytes-atomic!
  "Atomically writes exact byte array `bs` to `abs-path` creating parent directories.
   Through a link it writes the link's target, and the link stays one."
  [abs-path ^bytes bs]
  (let [abs-path (real-target abs-path)]
    (*before-change* (str abs-path) bs)
    (fs/create-dirs (fs/parent abs-path))
    (let [tmp (fs/path (fs/parent abs-path) (str "." (fs/file-name abs-path) ".tmp-" (System/nanoTime)))]
      (try
        (Files/write (.toPath (fs/file tmp)) bs (into-array StandardOpenOption []))
        (try
          (fs/move tmp abs-path {:replace-existing true :atomic-move true})
          (catch Exception _
            (fs/move tmp abs-path {:replace-existing true})))
        (finally
          (fs/delete-if-exists tmp))))))

(defn write-atomic!
  "Atomically writes UTF-8 `text` to `abs-path` creating parent directories
   (through a link, to its target)."
  [abs-path text]
  (write-bytes-atomic! abs-path (.getBytes (str text) "UTF-8")))

(defn check-expected-hash!
  "Raises `:authoring/conflict` with `{:path :expected :actual}` when
   `expected-hash` is given and differs from the current hash of `abs-path`
   (nil when the file does not exist, which `absent` expects). Without
   `expected-hash` it does nothing."
  [abs-path rel expected-hash]
  (when (some? expected-hash)
    (let [actual (file-hash abs-path)]
      (when-not (= (str expected-hash) (or actual absent))
        (err/raise :authoring/conflict
                   (if (= absent (str expected-hash))
                     (str "the file exists: to write over it, send the expected hash of the version read: " rel)
                     (str "file changed on disk since it was read: " rel))
                   {:path rel :expected (str expected-hash) :actual actual})))))

(defn over-seen-version
  "The text to write for `text`, edited over the version `base` that was seen,
   as `{:text t :merged? bool}`. Without `expected-hash`, or when the file still
   has that hash, `text` as is. When it changed and `base` is a string, the
   three-way merge of `base`, `text` and the file as it is now: changes
   elsewhere are kept (`:merged? true`); a clash raises `:authoring/conflict`
   with `{:path :expected :actual :conflicts}` and writes nothing. Without
   `base`, or with the file gone, `:authoring/conflict` with
   `{:path :expected :actual}`."
  [abs rel expected-hash base text]
  (let [raw (when (and (some? expected-hash) (fs/regular-file? abs)) (fs/read-all-bytes abs))
        actual (when raw (content-hash raw))]
    (cond
      (or (nil? expected-hash) (= (str expected-hash) (or actual absent)))
      {:text text :merged? false}

      (or (not (string? base)) (nil? raw))
      (check-expected-hash! abs rel expected-hash)

      :else
      (let [{:keys [merged conflicts]} (merge/merge3 base text (String. ^bytes raw "UTF-8"))]
        (when (seq conflicts)
          (err/raise :authoring/conflict
                     (str "file changed on disk on the same lines since it was read: " rel)
                     {:path rel :expected (str expected-hash) :actual actual :conflicts conflicts}))
        {:text merged :merged? true}))))

(defn save!
  "Writes `text` to `abs` (project-relative `rel`, for messages) over the version
   seen: `over-seen-version` with `expected-hash` and `base`, then
   `before-write` (when given) is called with the final text and whether it is a
   merge, and may raise to stop the write; then the file is written atomically.
   Returns `{:text :merged? :bytes :line-count}` of what was written."
  [abs rel text {:keys [expected-hash base before-write]}]
  (let [{final-text :text merged? :merged?} (over-seen-version abs rel expected-hash base text)]
    (when before-write (before-write final-text merged?))
    (write-atomic! abs final-text)
    {:text final-text
     :merged? merged?
     :bytes (alength (.getBytes ^String final-text "UTF-8"))
     :line-count (if (empty? final-text) 0 (count (str/split-lines final-text)))}))

(defn save-many!
  "Atomically prepares, validates, and commits multiple file specs under `root`
   while holding the cooperative write lock (`(lock-path root)` by
   default). Each spec is `{:abs :rel :text :expected-hash :base :before-write
   :delete?}`. No disk writes occur until every file validates and optional
   `(:before-commit opts)` returns. Any failure during apply or
   `(:after-commit opts)` restores all modified/created files in reverse order
   to their exact pre-transaction bytes."
  ([root specs] (save-many! root specs {}))
  ([root specs {:keys [timeout-ms before-commit after-commit] :as opts}]
   (if (empty? specs)
     {:ok true :files [] :before-hashes {} :after-hashes {}}
     (let [seen-dups (frequencies (map :rel specs))
           dups (vec (sort (keep (fn [[rel n]] (when (> n 1) rel)) seen-dups)))]
       (when (seq dups)
         (err/raise :write/duplicate-path
                    (str "save-many! received duplicate paths: " (str/join ", " dups))
                    {:paths dups}))
       (let [eff-lock (or (:lock-path opts) (lock-path root))]
         (with-write-lock! eff-lock {:timeout-ms timeout-ms}
           (fn []
             ;; Phase 1: snapshot + validate in memory without mutating disk.
             (let [prepared
                   (mapv (fn [{:keys [abs rel text expected-hash base before-write delete?]}]
                           (let [existed? (boolean (fs/regular-file? abs))
                                 orig-bytes (when existed? (fs/read-all-bytes abs))
                                 orig-hash (when orig-bytes (content-hash orig-bytes))
                                 snap {:abs abs :rel rel :existed? existed? :bytes orig-bytes :hash orig-hash
                                       :link (when (fs/sym-link? abs) (fs/read-link abs))}]
                             (if delete?
                               (do
                                 (check-expected-hash! abs rel expected-hash)
                                 (when before-write (before-write nil false))
                                 {:abs abs
                                  :rel rel
                                  :snap snap
                                  :deleted? true
                                  :merged? false
                                  :before-hash orig-hash
                                  :after-hash nil})
                               (let [{final-text :text merged? :merged?}
                                     (over-seen-version abs rel expected-hash base text)
                                     bs (.getBytes (str final-text) "UTF-8")
                                     ahash (content-hash bs)]
                                 (when before-write (before-write final-text merged?))
                                 {:abs abs
                                  :rel rel
                                  :snap snap
                                  :deleted? false
                                  :merged? merged?
                                  :final-text final-text
                                  :final-bytes bs
                                  :bytes (alength bs)
                                  :line-count (if (empty? final-text) 0 (count (str/split-lines final-text)))
                                  :before-hash orig-hash
                                  :after-hash ahash}))))
                         specs)]
               (when before-commit
                 (before-commit (mapv #(select-keys % [:rel :deleted? :merged? :final-text :before-hash :after-hash])
                                      prepared)))
               ;; Phase 2: apply all changes with exact reverse rollback on failure.
               (let [applied (atom [])]
                 (try
                   (doseq [{:keys [abs deleted? final-bytes] :as item} prepared]
                     (if deleted?
                       (do (*before-change* (str (entry-path abs)) nil)
                           (fs/delete-if-exists abs))
                       (write-bytes-atomic! abs final-bytes))
                     (swap! applied conj item))
                   (let [files (mapv (fn [{:keys [rel deleted? merged? bytes line-count before-hash after-hash]}]
                                       (cond-> {:path rel
                                                :deleted? deleted?
                                                :merged? merged?
                                                :before-hash before-hash
                                                :after-hash after-hash}
                                         (not deleted?) (assoc :bytes bytes :line-count line-count)))
                                     prepared)
                         result {:ok true
                                 :files files
                                 :before-hashes (into {} (map (juxt :rel :before-hash)) prepared)
                                 :after-hashes (into {} (map (juxt :rel :after-hash)) prepared)}]
                     (when after-commit
                       (after-commit result))
                     result)
                   (catch Throwable t
                     (doseq [{:keys [abs deleted? snap]} (reverse @applied)]
                       (try
                         (cond
                           (and deleted? (:link snap)) (fs/create-sym-link abs (:link snap))
                           (:existed? snap) (write-bytes-atomic! abs (:bytes snap))
                           :else (fs/delete-if-exists (if deleted? abs (real-target abs))))
                         (catch Throwable _ nil)))
                     (throw t))))))))))))
