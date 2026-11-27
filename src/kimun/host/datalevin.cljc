(ns kimun.host.datalevin
  "Ring 1 host adapter for the Datalevin Babashka pod (`huahaiy/datalevin`):
   discovers a bundled/cached `dtlv` executable offline (never spawning the pod
   at namespace load time), opens durable LMDB connections with Kimun's
   Datomic schema (`kimun.kernel.datalog/kimun-schema`), and executes
   transactions, Datalog queries, and `pull` lookups."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.datalog :as datalog]
            [kimun.kernel.err :as err]
            #?(:clj [babashka.pods :as pods])))

(def pod-version
  "Default version of the `huahaiy/datalevin` Babashka pod."
  "1.2.10")

(def pod-coord
  "Pod registry coordinate for Datalevin."
  'huahaiy/datalevin)

(def ^:private exe-name
  "Platform executable name of the Datalevin pod binary."
  (if (str/includes? (str/lower-case (str (System/getProperty "os.name"))) "windows")
    "dtlv.exe"
    "dtlv"))

(def ^:private loaded-vars
  "Atom caching `ns-publics` of `pod.huahaiy.datalevin` so calls work even inside
   sandboxed `sci` evaluation contexts."
  (atom nil))

(defn- bb-executable
  "Path of the running Babashka binary, or nil."
  []
  (or #?(:clj (try (let [cmd (slurp "/proc/self/cmdline")
                         s (subs cmd 0 (max 0 (str/index-of cmd "\u0000")))]
                     (when-not (str/blank? s) s))
                   (catch Exception _ nil))
         :cljs nil)
      (some-> (fs/which "bb") str)))

(defn- cached-pod-files
  "Existing `dtlv` binaries under `~/.babashka/pods/repository/huahaiy/datalevin`."
  []
  (let [home (System/getProperty "user.home")
        base (when-not (str/blank? home)
               (fs/path home ".babashka" "pods" "repository" "huahaiy" "datalevin"))]
    (when (and base (fs/directory? base))
      (let [preferred (fs/path base pod-version)
            hits (concat
                  (when (fs/directory? preferred)
                    (fs/glob preferred (str "**/" exe-name)))
                  (fs/glob base (str "**/" exe-name)))]
        (distinct (map str (filter fs/regular-file? hits)))))))

(defn- candidates
  "Discovery order for `dtlv`: `$KIMUN_DATALEVIN_POD`, bundled `<bb>/../lib/`,
   then cached `~/.babashka/pods` binaries."
  []
  (let [env (System/getenv "KIMUN_DATALEVIN_POD")
        bb (bb-executable)]
    (concat
     (when-not (str/blank? env) [env])
     (when bb [(str (fs/path (fs/parent bb) ".." "lib" exe-name))])
     (cached-pod-files))))

