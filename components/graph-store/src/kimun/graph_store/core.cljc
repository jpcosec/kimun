(ns kimun.graph-store.core
  "What a project derives, kept in its database: one store per database of the
   process, with one writer thread that publishes after the call that changed it
   returns."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.database.interface :as database]
            [kimun.graph-store.publications :as publications]
            [kimun.graph-store.stored :as stored]
            [kimun.graph.interface.db :as db]))

(def ^:private max-activities 500)

(defn- load-state
  "What is published in the database of `conn`, with the publication it was read
   at: the database as its head says, never one half written. Nothing, when no
   publication was written to its end. When what is stored cannot be read back,
   `{:unreadable why}` in place of the value."
  [conn]
  (if-let [{:keys [t]} (database/head conn)]
    (let [entities (database/entities (database/db conn t) stored/attributes)]
      (assoc (try (stored/read-state entities)
                  (catch Exception e
                    {:unreadable (str (ex-message e))}))
             :t t))
    (assoc stored/empty-state :t nil)))

(defn- db-of
  "The kernel `db` of the stored `value`."
  [value]
  (dissoc value ::watermark ::files ::activities))

(defn- next-value
  "What to store after `delta` left the kernel `db`: the watermark, its files and
   the activities travel as entries of the same map. The files tree of a watermark
   is derived from its files and is not stored."
  [old db {:keys [watermark activity full-sync?]}]
  (let [acts (cond-> (or (::activities old) {})
               activity (assoc [(:at activity) (:id activity)] activity))
        acts (apply dissoc acts (drop-last max-activities (sort (keys acts))))
        wm (cond
             watermark (dissoc watermark :files :files-tree)
             (not full-sync?) (::watermark old))
        files (cond watermark (:files watermark)
                    (not full-sync?) (::files old))]
    (cond-> db
      wm (assoc ::watermark wm ::files (or files {}))
      (seq acts) (assoc ::activities acts))))

(defn- step
  "What `value` becomes after the publication entry `[db delta]`; a delta without
   `db` builds on the stored one."
  [value [db delta]]
  (next-value value
              (or db
                  (db/retract-source-files (db-of (or value (db/empty-db)))
                                           (:retract-sources delta)))
              delta))

;; One store per database of the process, shared by every engine over it, so that it
;; has one writer. Sessions read `:latest`, what the database will hold once the
;; writer is done, and never a publication half written.

(def schema-version
  "The version of the schema of the databases this kimun writes."
  database/schema-version)

(def close-wait-ms
  "How long closing a database waits for what is left to write."
  20000)

(defonce ^:private stores (atom {}))

(defonce ^:private registry-lock (Object.))

