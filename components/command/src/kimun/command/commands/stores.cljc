(ns kimun.command.commands.stores
  "Store-free CLI group for anchor freshness, Sostén health, and git change
   monitoring (`seen`, `changed`, `sense`, `health`, `heartbeat`) over `.kimun/seen.edn`,
   `kimun.git.core`, and the read-only Kernel SDK (`anchors`, `certainty`,
   `consequences`)."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [kimun.errors.interface.errors :as errors]
            [kimun.envelope.interface :as env]
            [kimun.kernel.interface.err :as err]
            [kimun.detector.interface :as detector]
            [kimun.host.interface :as host]
            [kimun.project-session.interface :as project-session]
            [kimun.seen.interface :as ops-stores]))

(defn seen
  "`stores seen [--set COMMIT]`: reads or updates `<store>/seen.edn` (`kimun.git.pointer`).
   Without `--set`: `{:commit sha-or-nil :head head :behind bool}`. With `--set COMMIT`:
   atomically writes `seen.edn` and returns `{:previous prev :commit sha :head head :behind bool}`."
  [args opts {:keys [env cwd]}]
  (let [root (project-session/project-root (or cwd "."))
        sdir (ops-stores/seen-dir root opts env)
        setv (:set opts)]
    (when (or (seq args) (> (count setv) 1))
      (err/raise :cli/usage "`stores seen` takes no positional argument and at most one --set COMMIT"
                 {:group "stores" :subcommand "seen"}))
    (env/ok "stores seen" {:data (if setv
                                   (ops-stores/set-pointer! root sdir (first setv))
                                   (ops-stores/pointer root sdir))})))

(defn changed
  "`stores changed [--since COMMIT]`: lists files changed in git since COMMIT
   (default: `seen.edn` pointer) together with Sostén anchor rows for each path."
  [_args opts {:keys [env cwd]}]
  (let [since (:since opts)
        _ (when-not (or (nil? since) (and (string? since) (seq since)))
            (err/raise :cli/usage "`stores changed --since` needs a COMMIT" {:group "stores" :subcommand "changed"}))
        root (project-session/project-root (or cwd "."))
        sdir (ops-stores/seen-dir root opts env)]
    (env/ok "stores changed" {:data (ops-stores/changed-data (:sdk opts) root sdir since)})))

(defn sense
  "`stores sense [--once] [--full]`: read-only Sostén observation combining
   `(certainty)`, `(consequences)`, and git/anchor changes since baseline."
  [_args opts {:keys [env cwd]}]
  (let [root (project-session/project-root (or cwd "."))
        sdir (ops-stores/seen-dir root opts env)]
    (env/ok "stores sense" {:data (ops-stores/sense (:sdk opts) root sdir)})))

(defn health
  "`stores health [--full]`: Sostén anchor health verdict `{:verdict :status
   :moved :loose :missing}` (`needs-human` when any anchor fails to resolve,
   `degraded` when any supported node is `:moved` or `:loose`, else `ok`)."
  [args opts {:keys [cwd]}]
  (when (seq args)
    (err/raise :cli/usage "`stores health` takes no positional arguments"
               {:group "stores" :subcommand "health" :args (vec args)}))
  (env/ok "stores health" {:data (detector/health (:sdk opts) cwd)}))

(defn- parse-interval
  "Parses `--interval SECONDS` (default 30, allowed 0.1..86400) to milliseconds, or nil."
  [raw]
  (cond
    (nil? raw) 30000
    (number? raw) (when (<= 0.1 raw 86400.0) (long (* 1000.0 (double raw))))
    (string? raw) (try
                    (let [v (Double/parseDouble (str/trim raw))]
                      (when (<= 0.1 v 86400.0) (long (* 1000.0 v))))
                    (catch Exception _ nil))
    :else nil))

(defn- parse-beats
  "Parses `--beats N` to positive integer or nil when absent, or `:invalid`."
  [raw]
  (cond
    (nil? raw) nil
    (integer? raw) (if (pos? raw) (long raw) :invalid)
    (string? raw) (try
                    (let [n (Long/parseLong (str/trim raw))]
                      (if (pos? n) n :invalid))
                    (catch Exception _ :invalid))
    :else :invalid))

(defn- emit-line!
  "Writes compact JSON line `record` to stdout and returns false on closed pipe."
  [record]
  (try
    (println (json/generate-string record))
    (flush)
    (not (.checkError System/out))
    (catch java.io.IOException _ false)))

(defn- guard
  "Runs one observation `thunk`: `{:value v}`, or `{:error e}` as the error contract reports it."
  [thunk]
  (let [value (atom nil)
        res (errors/wrap #(do (reset! value (thunk)) (env/ok "stores sense" {})))]
    (if (:ok res) {:value @value} {:error (:error res)})))

(defn heartbeat
  "`stores heartbeat [--interval SECONDS] [--beats N] [--full]`: repeats resident
   detector observations as NDJSON (`started`, `beat`|`error`, `stopped`) with
   `{:streamed true}` metadata."
  [_args opts {:keys [env cwd service]}]
  (let [interval-ms (or (parse-interval (:interval opts))
                        (err/raise :cli/usage
                                   (str "--interval needs seconds between 0.1 and 86400, got `" (:interval opts) "`")
                                   {:option "interval" :value (:interval opts)}))
        beats (let [b (parse-beats (:beats opts))]
                (if (= :invalid b)
                  (err/raise :cli/usage
                             (str "--beats needs a positive integer, got `" (:beats opts) "`")
                             {:option "beats" :value (:beats opts)})
                  b))
        root (project-session/project-root (or cwd "."))
        sdir (ops-stores/seen-dir root opts env)
        full? (boolean (:full opts))
        data (detector/run-heartbeat! {:sdk (:sdk opts) :root root :sdir sdir
                                       :interval-ms interval-ms :beats beats :full? full?
                                       :emit! emit-line!
                                       :guard (fn [thunk] (host/in-turn service #(guard thunk)))
                                       :turn (fn [thunk] (host/in-turn service thunk))})]
    (with-meta (env/ok "stores heartbeat" {:data data})
      {:streamed true})))

(def spec
  "Options of the `stores` group."
  {:set {:ref "COMMIT" :desc "Commit to record in seen.edn (stores seen)" :coerce [:string]}
   :since {:ref "COMMIT" :desc "Commit to compare the working tree with (stores changed; default: pointer)"}
   :full {:desc "Inspect every node/anchor without scope filtering (stores sense, health, heartbeat); doctor: one finding per case" :coerce :boolean}
   :once {:desc "Make single observation explicit (stores sense; no daemon)" :coerce :boolean}
   :interval {:ref "SECONDS" :desc "Seconds between observations (stores heartbeat; default 30, minimum 0.1)"}
   :beats {:ref "N" :desc "Stop after N observations (stores heartbeat; default: until interrupted)"}})

(def commands
  "Subcommand name -> handler fn."
  {"seen" seen
   "changed" changed
   "sense" sense
   "health" health
   "heartbeat" heartbeat})

(defn dispatch
  "Runs subcommand `sub` of `stores` (`seen`, `changed`, `sense`, `health`, or `heartbeat`)."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (env/failure :cli/usage
                 (str (if sub (str "unknown subcommand `stores " sub "`") "missing subcommand for `stores`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "stores" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