(defn pod-file
  "Existing path to the Datalevin `dtlv` pod executable, or nil when absent."
  []
  (first (filter #(and % (fs/regular-file? %)) (candidates))))

(defn- resolve-pod-vars!
  "Loads the Datalevin pod via local `pod-file` (or registry download when
   `download?` is true) and caches `ns-publics` of `pod.huahaiy.datalevin`."
  [download?]
  (or @loaded-vars
      #?(:clj
         (if (find-ns 'pod.huahaiy.datalevin)
           (reset! loaded-vars (ns-publics 'pod.huahaiy.datalevin))
           (let [local (pod-file)]
             (cond
               local
               (do (pods/load-pod local)
                   (require 'pod.huahaiy.datalevin)
                   (reset! loaded-vars (ns-publics 'pod.huahaiy.datalevin)))

               download?
               (do (pods/load-pod pod-coord pod-version)
                   (require 'pod.huahaiy.datalevin)
                   (reset! loaded-vars (ns-publics 'pod.huahaiy.datalevin)))

               :else nil)))
         :cljs nil)))

(defn available?
  "True when a local/cached Datalevin pod binary is discoverable and loads
   without network access."
  []
  (try
    (boolean (resolve-pod-vars! false))
    (catch #?(:clj Throwable :cljs :default) _
      false)))

(defn ensure-pod!
  "Ensures the Datalevin pod is loaded and returns its cached public vars map.
   Pass `{:download? true}` to download `pod-version` from pod-registry if no
   local binary is present; otherwise raises `:datalevin/unavailable`."
  ([] (ensure-pod! {}))
  ([{:keys [download?]}]
   (or (resolve-pod-vars! (boolean download?))
       (err/raise :datalevin/unavailable
                  "Datalevin pod binary not found locally (set KIMUN_DATALEVIN_POD or install huahaiy/datalevin)"
                  {:version pod-version
                   :checked-candidates (vec (candidates))}))))

(defn- pod-var
  "Resolves function `sym` from cached `pod.huahaiy.datalevin` public vars."
  [sym opts]
  (let [vars (ensure-pod! opts)]
    (or (get vars sym)
        (err/raise :datalevin/missing-fn
                   (str "Datalevin pod does not expose `" sym "`")
                   {:var sym}))))

(defn- call
  "Invokes function `sym` in `pod.huahaiy.datalevin` with `args`."
  [sym args & [opts]]
  (apply (pod-var sym opts) args))

(defn open-conn
  "Opens (or creates) a Datalevin connection merged with
   `kimun.kernel.datalog/kimun-schema` and optional `extra-schema`. When `dir` is
   nil/blank, opens an ephemeral in-memory pod connection (`create-conn`); when
   `dir` is given, opens a durable LMDB store at `dir` (`get-conn`)."
  ([] (open-conn nil nil {}))
  ([dir] (open-conn dir nil {}))
  ([dir extra-schema] (open-conn dir extra-schema {}))
  ([dir extra-schema opts]
   (let [schema (cond-> datalog/kimun-schema
                  (map? extra-schema) (merge extra-schema))]
     (if (and dir (not (str/blank? (str dir))))
       (do (fs/create-dirs dir)
           (call 'get-conn [(str dir) schema] opts))
       (call 'create-conn [nil schema] opts)))))

(defn close-conn
  "Closes Datalevin connection `conn` when non-nil and still open."
  [conn]
  (when (and conn (available?))
    (when-not (call 'closed? [conn])
      (call 'close [conn]))))

(defn db-of
  "Returns a point-in-time Datalevin DB value when passed a connection, or `x`
   unchanged if `x` is already a DB value (Datalevin pod `q` returns empty set on
   a raw conn instead of throwing)."
  [conn-or-db]
  (if (call 'conn? [conn-or-db])
    (call 'db [conn-or-db])
    conn-or-db))

(defn transact!
  "Transacts Datomic/Datalevin `tx-data` into `conn`."
  [conn tx-data]
  (when (seq tx-data)
    (call 'transact! [conn (vec tx-data)])))

(defn sync-kernel-db!
  "Projects immutable `kdb` (`kimun.kernel.db`) into Datomic tx-data via
   `kimun.kernel.datalog/db->tx-data` and transacts it into Datalevin `conn`."
  ([conn kdb] (sync-kernel-db! nil conn kdb))
  ([host conn kdb]
   (let [tx (datalog/db->tx-data host kdb)]
     (transact! conn tx)
     (count tx))))

(defn q
  "Runs a Datomic Datalog query `query` against Datalevin `conn-or-db` (unwrapping
   connections via `db-of`) and optional `:in` `inputs`."
  [query conn-or-db & inputs]
  (apply (pod-var 'q {}) query (db-of conn-or-db) inputs))

(defn pull
  "Runs Datalevin `pull` on `eid` (entity ID or lookup ref) against `conn-or-db`."
  [conn-or-db pattern eid]
  (call 'pull [(db-of conn-or-db) pattern eid]))

(defn schema
  "Returns the active schema map of Datalevin `conn`."
  [conn]
  (call 'schema [conn]))
