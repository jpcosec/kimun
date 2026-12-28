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

(def ^:private tx-room
  "Datoms a transaction is given at most: Datomic Local refuses one of about 10^5
   (`Tx too large`)."
  50000)

(def ^:private wipe-room
  "Entities taken out per transaction when a load starts over."
  2000)

(def ^:private head-key
  "The name of the head: a database is of one project and branch, and has one."
  "published")

(def ^:private schema-version
  "Of the schema of the graph. A database of another version is set aside and made
   again (`open-or-set-aside!`): what it held is derived from the project files."
  3)

(def ^:private schema
  (vec
   (for [[ident type & flags]
         [[:schema/key :string :identity] [:schema/version :long]
          ;; the head says which publication is the last one written to its end
          [:head/key :string :identity] [:head/t :long] [:head/batch :string]
          ;; what a publication says of itself, on its transaction
          [:pub/batch :string :value] [:pub/head :string] [:pub/files-root :string] [:pub/rules :string]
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
       (some #{:identity} flags) (assoc :db/unique :db.unique/identity)
       (some #{:value} flags) (assoc :db/unique :db.unique/value)))))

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
                         (transact* conn [{:schema/key "version" :schema/version schema-version}
                                          {:head/key head-key}]))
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

(defn- move-aside!
  "Moves the database of `k` to `<dir>.unreadable-<ms>`, or nil when it cannot."
  [[storage system db] why]
  (let [dir (java.io.File. (str storage "/" system "/" db))
        aside (str dir ".unreadable-" (System/currentTimeMillis))]
    (when (.renameTo dir (java.io.File. aside))
      (binding [*out* *err*]
        (println (str "kimun: the database at " dir " could not be read (" why
                      "); moved to " aside " and rebuilt")))
      aside)))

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
        (do (try (release! client k) (catch Exception _ nil))
            (when-not (move-aside! k (ex-message e))
              (throw e))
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

(defn set-aside!
  "Closes `conn`, for all who hold its database, and moves what is on disk to
   `<dir>.unreadable-<ms>`, saying `why` on stderr: the next `open` starts an empty one."
  [{[storage :as k] :key closed :closed} why]
  (when (compare-and-set! closed false true)
    (shielded
     #(locking open-monitor
        (when-let [{:keys [client]} (get @stores k)]
          (swap! stores dissoc k)
          (release! client k)
          (when-not (or (= :mem storage) (move-aside! k why))
            (err/raise :store/corrupt (str "the database cannot be read (" why ") nor moved aside") {}))))))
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
  "The attributes that name what a publication writes."
  [:anchoring/id :sourcing/id :member/id :prop/id :blob/id :entity/id :rel/name :context/name])

(defn- in-one-tx
  "`ops` rewritten for a single transaction: maps naming the same entity share a
   tempid, and lookup refs to entities created in it point to it."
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

(defn- size
  "About how many datoms `op` writes."
  [op]
  (if (map? op) (count op) 1))

(defn- by-room
  "`ops`, in their order, cut into transactions of `tx-room` datoms at most."
  [ops]
  (loop [ops (seq ops), n 0, tx [], out []]
    (if-not ops
      (cond-> out (seq tx) (conj tx))
      (let [k (size (first ops))]
        (if (and (seq tx) (< tx-room (+ n k)))
          (recur ops 0 [] (conj out tx))
          (recur (next ops) (+ n k) (conj tx (first ops)) out))))))

(defn- held
  "The eids of everything publications wrote in `value`, what points before what is
   pointed to."
  [value]
  (vec (distinct (for [attr identities
                       d ((api 'datoms) value {:index :aevt :components [attr] :limit -1})]
                   (nth d 0)))))

(defn- head-of
  "`{:t :batch}` of the last publication written to its end in `value`, or nil."
  [value]
  (when-let [[t batch] (first (q* '[:find ?t ?b :in $ ?k
                                    :where [?h :head/key ?k] [?h :head/t ?t] [?h :head/batch ?b]]
                                  [value head-key]))]
    {:t t :batch batch}))

(defn- accepted
  "`{:t :batch}` of the publication `batch` when `value` holds it, or nil."
  [value batch]
  (when-let [t (ffirst (q* '[:find ?t :in $ ?b :where [?tx :pub/batch ?b] [_ :head/t ?t ?tx true]]
                           [((api 'history) value) batch]))]
    {:t t :batch batch}))

(defn- refused
  "Why Datomic refused a transaction that threw `t`: `:conflict` when the head was
   not the expected one or the batch is already there, `:too-large`, or nil."
  [t]
  (let [chain (take-while some? (iterate ex-cause t))]
    (cond
      (some #(or (= :db.error/cas-failed (:db/error (ex-data %)))
                 (and (= :db.error/unique-conflict (:db/error (ex-data %)))
                      (str/includes? (str (ex-message %)) ":pub/batch")))
            chain)
      :conflict
      (some #(str/includes? (str (ex-message %)) "Tx too large") chain) :too-large)))

(defn transact!
  "Writes `tx` in one transaction, without the marks of a publication."
  [conn tx]
  (shielded #(do (transact* (live conn) tx) nil)))

(defn head
  "`{:t :batch}` of the last publication of `conn` written to its end, or nil when
   there is none. The database as it was then is `(db conn t)`."
  [conn]
  (shielded #(head-of (now (live conn)))))

;; ---------------------------------------------------------------------------
;; The publications there are

(defn publications
  "The publications of `conn` written to their end, oldest first: `{:n :t :batch
   :at :head :files-root :rules}`, `:n` counting from 1, `:at` the instant it was
   written and the last three as it said them, when it did. They start when this
   database was made: one set aside and made again keeps none of the earlier."
  [conn]
  (shielded
   #(let [value (now (live conn))
          said (fn [attr]
                 (into {} (q* [:find '?tx '?v :where ['?tx attr '?v]] [value])))
          heads (said :pub/head)
          roots (said :pub/files-root)
          rules (said :pub/rules)]
      (->> (q* '[:find ?t ?tx ?b ?at
                 :where [_ :head/t ?t ?tx true] [?tx :pub/batch ?b] [?tx :db/txInstant ?at]]
               [((api 'history) value)])
           sort
           (map-indexed (fn [i [t tx batch at]]
                          (cond-> {:n (inc i) :t t :batch batch :at at}
                            (heads tx) (assoc :head (heads tx))
                            (roots tx) (assoc :files-root (roots tx))
                            (rules tx) (assoc :rules (rules tx)))))
           vec))))

(def ^:private said-of-a-proposition
  "The attributes whose datoms say something of a proposition: `[own hung]`, those
   of its entity and, by the ref to it, those of what hangs from it."
  [#{"prop" "proposition"} {"anchoring" :anchoring/prop "sourcing" :sourcing/prop}])

(defn touched
  "The `:prop/id` of every proposition of which something was written after
   publication `from` and up to publication `to` (both `:t`; `from` nil: since the
   database was made): of itself, of where it is said or of the files it was read
   from. It is read from the transactions of those publications and from the
   history, so it names the ones that are no longer there; one written again as it
   was is named too."
  [conn from to]
  (shielded
   #(let [c (live conn)
          history ((api 'history) (now c))
          [own hung] said-of-a-proposition
          kind (into {} (keep (fn [[a ident]]
                                (when-let [k (or (when (own (namespace ident)) :own)
                                                 (get hung (namespace ident)))]
                                  [a k])))
                     (q* '[:find ?a ?ident :where [?a :db/ident ?ident]] [history]))
          by-kind (reduce (fn [acc d]
                            (if-let [k (kind (nth d 1))]
                              (update acc k (fnil conj #{}) (nth d 0))
                              acc))
                          {}
                          (mapcat :data ((api 'tx-range) c {:start (inc (or from 0)) :end (inc to) :limit -1})))
          ;; the owner of what hangs, whenever it was said
          owners (fn [attr es]
                   (when (seq es)
                     (into #{} (keep (fn [d] (when (es (nth d 0)) (nth d 2))))
                           ((api 'datoms) history {:index :aevt :components [attr] :limit -1}))))
          props (reduce into (or (:own by-kind) #{})
                        (for [[attr es] (dissoc by-kind :own)] (owners attr es)))]
      (if (empty? props)
        #{}
        (into #{} (keep (fn [d] (when (props (nth d 0)) (nth d 2))))
              ((api 'datoms) history {:index :aevt :components [:prop/id] :limit -1}))))))

(defn publish!
  "Writes one publication on `conn`: `:ops`, with `:batch` (made up when missing),
   `:head`, `:files-root` and `:rules` on its transaction, which also moves the head
   from `:basis`, the `:t` of the publication it was made over (nil: none), to
   itself. Returns `{:t publication :batch batch}`.

   It is one transaction, and the head is compared inside it (`:db/cas`): over
   another head it raises `:database/conflict` and writes nothing. A `:batch`
   already written returns that publication and writes nothing.

   Only a load of everything is written in several transactions, when it does not
   fit in one: the first publication, or one with `:whole?`, whose `:ops` say all
   there is. What was there is taken out, `:ops` go in their order, each after
   what it points to, and the last transaction moves the head, so `(db conn t)` of
   `head` never shows it half written. A publication over one that was cut off, or
   that does not fit in a transaction, raises `:database/needs-whole`."
  [conn {:keys [basis batch whole? head files-root rules ops]}]
  (check-strings! ops)
  (shielded
   #(locking (:monitor conn)
      (let [c (live conn)
            value (now c)
            batch (or batch (str (random-uuid)))
            at (head-of value)
            stale (delay (held value))
            ;; nothing was written since the last publication
            clean? (if at (= (:t value) (:t at)) (empty? @stale))
            conflict (fn [] (err/raise :database/conflict "the database was published by someone else"
                                       {:basis basis :t (:t (head-of (now c)))}))
            move (fn [tx]
                   ;; the monitor makes the next `t` known; the head moves to it
                   (let [t (inc (:t (now c)))
                         marker (cond-> {:db/id "datomic.tx" :pub/batch batch}
                                  head (assoc :pub/head head)
                                  files-root (assoc :pub/files-root files-root)
                                  rules (assoc :pub/rules rules))
                         report (transact* c (into (vec tx)
                                                   [marker
                                                    {:head/key head-key :head/batch batch}
                                                    [:db/cas [:head/key head-key] :head/t basis t]]))]
                     (when (not= t (:t (:db-after report)))
                       (throw (ex-info "the database was written outside its publications" {:t t})))
                     {:t t :batch batch}))]
        (or (accepted value batch)
            (try
              (when (not= basis (:t at))
                (conflict))
              (cond
                (not (or whole? (nil? basis)))
                (do (when-not clean?
                      (err/raise :database/needs-whole
                                 "a load of the database was cut off: it has to be written whole" {}))
                    (move (in-one-tx ops)))

                (and clean? (nil? basis) (<= (reduce + (map size ops)) tx-room))
                (move (in-one-tx ops))

                :else
                (do (doseq [es (partition-all wipe-room @stale)]
                      (transact* c (mapv (fn [e] [:db/retractEntity e]) es)))
                    (doseq [tx (by-room ops)]
                      (transact* c (in-one-tx tx)))
                    (move [])))
              (catch Exception e
                (case (refused e)
                  :conflict (or (accepted (now c) batch) (conflict))
                  :too-large (err/raise :database/needs-whole
                                        "the publication does not fit in one transaction" {})
                  (throw e)))))))))
