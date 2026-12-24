(ns kimun.command.code-mode-worker
  "Subprocess worker entry point for `kimun code eval` (`bb -cp ... -m
   kimun.command.code-mode-worker`): reads one EDN request `{:code :cwd :env :sdk :socket
   :eval}` from stdin, wires the 11 read-only `sdk/*` adapters over the commands, asked of the
   service at `:socket` or, without one, run here by `kimun.command.core/run`,
   evaluates via `kimun.face.code-mode/eval-code`, and prints one EDN
   result envelope to stdout."
  (:require [kimun.host.interface :as host]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.command.errors :as errors]
            [kimun.envelope.interface :as env]
            [kimun.base.interface.err :as err]
            [kimun.service-link.interface :as link]
            [kimun.code-mode.interface.code-mode :as code-mode]))

(defn- opt-val
  "Fetches `k` from `opts` supporting keyword, string, and underscore variants."
  [opts k]
  (when (map? opts)
    (let [n (name k)
          u (str/replace n "-" "_")]
      (cond
        (contains? opts k) (get opts k)
        (contains? opts n) (get opts n)
        (contains? opts (keyword u)) (get opts (keyword u))
        (contains? opts u) (get opts u)
        :else nil))))

(defn- parse-files
  "Extracts and validates `:files` from `opts` (a map or sequential of paths)."
  [fn-name opts]
  (let [raw (cond
              (nil? opts) nil
              (sequential? opts) opts
              (map? opts) (opt-val opts :files)
              :else (err/raise :code-mode/eval
                               (str fn-name " expects an options map, got " (pr-str opts))
                               {:fn fn-name}))]
    (when (some? raw)
      (when-not (and (sequential? raw) (every? string? raw))
        (err/raise :code-mode/eval
                   (str fn-name " :files must be a sequence of path strings")
                   {:fn fn-name :files raw}))
      (vec raw))))

(defn- parse-bool
  "Validates optional boolean option `k` from `opts`."
  [fn-name opts k]
  (let [v (opt-val opts k)]
    (when (some? v)
      (when-not (boolean? v)
        (err/raise :code-mode/eval
                   (str fn-name " :" (name k) " must be a boolean")
                   {:fn fn-name :option k}))
      v)))

(defn- parse-opt-string
  "Validates optional non-blank string option `k` from `opts`."
  [fn-name opts k]
  (let [v (opt-val opts k)]
    (when (some? v)
      (when-not (and (string? v) (not (str/blank? v)))
        (err/raise :code-mode/eval
                   (str fn-name " :" (name k) " must be a non-empty string")
                   {:fn fn-name :option k}))
      v)))

(defn- check-map-opts!
  "Ensures `opts` is nil or a map for functions that do not take a file seq directly."
  [fn-name opts]
  (when (and (some? opts) (not (map? opts)))
    (err/raise :code-mode/eval
               (str fn-name " expects an options map, got " (pr-str opts))
               {:fn fn-name})))

(defn- req-string
  "Validates required string argument `v` (allowing symbols for `term`)."
  [fn-name arg-name v allow-symbol?]
  (let [s (if (and allow-symbol? (symbol? v)) (str v) v)]
    (when-not (and (string? s) (not (str/blank? s)))
      (err/raise :code-mode/eval
                 (str fn-name " requires a non-empty " arg-name " string")
                 {:fn fn-name :arg arg-name}))
    s))

(defn- run-on-root-thread
  "Runs `f` on a fresh daemon thread without SCI's dynamic bindings so Babashka
   host code (e.g. `proxy` in `kimun.host.lazy`) sees the root runtime context."
  [f]
  (let [p (promise)]
    (doto (Thread. (fn []
                     (deliver p (try {:val (f)}
                                     (catch Throwable t {:err t}))))
                   "kimun-sdk-host-call")
      (.setDaemon true)
      (.start))
    (let [{:keys [val err]} @p]
      (if err (throw err) val))))

(defn- local-envelope
  "The envelope of CLI command `argv` run in this process."
  [env cwd sdk argv]
  ;; resolved on that thread too: on this one Babashka looks it up in the evaluated code
  (:envelope (run-on-root-thread
              #((requiring-resolve 'kimun.command.core/run) argv env cwd {:sdk sdk}))))

(defn- service-envelope
  "The envelope of CLI command `argv` as the service of `service` (`{:socket :eval}`) answers it."
  [{:keys [socket] :as service} env cwd argv]
  (let [resp (link/send-request socket {:op "run" :argv (vec argv) :env env :cwd cwd
                                        :call true :eval (:eval service)})]
    (if-let [out (:output resp)]
      (edn/read-string {:default (fn [_ v] v)} out)
      (err/raise :code-mode/eval (str "the service did not answer " (str/join " " argv)
                                      (when-let [why (:error resp)] (str ": " why)))
                 {:argv (vec argv)}))))

(defn- call-cli!
  "Runs read-only CLI command `argv`; returns `:data` or raises `:code-mode/eval` carrying
   `:sdk-error`. `target` is `{:sdk sym}` to run it here, or `{:socket :eval}` to ask the
   service."
  [env cwd target argv]
  (let [envelope (if (:socket target)
                   (service-envelope target env cwd argv)
                   (local-envelope env cwd (:sdk target) argv))]
    (if (:ok envelope)
      (:data envelope)
      (let [{:keys [type message data]} (:error envelope)]
        (err/raise :code-mode/eval
                   (or message (str "kimun command failed: " (str/join " " argv)))
                   {:sdk-error {:type type :message message :data data :exit (:exit envelope)}})))))

(defn sdk-fns-for
  "Builds the map of the 11 read-only `sdk/*` adapter functions bound to `env`, `cwd` and `target`
   (`call-cli!`)."
  [env cwd target]
  (let [about-impl
        (fn [term opts]
          (check-map-opts! "sdk/about" opts)
          (let [t (req-string "sdk/about" "term" term true)
                exact? (parse-bool "sdk/about" opts :exact)
                files (parse-files "sdk/about" opts)
                argv (cond-> ["declare" "about"]
                       exact? (conj "--exact")
                       true (conj "--")
                       true (conj t)
                       (seq files) (into files))]
            (call-cli! env cwd target argv)))
        about-path-impl
        (fn [path opts]
          (check-map-opts! "sdk/about-path" opts)
          (let [p (req-string "sdk/about-path" "path" path false)
                files (parse-files "sdk/about-path" opts)
                argv (cond-> ["declare" "about" "--path" p]
                       (seq files) (-> (conj "--") (into files)))]
            (call-cli! env cwd target argv)))]
    {:catalog (fn [] code-mode/catalog)
     :read (fn
             ([] (call-cli! env cwd target ["declare" "read"]))
             ([opts]
              (let [files (parse-files "sdk/read" opts)
                    declared-only? (parse-bool "sdk/read" opts :declared-only)
                    argv (cond-> ["declare" "read"]
                           declared-only? (conj "--declared-only")
                           (seq files) (-> (conj "--") (into files)))]
                (call-cli! env cwd target argv))))
     :anchors (fn
                ([] (call-cli! env cwd target ["declare" "anchors"]))
                ([opts]
                 (let [files (parse-files "sdk/anchors" opts)
                       since (parse-opt-string "sdk/anchors" opts :since)
                       argv (cond-> ["declare" "anchors"]
                              since (into ["--since" since])
                              (seq files) (-> (conj "--") (into files)))]
                   (call-cli! env cwd target argv))))
     :terms (fn
              ([] (call-cli! env cwd target ["declare" "terms"]))
              ([opts]
               (let [files (parse-files "sdk/terms" opts)
                     argv (cond-> ["declare" "terms"]
                            (seq files) (-> (conj "--") (into files)))]
                 (call-cli! env cwd target argv))))
     :about (fn
              ([term] (about-impl term {}))
              ([term opts] (about-impl term opts)))
     :about-path (fn
                   ([path] (about-path-impl path {}))
                   ([path opts] (about-path-impl path opts)))
     :members (fn [pattern]
                (let [pat (req-string "sdk/members" "pattern" pattern false)]
                  (call-cli! env cwd target ["declare" "members" "--" pat])))
     :changed (fn
                ([] (call-cli! env cwd target ["stores" "changed"]))
                ([opts]
                 (check-map-opts! "sdk/changed" opts)
                 (let [since (parse-opt-string "sdk/changed" opts :since)
                       argv (cond-> ["stores" "changed"]
                              since (into ["--since" since]))]
                   (call-cli! env cwd target argv))))
     :seen (fn [] (call-cli! env cwd target ["stores" "seen"]))
     :grep (fn
              ([pattern] (let [p (req-string "sdk/grep" "pattern" pattern false)]
                           (call-cli! env cwd target ["grep" "--" p])))
              ([pattern opts]
               (check-map-opts! "sdk/grep" opts)
               (let [p (req-string "sdk/grep" "pattern" pattern false)
                     literal? (parse-bool "sdk/grep" opts :literal)
                     ignore-case? (parse-bool "sdk/grep" opts :ignore-case)
                     context (opt-val opts :context)
                     limit (opt-val opts :limit)
                     raw-glob (opt-val opts :glob)
                     globs (cond
                             (nil? raw-glob) []
                             (string? raw-glob) [raw-glob]
                             (and (sequential? raw-glob) (every? string? raw-glob)) (vec raw-glob)
                             :else (err/raise :code-mode/eval
                                              "sdk/grep :glob must be a string or a sequence of strings"
                                              {:fn "sdk/grep" :glob raw-glob}))]
                 (when (and (some? context) (not (integer? context)))
                   (err/raise :code-mode/eval "sdk/grep :context must be an integer" {:fn "sdk/grep" :context context}))
                 (when (and (some? limit) (not (integer? limit)))
                   (err/raise :code-mode/eval "sdk/grep :limit must be an integer" {:fn "sdk/grep" :limit limit}))
                 (call-cli! env cwd target (cond-> ["grep"]
                                      true (into (mapcat (fn [g] ["--glob" g]) globs))
                                      literal? (conj "--literal")
                                      ignore-case? (conj "--ignore-case")
                                      (some? context) (into ["--context" (str context)])
                                      (some? limit) (into ["--limit" (str limit)])
                                      true (into ["--" p]))))))
     :health (fn
               ([] (call-cli! env cwd target ["stores" "health"]))
               ([opts]
                (check-map-opts! "sdk/health" opts)
                (let [full? (parse-bool "sdk/health" opts :full)
                      argv (cond-> ["stores" "health"]
                             full? (conj "--full"))]
                  (call-cli! env cwd target argv))))}))

(defn evaluate-payload
  "Evaluates a decoded worker request `{:code :cwd :env :sdk :socket :eval}` and returns a CLI
   envelope."
  [payload]
  (when-not (map? payload)
    (err/raise :code-mode/syntax "worker payload must be an EDN map" {:got (str (type payload))}))
  (let [{:keys [code cwd env sdk socket]} payload
        env' (into {} (for [[k v] (or env {}) :when (and k v)] [(str k) (str v)]))
        cwd' (str (or cwd (host/cwd)))
        result (code-mode/eval-code {:code code
                                     :sdk-fns (sdk-fns-for env' cwd' (if socket
                                                           {:socket socket :eval (:eval payload)}
                                                           {:sdk sdk}))})]
    (env/ok "code eval" {:data result})))

(defn namespaces-for
  "The command namespaces the `sdk/*` functions named in `code` run, which a command loads on first use; `sdk` is the SDK var of the calling base."
  [code sdk]
  (let [named (set (map second (re-seq #"sdk/([a-z-]+)" (str code))))]
    (cond-> []
      (seq (disj named "catalog")) (conj 'kimun.command.core)
      (named "grep") (conj 'kimun.command.commands.grep)
      (some named ["read" "anchors" "terms" "about" "about-path" "members"]) (conj 'kimun.command.commands.declare)
      (some named ["changed" "seen" "health"]) (conj 'kimun.command.commands.stores (symbol (namespace sdk))))))

(defn- read-payload
  "Decodes the EDN request `raw`."
  [raw]
  (try
    (edn/read-string raw)
    (catch Throwable e
      (err/raise :code-mode/syntax (str "invalid worker EDN payload: " (ex-message e)) {}))))

(defn -main
  "Worker CLI entry point: reads one EDN request from stdin, loads the code it needs, writes the
   line `ready` (the caller's timeout counts from there) and then one EDN envelope to stdout."
  [& _args]
  (let [stdout *out*]
    (binding [*out* *err*]
      (let [request (errors/wrap
                     (fn []
                       (let [payload (read-payload (slurp *in*))]
                         (when (and (map? payload) (not (:socket payload)))
                           (run! require (namespaces-for (:code payload) (:sdk payload))))
                         (env/ok "code eval" {:data payload}))))
            _ (do (.write ^java.io.Writer stdout "ready\n")
                  (.flush ^java.io.Writer stdout))
            envelope (if (:ok request)
                       (errors/wrap #(evaluate-payload (:data request)))
                       request)]
        (.write ^java.io.Writer stdout (str (pr-str envelope) "\n"))
        (.flush ^java.io.Writer stdout)
        (System/exit (env/exit-code envelope))))))
