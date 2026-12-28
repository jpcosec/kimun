(ns kimun.database.core
  "The graph on Datomic Local: one database per project and branch, one process per
   store. Takes and returns plain data; Datomic is loaded on first use, so requiring
   this namespace costs nothing to whoever never opens a database."
  (:require [clojure.string :as str]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.err :as err]))

(def max-string
  "Longest string Datomic Local accepts."
  4096)

(def long-mark
  "How every stand-in starts."
  "\u0000kimun:long:")

(defn stand-in
  "What the database holds for `v`: `v` itself, or, for a string it cannot hold, a
   short one that only that string has, so equality and joins still work. A string
   that starts as one gets its own, so a stand-in is never taken for a text."
  [v]
  (if (and (string? v) (or (< max-string (count v)) (str/starts-with? v long-mark)))
    (str long-mark (host/sha256-hex (host/utf8-bytes v)))
    v))

(def ^:private max-tx-items
  "Items per transaction: well under Datomic's 10^5 datoms."
  4000)

(def ^:private schema-version
  "Of the schema of the graph. A database of another version is set aside and made
   again (`open-or-set-aside!`): what it held is derived from the project files."
  2)

(def ^:private schema
  (vec
   (for [[ident type & flags]
         [[:schema/key :string :identity] [:schema/version :long]
          [:meta/key :string :identity] [:meta/value :string]
          [:pub/head :string] [:pub/files-root :string] [:pub/rules :string]
          [:entity/id :string :identity] [:entity/kind :keyword]
          [:term/name :string] [:term/iri? :boolean]
          [:anchor/path :string] [:anchor/locator-edn :string]
          [:files/pattern :string] [:generated/path :string]
          [:literal/lexical :string] [:literal/datatype :string] [:literal/lang :string]
          [:literal/long :long] [:literal/bigint :bigint] [:literal/boolean :boolean]
          [:literal/keyword :keyword]
          ;; a collection is an entity, and each of its members another one
          [:member/id :string :identity] [:member/of :ref] [:member/seq :long] [:member/node :ref]
          ;; a relation and a context are the entity of the term of their name
          [:rel/name :string :identity] [:rel/local :string] [:rel/doc :string] [:rel/kind :keyword]
          [:rel/context :ref] [:rel/file :string] [:rel/line :long] [:rel/how :keyword] [:rel/by :string]
          [:context/name :string :identity] [:context/iri :string] [:context/file :string]
          [:context/line :long] [:context/how :keyword] [:context/by :string]
          [:prop/id :string :identity] [:prop/r :ref] [:prop/a :ref] [:prop/b :ref]
          [:prop/context :ref] [:prop/source :ref] [:prop/seq :long]
          [:prop/why :string] [:prop/fingerprint :string] [:prop/reason :string]
          [:prop/replaces :string] [:prop/rev :long] [:prop/also-at-empty? :boolean]
          [:proposition/how :keyword] [:proposition/by :string]
          ;; each file a proposition was read from, in order
          [:sourcing/id :string :identity] [:sourcing/prop :ref] [:sourcing/seq :long]
          [:sourcing/source :ref]
          [:anchoring/id :string :identity] [:anchoring/prop :ref] [:anchoring/seq :long]
          [:anchoring/file :string] [:anchoring/line :long] [:anchoring/how :keyword]
          [:anchoring/by :string] [:anchoring/reason :string] [:anchoring/replaces :string]
          [:anchoring/rev :long]
          [:blob/id :string :identity] [:blob/part :long] [:blob/text :string]]]
     (cond-> {:db/ident ident
              :db/valueType (keyword "db.type" (name type))
              :db/cardinality :db.cardinality/one}
       (some #{:identity} flags) (assoc :db/unique :db.unique/identity)))))

;; ---------------------------------------------------------------------------
;; Datomic calls

(defn- api
  "The function `sym` of `datomic.client.api`, loading it on first use."
  [sym]
  @(requiring-resolve (symbol "datomic.client.api" (str sym))))

(defn- require-jvm!
  "Raises `:database/needs-jvm` on Babashka, which cannot run Datomic: what opens a
   database, Datalog queries included, runs in the kimun service."
  []
  (when (host/babashka?)
    (err/raise :database/needs-jvm
               (str "the database and Datalog queries need the JVM, and this process runs on Babashka: "
                    "run it in the kimun service, which runs on the JVM (a `kimun` command such as `kimun eval`)")
               {})))

(defonce ^:private pool
  (delay (java.util.concurrent.Executors/newCachedThreadPool
          (reify java.util.concurrent.ThreadFactory
            (newThread [_ r]
              (doto (Thread. r "kimun-database") (.setDaemon true)))))))

(defn- shielded
  "Calls `f` on a thread of this component and waits for it. Datomic Local does not
   survive `Thread.interrupt` during I/O, and the service interrupts the threads of
   its streams: the interrupt stays with the caller and never reaches the store."
  [f]
  (let [task (.submit ^java.util.concurrent.ExecutorService @pool ^Callable (bound-fn* f))]
    (loop [interrupted? false]
      (let [r (try [(.get task)]
                   (catch InterruptedException _ nil)
                   (catch java.util.concurrent.ExecutionException e (throw (.getCause e))))]
        (if r
          (do (when interrupted? (.interrupt (Thread/currentThread)))
              (first r))
          (recur true))))))

(defn- q* [query args]
  ((api 'q) {:query query :args args :limit -1}))

(defn- now [conn] ((api 'db) conn))

(defn- transact* [conn tx]
  ((api 'transact) conn {:tx-data (vec tx)}))

;; ---------------------------------------------------------------------------
;; Open and close

(defonce ^:private stores (atom {}))
(defonce ^:private open-monitor (Object.))

(defn- db-name
  "`branch` as a database name: a single directory name, told apart by a hash when
   characters had to be replaced."
  [branch]
  (let [b (str branch)]
    (if (re-matches #"[A-Za-z0-9_][A-Za-z0-9_.-]*" b)
      b
      (str "b-" (str/replace b #"[^A-Za-z0-9_.-]" "-") "-" (Integer/toHexString (hash b))))))

(defn- locked?
  "True when `t` says another process holds the store."
  [t]
  (boolean (some #(str/includes? (str (ex-message %)) "is in use by another process")
                 (take-while some? (iterate ex-cause t)))))

(defn- connect!
  "Creates the database when missing, connects, and installs the schema: `own`,
   or else that of the graph."
  [client db own]
  ((api 'create-database) client {:db-name db})
  (let [conn ((api 'connect) client {:db-name db})
        version (when (seq (q* '[:find ?a :where [?a :db/ident :schema/key]] [(now conn)]))
                  (ffirst (q* '[:find ?v :where [?s :schema/key "version"] [?s :schema/version ?v]]
                              [(now conn)])))]
    (cond
      own (do (transact* conn own) conn)
      (nil? version) (do (transact* conn schema)
                         (transact* conn [{:schema/key "version" :schema/version schema-version}]))
      (not= version schema-version) (throw (ex-info (str "schema version " version) {})))
    conn))

(defn- release!
  "Lets go of the store of `[storage system db]`."
  [client [storage system db]]
  (if (= :mem storage)
    ((api 'delete-database) client {:db-name db})
    (@(requiring-resolve 'datomic.local/release-db)
     {:system system :db-name db :storage-dir storage})))

(defn- with-open-lock
  "Calls `f` holding a file lock on `<db dir>.open-lock`: two processes creating a
   database at once must not see it half made and set it aside."
  [[storage system db] f]
  (if (= :mem storage)
    (f)
    (let [file (java.io.File. (str storage "/" system "/" db ".open-lock"))]
      (.mkdirs (.getParentFile file))
      (with-open [ch (java.nio.channels.FileChannel/open
                      (.toPath file)
                      (into-array java.nio.file.OpenOption
                                  [java.nio.file.StandardOpenOption/CREATE
                                   java.nio.file.StandardOpenOption/WRITE]))]
        ;; closing the channel releases the lock
        (.lock ch)
        (f)))))

(defn- open-or-set-aside!
  "Connects to the store of `k`. The database is derived from the project files: one
   that cannot be opened is moved to `<dir>.unreadable-<ms>`, said on stderr, and
   created again. A store held by another process raises `:database/locked`."
  [client [storage system db :as k] own]
  (try
    (connect! client db own)
    (catch Exception e
      (cond
        (locked? e)
        (err/raise :database/locked
                   (str "the database " storage "/" system "/" db " is open in another process")
                   {:storage-dir storage :db db})

        (= :mem storage) (throw e)

        :else
        (let [dir (java.io.File. (str storage "/" system "/" db))
              aside (str dir ".unreadable-" (System/currentTimeMillis))]
          (try (release! client k) (catch Exception _ nil))
          (when-not (.renameTo dir (java.io.File. aside))
            (throw e))
          (binding [*out* *err*]
            (println (str "kimun: the database at " dir " could not be opened (" (ex-message e)
                          "); moved to " aside " and rebuilt")))
          (connect! client db own))))))

(defn exists?
  "True when there is a store on disk for `project` and `branch` under `storage-dir`,
   found without loading Datomic."
  [{:keys [storage-dir project branch] :or {project "kimun" branch "main"}}]
  (and (not= :mem storage-dir)
       (.isDirectory (java.io.File. (str storage-dir "/" project "/" (db-name branch))))))

(defn open
  "Opens the database of `project` and `branch` under `storage-dir` (a path, or
   `:mem`); `schema` replaces that of the graph. Needs the JVM (`require-jvm!`)."
  [{:keys [storage-dir project branch] own :schema :or {project "kimun" branch "main"}}]
  (require-jvm!)
  (let [storage (if (= :mem storage-dir)
                  :mem
                  (.getCanonicalPath (java.io.File. (str storage-dir))))
        k [storage (str project) (db-name branch)]]
    (shielded
     (fn []
       (locking open-monitor
         (let [entry (or (get @stores k)
                        (let [client ((api 'client) {:server-type :datomic-local
                                                     :system (str project)
                                                     :storage-dir storage})]
                          {:client client
                           :conn (with-open-lock k #(open-or-set-aside! client k own))
                           :monitor (Object.)
                           :refs 0}))]
          (swap! stores assoc k (update entry :refs inc))
           {:key k :conn (:conn entry) :monitor (:monitor entry) :closed (atom false)}))))))

(defn close!
  "Closes `conn`; the store is released when its last connection closes."
  [{:keys [key closed]}]
  (when (compare-and-set! closed false true)
    (shielded
     #(locking open-monitor
        (when-let [{:keys [client refs]} (get @stores key)]
          (if (< 1 refs)
            (swap! stores update-in [key :refs] dec)
            (do (swap! stores dissoc key)
                (release! client key)))))))
  nil)

(defn- live
  "The Datomic connection of `conn`."
  [{:keys [closed] :as conn}]
  (when @closed
    (err/raise :database/closed "the database connection is closed" {}))
  (:conn conn))

;; ---------------------------------------------------------------------------
;; Read

(defn db
  "The value of the database now, or as it was at publication `t`."
  ([conn]
   (shielded #(let [v (now (live conn))]
                {:conn conn :value v :t (:t v)})))
  ([conn t]
   (shielded #(let [v ((api 'as-of) (now (live conn)) t)]
                {:conn conn :value v :t t}))))

(defn- find-shape
  "`[query shape]`: the client API only finds relations, so a `:find ?x .` or
   `:find [?x ...]` is rewritten and its result shaped afterwards."
  [query]
  (if-not (vector? query)
    [query identity]
    (let [[head tail] (split-with #(not (#{:in :where :with} %)) (rest query))
          rebuild (fn [found] (vec (concat [:find] found tail)))]
      (cond
        (= '. (second head)) [(rebuild [(first head)]) ffirst]
        (and (vector? (first head)) (= '... (second (first head))))
        [(rebuild [(ffirst head)]) #(vec (map first %))]
        :else [query identity]))))

(defn q
  "Runs the Datalog `query` over the database value `db` and `inputs`."
  [query db & inputs]
  (let [[query shape] (find-shape query)
        value #(if (and (map? %) (contains? % :conn) (contains? % :value)) (:value %) %)]
    (shielded #(shape (q* query (into [(value db)] (map value inputs)))))))

(defn pull
  "Pulls `pattern` for `eid` from the database value `db`."
  [db pattern eid]
  (shielded #((api 'pull) (:value db) pattern eid)))

(defn entities
  "`{eid {attr value}}` of every datom of the database value `db` whose attribute is
   in `attrs`, all of cardinality one; a ref is the eid it points to. It reads the
   indexes, much cheaper than pulling every entity."
  [db attrs]
  (shielded
   (fn []
     (let [datoms (api 'datoms)
           acc (java.util.HashMap.)]
       (doseq [attr attrs]
         (reduce (fn [_ d]
                   (let [e (nth d 0)]
                     (.put acc e (assoc (or (.get acc e) {}) attr (nth d 2))))
                   nil)
                 nil
                 (datoms (:value db) {:index :aevt :components [attr] :limit -1})))
       (into {} acc)))))

(defn with-ops
  "The current database value with `ops` applied to it, writing nothing."
  [{:keys [conn]} ops]
  (shielded #(let [w ((api 'with) ((api 'with-db) (live conn)) {:tx-data (vec ops)})]
               {:conn conn :value (:db-after w) :t (:t (:db-after w))})))

;; ---------------------------------------------------------------------------
;; Publish

(defn- check-strings!
  "Raises `:database/string-too-long` before anything is written."
  [ops]
  (doseq [op ops
          v (if (map? op) (vals op) op)
          :when (and (string? v) (< max-string (count v)))]
    (err/raise :database/string-too-long
               (str "a value of " (count v) " characters does not fit in the database (limit "
                    max-string "): " (subs v 0 80) "…")
               {:length (count v) :limit max-string})))

(def ^:private identities
  [:entity/id :prop/id :rel/name :context/name :member/id :sourcing/id :anchoring/id :blob/id
   :meta/key :schema/key])

(defn- phase
  "When `op` goes in a publication of several transactions: what is taken out, then
   the entities, then the propositions that point to them, then the rest."
  [op]
  (cond (not (map? op)) 0
        (:prop/r op) 2
        (:entity/id op) 1
        :else 3))

(defn- in-one-tx
  "`ops` rewritten for a single transaction: maps naming the same entity share a
   tempid, and lookup refs to entities created here point to it."
  [ops]
  (let [names (fn [m] (keep #(when-let [v (get m %)] [% v]) identities))
        temp (reduce (fn [acc m]
                       (let [ns* (names m)
                             id (or (some acc ns*) (pr-str (first ns*)))]
                         (reduce #(assoc %1 %2 id) acc ns*)))
                     {}
                     (filter map? ops))
        ref (fn [v] (if (vector? v) (get temp v v) v))]
    (mapv (fn [op]
            (if (map? op)
              (assoc (update-vals op ref) :db/id (some temp (names op)))
              op))
          ops)))

(defn- retraction-ops
  "Ops that take out the `:observed` propositions whose source is one of `files`,
   with their anchorings and sourcings. The entity stays: other propositions may
   point to it."
  [value files]
  (when (seq files)
    (let [props (q* '[:find (pull ?p [:prop/id :prop/r :prop/a :prop/b :prop/context
                                      :prop/source :prop/seq :prop/why :prop/fingerprint
                                      :prop/reason :prop/replaces :prop/rev :prop/also-at-empty?
                                      :proposition/how :proposition/by])
                      :in $ [?f ...]
                      :where [?s :anchor/path ?f] [?p :prop/source ?s] [?p :proposition/how :observed]]
                    [value (vec files)])
          ids (mapv (comp :prop/id first) props)]
      (concat
       (for [[m] props
             a (keys (dissoc m :prop/id))]
         [:db/retract [:prop/id (:prop/id m)] a])
       (when (seq ids)
         (for [hung '[[:find ?a :in $ [?id ...] :where [?p :prop/id ?id] [?a :anchoring/prop ?p]]
                      [:find ?s :in $ [?id ...] :where [?p :prop/id ?id] [?s :sourcing/prop ?p]]]
               [e] (q* hung [value ids])]
           [:db/retractEntity e]))))))

(defn transact!
  "Writes `tx` in one transaction, without the marks of a publication."
  [conn tx]
  (shielded #(do (transact* (live conn) tx) nil)))

(defn publish!
  "Writes one publication on `conn`: retracts what was observed in `:retract-files`,
   applies `:ops` and records `:head`, `:files-root` and `:rules` on the
   transaction. Raises `:database/conflict` when `:basis` is given and the database
   moved since. Returns `{:t publication}`.

   A publication too big for one transaction is written in several, entities first,
   marked `publishing` until the last one."
  [conn {:keys [basis head files-root rules retract-files ops]}]
  (check-strings! ops)
  (shielded
   #(locking (:monitor conn)
      (let [c (live conn)
            value (now c)]
        (when (and basis (not= basis (:t value)))
          (err/raise :database/conflict "the database was published by someone else"
                     {:basis basis :t (:t value)}))
        (let [ops (vec (concat (retraction-ops value retract-files) ops))
              marker (cond-> {:db/id "datomic.tx"}
                       head (assoc :pub/head head)
                       files-root (assoc :pub/files-root files-root)
                       rules (assoc :pub/rules rules))
              state (fn [s] {:meta/key "state" :meta/value s})
              tail (cond-> [(state "complete")] (< 1 (count marker)) (conj marker))
              report
              (if (<= (count ops) max-tx-items)
                (transact* c (into (in-one-tx ops) tail))
                (do
                  (transact* c [(state "publishing")])
                  (doseq [[_ group] (sort-by key (group-by phase ops))
                          batch (partition-all max-tx-items group)]
                    (transact* c (in-one-tx batch)))
                  (transact* c tail)))]
          {:t (:t (:db-after report))})))))

(defn complete?
  "True when the database holds a publication written to its end."
  [db]
  (= "complete" (ffirst (q '[:find ?v :where [?m :meta/key "state"] [?m :meta/value ?v]] db))))