(defn- error-file
  "Where the last publication of `branch` under `dir` says why it failed, or nil."
  [{:keys [dir branch]}]
  (when-not (= :mem dir)
    (fs/path dir (str "publish-error-" (str/replace branch #"[^A-Za-z0-9_.-]" "-")))))

(defn publish-error
  "Why the last publication of `branch` under `dir` failed, or nil when it did not."
  [dir branch]
  (when-let [f (error-file {:dir dir :branch branch})]
    (when (fs/regular-file? f)
      (slurp (str f)))))

(defn- say-error!
  "Keeps `message` (nil: none) as the outcome of the last publication of `store`."
  [{:keys [config error]} message]
  (clojure.core/reset! error message)
  (try
    (when-let [f (error-file config)]
      (if message
        (do (fs/create-dirs (fs/parent f))
            (spit (str f) message))
        (fs/delete-if-exists f)))
    (catch Exception _ nil)))

(defn- connection
  "The database of `store`, opened the first time it is needed."
  [{:keys [conn config closed?]}]
  (or @conn
      (locking conn
        (or @conn
            (do (when @closed?
                  (err/raise :database/closed "the store is closed" {}))
                (clojure.core/reset! conn (database/open {:storage-dir (:dir config)
                                                          :project (:project config)
                                                          :branch (:branch config)})))))))

(defn- rebuild!
  "Sets aside the database of `store`, which cannot be read (`why`), and starts an empty
   one: what it held is derived from the files again, and its activities from their log.
   Returns what the new one holds."
  [{:keys [conn] :as store} why]
  (database/set-aside! (connection store) why)
  (clojure.core/reset! conn nil)
  (load-state (connection store)))

(defn- current
  "What the database of `store` holds now; only its writer and its opening call it."
  [{:keys [written] :as store}]
  (let [conn (connection store)
        s @written]
    (if (and s (= (:t (database/head conn)) (:t s)))
      s
      (clojure.core/reset! written (let [state (load-state conn)]
                                     (if-let [why (:unreadable state)] (rebuild! store why) state))))))

(defn- publish!
  "Writes on the database of `store` what the entries `batch` leave: one publication
   over the one it was read at. One the database cannot write that way is written
   whole, as a first one is."
  [{:keys [written] :as store} batch]
  (let [s (current store)
        value (reduce step (:value s) batch)
        wm (::watermark value)
        {:keys [ops state]} (stored/publication s value)
        write (fn [{:keys [ops state]} more]
                (let [{:keys [t]} (database/publish! (connection store)
                                                     (merge {:basis (:t s)
                                                             :head (:head wm)
                                                             :files-root (:merkle-root wm)
                                                             :rules (:decl-fp wm)
                                                             :ops ops}
                                                            more))]
                  (assoc state :t t)))]
    (clojure.core/reset!
     written
     (if (and (empty? ops) (:t s))
       (merge s state)
       (try
         (write {:ops ops :state state} nil)
         (catch clojure.lang.ExceptionInfo e
           (if (= :database/needs-whole (:type (ex-data e)))
             (write (stored/publication stored/empty-state value) {:whole? true})
             (throw e))))))))

(defn- say-outcome!
  "`say-error!` of the writer of `store`, which has nothing to say once it is closed:
   one that wakes up late must not hide that its publication was cut off."
  [{:keys [error closed?] :as store} message]
  (locking error
    (when-not @closed?
      (say-error! store message))))

(defn- write-pending!
  "Run by the writer of `store`: one publication for everything that waits. A failure
   is kept for `store-error`, and the activities that did not get in wait for the
   next one. It takes nothing from the command that caused it."
  [{:keys [pending written] :as store}]
  (let [[batch _] (swap-vals! pending (constantly []))]
    (when (seq batch)
      (try
        (try
          (publish! store batch)
          (catch clojure.lang.ExceptionInfo e
            (if (= :database/conflict (:type (ex-data e)))
              (do (clojure.core/reset! written nil) (publish! store batch))
              (throw e))))
        (say-outcome! store nil)
        (catch Throwable t
          (clojure.core/reset! written nil)
          (swap! pending #(into (vec (for [[_ {:keys [activity]}] batch :when activity]
                                       [nil {:activity activity}]))
                                %))
          (say-outcome! store (str (ex-message t))))))))

(defn enqueue!
  "Takes the publication of `db` with `delta` (`:watermark`, `:activity`,
   `:full-sync?`, `:retract-sources`) and leaves it to the writer of `store`.
   Without `db` it builds on what was taken before."
  [{:keys [latest pending ^java.util.concurrent.ExecutorService writer] :as store} db delta]
  (let [entry [db delta]]
    (locking pending
      (swap! latest step entry)
      (swap! pending conj entry)))
  (.execute writer ^Runnable (fn [] (write-pending! store))))

(defn- writer-thread
  "A single thread that writes, in order; it does not keep the process alive."
  []
  (java.util.concurrent.Executors/newSingleThreadExecutor
   (reify java.util.concurrent.ThreadFactory
     (newThread [_ r]
       (doto (Thread. r "kimun-publisher") (.setDaemon true))))))

(defn- new-store
  "The store of `config`: what its database holds is read now when it is on disk, and
   Datomic is left to the writer when there is none. Raises `:database/locked`."
  [{:keys [dir project branch] :as config}]
  (let [store {:config config
               :conn (atom nil)
               :closed? (atom false)
               :written (atom nil)
               :latest (atom nil)
               :pending (atom [])
               :error (atom (publish-error dir branch))
               :writer (writer-thread)}]
    (when (or (= :mem dir)
              (database/exists? {:storage-dir dir :project project :branch branch}))
      (clojure.core/reset! (:latest store) (:value (current store))))
    store))

(defn open-store
  "The store of the database at `dir` (a path or `:mem`) of `project` and `branch`,
   one for all who open it in the process; each calls `release-store!` once. What is
   on disk is read now. Raises `:database/locked` when another process holds it."
  [{:keys [dir project branch] :or {project "kimun" branch "main"}}]
  (let [dir (if (= :mem dir) :mem (str (fs/absolutize (str dir))))
        config {:dir dir :project project :branch branch}
        k [(str dir) project branch]]
    (locking registry-lock
      (when-not (get @stores k)
        (swap! stores assoc k (assoc (new-store config) :key k :refs 0)))
      (get (swap! stores update-in [k :refs] inc) k))))

(defn stored?
  "True when the database `open-store` would open for the same `config` is on disk
   already; nothing is opened or made."
  [{:keys [dir project branch] :or {project "kimun" branch "main"}}]
  (and (not= :mem dir)
       (database/exists? {:storage-dir (str (fs/absolutize (str dir))) :project project :branch branch})))

(defonce ^:private lingering? (atom false))

(defn- close-store!
  "Waits for what is left to write in `store`, at most `close-wait-ms`, and closes
   its database. What is cut off is rebuilt from the files by the next one to open
   it. Called holding `registry-lock`."
  [{:keys [key conn closed? error ^java.util.concurrent.ExecutorService writer] :as store}]
  (.shutdown writer)
  (let [written? (.awaitTermination writer close-wait-ms java.util.concurrent.TimeUnit/MILLISECONDS)]
    (locking error
      (clojure.core/reset! closed? true)
      (when-not written?
        (say-error! store "closed before the database was written; it is rebuilt from the files"))))
  (locking conn
    (when @conn (database/close! @conn)))
  (swap! stores dissoc key)
  nil)

(defn release-store!
  "Lets go of `store`; the last one closes it, unless the process keeps them open."
  [{:keys [key]}]
  (locking registry-lock
    (when-let [{:keys [refs] :as store} (get @stores key)]
      (if (or (< 1 refs) @lingering?)
        (swap! stores update-in [key :refs] dec)
        (close-store! store))))
  nil)

(defn keep-stores-open!
  "From now on releasing a store does not close its database, so that no command of
   a long-lived process waits for a publication; `close-stores!` ends it."
  []
  (clojure.core/reset! lingering? true))

(defn close-stores!
  "Closes the databases nobody holds, once what is left to write is written, and
   goes back to closing each with its last release."
  []
  (locking registry-lock
    (clojure.core/reset! lingering? false)
    (doseq [store (vals @stores)
            :when (zero? (:refs store))]
      (close-store! store))))

(defn- settle!
  "Waits for the writer of `store` to have written what it was given."
  [{:keys [^java.util.concurrent.ExecutorService writer]}]
  (.get (.submit writer ^Runnable (fn []))))

(defn latest-db
  "The kernel `db` the database will hold once the writer is done, or nil when
   nothing was ever written."
  [{:keys [latest]}]
  (some-> @latest db-of))

(defn latest-watermark
  "The watermark of `latest-db`, with its `:files`, or nil."
  [{:keys [latest]}]
  (let [v @latest]
    (some-> (::watermark v) (assoc :files (::files v)))))

(defn activities
  "The `prov:Activity` records of `latest-db`, sorted by `:at`."
  [{:keys [latest]}]
  (vec (sort-by :at (vals (::activities @latest)))))

(defn store-error
  "Why the last publication of `store` failed, or nil when it did not."
  [{:keys [error]}]
  @error)

(defn stored-db
  "The kernel `db` read from the database of `store`, once everything it was given
   is written."
  [store]
  (settle! store)
  (db-of (or (:value (load-state (connection store))) (db/empty-db))))

;; ---------------------------------------------------------------------------
;; The publications of a store

(defn publications
  "The publications of the database of `store`, oldest first, once everything it
   was given is written: `{:n :at :commit :batch}` each. They start when the
   database was made."
  [store]
  (settle! store)
  (mapv publications/told (database/publications (connection store))))

(defn- found
  "The publication of the database of `store` that `name` means, as the database
   says it (`publications/named`)."
  [store name]
  (settle! store)
  (publications/named (database/publications (connection store)) name))

(defn- value-at
  "What the database of `store` held at publication `pub`."
  [store pub]
  (:value (stored/read-state (database/entities (database/db (connection store) (:t pub))
                                                stored/attributes))))

(defn said-at
  "What the project said at the publication of `store` that `name` means:
   `{:publication p :statements [..] :contexts {context n}}`
   (`publications/statements`, which `opts` goes to)."
  [store name opts]
  (let [pub (found store name)]
    (assoc (publications/statements (db-of (value-at store pub)) opts)
           :publication (publications/told pub))))

(defn propositions-at
  "The propositions the database of `store` held at the publication `name` means, as the
   kernel keeps them: `{:publication p :propositions [..]}`."
  [store name]
  (let [pub (found store name)]
    {:publication (publications/told pub)
     :propositions (vec (:propositions (db-of (value-at store pub))))}))

(defn ids-starting
  "The ids of the propositions some publication of `store` wrote something of that start
   with `prefix`, sorted: the ones that are no longer said too."
  [store prefix]
  (settle! store)
  (let [conn (connection store)
        pubs (database/publications conn)]
    (if (seq pubs)
      (vec (sort (filter #(str/starts-with? (str %) (str prefix))
                         (database/touched conn nil (:t (peek (vec pubs)))))))
      [])))

(defn changes-between
  "What changed between the publications of `store` that `from` and `to` mean:
   `{:from p :to p :files-changed [path] :declarations-changed b :appeared [..]
   :disappeared [..] :changed [..]}` (`publications/changes`, which `opts` goes to).
   The propositions looked at are the ones the publications in between wrote
   something of (`database/touched`), each compared as it was at both ends;
   `:files-changed` are the files read whose content differs between the two."
  [store from to opts]
  (let [a (found store from)
        b (found store to)
        was (value-at store a)
        now (value-at store b)
        [lo hi] (sort [(:t a) (:t b)])]
    (merge {:from (publications/told a)
            :to (publications/told b)
            :files-changed (publications/files-changed (::files was) (::files now))
            :declarations-changed (not= (:rules a) (:rules b))}
           (publications/changes (db-of was) (db-of now)
                                 (database/touched (connection store) lo hi)
                                 opts))))

(defn- written-at
  "The indexes in `pubs` (the publications of `conn`, oldest first) of the ones that
   wrote something of a proposition of `ids`, sorted. Looked for by halves: a run of
   publications the history says wrote nothing of them is not looked into."
  [conn pubs ids]
  (let [wrote? (fn [lo hi]
                 (some ids (database/touched conn
                                             (when (pos? lo) (:t (nth pubs (dec lo))))
                                             (:t (nth pubs hi)))))
        look (fn look [lo hi]
               (cond
                 (not (wrote? lo hi)) []
                 (= lo hi) [lo]
                 :else (let [mid (quot (+ lo hi) 2)]
                         (into (look lo mid) (look (inc mid) hi)))))]
    (if (seq pubs) (look 0 (dec (count pubs))) [])))

(defn statement-history
  "Since when the project says each proposition of `ids`: `{id history}`
   (`publications/history`) for the ones some publication of `store` said, the others
   absent. What the database held is read only at the publications that wrote something
   of them (`written-at`, over `database/touched`): at the others it said what the one
   before said."
  [store ids]
  (settle! store)
  (let [conn (connection store)
        pubs (database/publications conn)
        ids (set ids)
        wrote (if (seq ids) (written-at conn pubs ids) [])]
    (if (empty? wrote)
      {}
      (let [said (into {} (for [i wrote]
                            [i (publications/said-of (db-of (value-at store (nth pubs i))) ids)]))
            at-each (vec (rest (reductions (fn [before i] (get said i before)) {} (range (count pubs)))))
            told (mapv publications/told pubs)]
        (into {} (for [id ids
                       :let [h (publications/history told (mapv #(get % id) at-each))]
                       :when h]
                   [id h]))))))
