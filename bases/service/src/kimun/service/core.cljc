(ns kimun.service.core
  "The kimun service: one warm process per project root (guarded by an exclusive
   `FileLock`), listening on a Unix domain socket for requests (`kimun.service-link`). Each
   connection has its thread and there is one execution turn: a command takes it whole; a
   stream (`serve`, `mcp`, `heartbeat`, `repl`) takes it per message, and `code eval` releases
   it while it waits for its worker. It turns on the HTTP and MCP adapters. It
   caches evaluated declarations, parsed documents, `(declare read)` responses and live
   `open-project-session` instances keyed by fast filesystem stat signatures, and shuts
   down after an inactivity timeout."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [kimun.out.interface.out :as out]
            [kimun.command.interface :as command]
            [kimun.envelope.interface :as envelope]
            [kimun.errors.interface.errors :as errors]
            [kimun.graph-store.interface :as graph-store]
            [kimun.host.interface :as host]
            [kimun.http.serve :as http-serve]
            [kimun.mcp.command :as mcp-command]
            [kimun.service-link.interface :as link]
            [kimun.session-command.interface :as plugin]
            [kimun.project-session.interface :as project-session]
            [kimun.workspace.interface :as ws])
  (:import [java.io BufferedReader PrintWriter StringReader StringWriter]
           [java.net StandardProtocolFamily UnixDomainSocketAddress]
           [java.nio.channels Channels FileChannel ServerSocketChannel SocketChannel]
           [java.nio.file Paths StandardOpenOption]
           [java.util.concurrent.locks ReentrantLock]))

(defn- lazy-call
  "Resolves `sym` lazily on demand and invokes it with `args`."
  [sym & call-args]
  (apply (requiring-resolve sym) call-args))

(defn sdk
  "The SDK of the sessions the service opens (`kimun.service.sdk/fns`), loaded on first use."
  [ctx]
  (lazy-call 'kimun.service.sdk/fns ctx))

(defn- client-only
  "The answer to group `group`, which the client runs itself and never forwards."
  [group]
  (fn [_sub _args _opts _ctx]
    (envelope/failure :cli/usage (str "`" group "` runs in the client, not in the service")
                      {:group group} 6)))

(def base
  "What the service adds to the commands: the adapters it turns on."
  {:sdk 'kimun.service.sdk/fns
   :groups {"resident" (client-only "resident")
            "serve"    http-serve/dispatch
            "mcp"      mcp-command/dispatch}})

(defn- group-names
  "Every command group of the service."
  []
  (command/group-names base))

(defn- run
  "Runs `argv` without the warm state, as a client would in process; `service` is what a
   command gets of this one (the turn, the socket)."
  [service argv env cwd]
  (command/run argv env cwd (assoc base :service service)))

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
  [root {:keys [session declaration-errors] :as entry} opts code]
  (let [{:keys [value mutated? backend summary]} (ws/eval-in-session session code)]
    (if (and (:read-only opts) mutated?)
      (envelope/failure :eval/read-only
                   "expression attempted to mutate the DB in --read-only mode"
                   {:backend backend}
                   3)
      (envelope/ok "eval"
              {:warnings (project-session/warnings entry)
               :data (cond-> {:root (str root)
                              :backend backend
                              :value (envelope/safe-data value)
                              :summary summary}
                       (seq declaration-errors)
                       (assoc :declaration-errors (envelope/safe-data declaration-errors)))}))))

(defn- handle-eval
  "Handles `eval` / `'(...)'` inside the service using a warm session."
  [root state-atom tokens opts {:keys [env cwd]}]
  (let [code (eval-code-of tokens opts cwd)]
    (if (str/blank? code)
      (run (:service @state-atom) (into ["eval"] tokens) env cwd)
      (let [sess-key (ws/session-key root opts)
            stat-sig (ws/current-signature! root state-atom)
            entry (ws/ensure-session! root state-atom sess-key stat-sig opts)
            _ (when-let [sf (:synced-files entry)] (reset! sf #{}))
            env (eval-session-envelope root entry opts code)
            after-sig (ws/current-signature! root state-atom)]
        (ws/sync-after-command! root state-atom sess-key entry stat-sig after-sig opts)
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- handle-governed-plugin
  "Executes governed plugin command (`group` / `sub`) against the service's
   warm session for `opts`. Returns nil when `group` is not a declared plugin."
  [root state-atom group sub args opts ctx]
  (let [sess-key (ws/session-key root opts)
        stat-sig (ws/current-signature! root state-atom)
        entry (ws/ensure-session! root state-atom sess-key stat-sig opts)
        _ (when-let [sf (:synced-files entry)] (reset! sf #{}))]
    (when-let [env (plugin/dispatch-governed-in-session (:session entry) group sub args opts ctx)]
      (let [after-sig (ws/current-signature! root state-atom)]
        (ws/sync-after-command! root state-atom sess-key entry stat-sig after-sig opts)
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- handle-declare-read
  "Handles project-wide `declare read` via cached envelope + stat signature."
  [root state-atom ctx opts]
  (let [stat-sig (ws/current-signature! root state-atom)
        cached (:declare-read-cache @state-atom)]
    (if (and cached (= stat-sig (:stat-sig cached)))
      {:envelope (:envelope cached) :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}
      (let [{:keys [eval-cache reading-mem-cache]} @state-atom
            env (command/read-declarations [] opts (assoc ctx
                                                        :eval-cache eval-cache
                                                        :reading-mem-cache reading-mem-cache))]
        (swap! state-atom assoc :declare-read-cache {:stat-sig stat-sig :envelope env})
        {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))))

(defn- handle-declare-add
  "Handles `declare add` inside the service using the local `decl-graph`,
   incremental `:declare-read-cache` patching, and incremental session sync."
  [root state-atom pos-args opts ctx]
  (let [graph (ws/ensure-decl-graph! root state-atom)
        {:keys [eval-cache]} @state-atom
        env (command/add-declaration pos-args opts (assoc ctx :eval-cache eval-cache :decl-graph graph))]
    (when (true? (get-in env [:data :added]))
      (let [m (meta env)
            add-data (:data env)
            rel (:file add-data)
            new-st (ws/file-stat root rel)
            after-res (:kimun.declare/after m)
            updated-graph (:kimun.declare/graph m)
            affected-files (:kimun.declare/affected-files m)]
        (when updated-graph
          (swap! state-atom (fn [s]
                              (-> s
                                  (assoc :decl-graph updated-graph)
                                  (assoc-in [:decl-graph-stats rel] new-st)))))
        (ws/patch-declare-read-cache! state-atom rel new-st add-data after-res affected-files)
        (ws/sync-sessions-after-add! root state-atom add-data after-res new-st affected-files)))
    {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))

(defn- handle-declare-remove
  "Handles `declare remove` inside the service using the local `decl-graph`,
   `:declare-read-cache` patching/invalidation, and open-session reload."
  [root state-atom pos-args opts ctx]
  (let [graph (ws/ensure-decl-graph! root state-atom)
        {:keys [eval-cache reading-mem-cache sessions]} @state-atom
        env (command/remove-declaration pos-args opts (assoc ctx :eval-cache eval-cache :decl-graph graph))]
    (when (true? (get-in env [:data :removed]))
      (let [m (meta env)
            rem-data (:data env)
            rel (:file rem-data)
            new-st (ws/file-stat root rel)
            after-res (:kimun.declare/after m)
            updated-graph (:kimun.declare/graph m)
            affected-files (:kimun.declare/affected-files m)]
        (when updated-graph
          (swap! state-atom (fn [s]
                              (-> s
                                  (assoc :decl-graph updated-graph)
                                  (assoc-in [:decl-graph-stats rel] new-st)))))
        (ws/patch-declare-read-cache! state-atom rel new-st rem-data after-res affected-files)
        (doseq [[sess-key {:keys [session]}] sessions]
          (ws/reload-session! root state-atom sess-key session eval-cache reading-mem-cache))))
    {:envelope env :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}))

(defn- render-run-result
  "Converts `{:envelope :fmt :debug}` into `{:output :err :exit :streamed}`. For a `call?`
   (the worker of `code eval`) the output is the envelope itself, in EDN."
  [{:keys [envelope fmt debug]} call?]
  (let [err-str (when-let [t (and debug (:throwable (meta envelope)))]
                  (let [sw (StringWriter.)]
                    (.printStackTrace ^Throwable t (PrintWriter. sw true))
                    (str sw)))
        streamed? (boolean (:streamed (meta envelope)))
        output (cond
                 call? (pr-str (-> (select-keys envelope [:ok :data :error :exit])
                                   (update :data envelope/safe-data)))
                 streamed? ""
                 :else (out/emit envelope fmt))]
    (cond-> {:output output
             :exit (envelope/exit-code envelope)
             :streamed streamed?}
      err-str (assoc :err err-str))))

(defn- run-in-resident
  "Executes one forwarded CLI request `{:argv :env :cwd :call}` inside the service."
  [root state-atom {:keys [argv env cwd] call? :call}]
  (let [argv (vec argv)
        env-m (into {} (for [[k v] env] [(name k) (str v)]))
        cwd-str (or cwd root)
        parsed (errors/wrap #(command/parse-args argv env-m command/group-specs))]
    (if (false? (:ok parsed))
      (render-run-result {:envelope parsed
                          :fmt (let [v (second (drop-while #(not= "--format" %) argv))]
                                 (if (contains? command/formats v) v "json"))
                          :debug false}
                         call?)
      (let [{:keys [args]} parsed
            opts (assoc (:opts parsed) :sdk sdk)
            [group sub] args
            ctx {:env env-m :cwd cwd-str :service (:service @state-atom)}
            res (errors/wrap
                 #(cond
                    (and (= "eval" group) (not (:stdin opts)))
                    (handle-eval root state-atom (if (some? sub) (vec (cons sub (drop 2 args))) (vec (drop 2 args))) opts ctx)

                    (and (string? group) (str/starts-with? (str/triml group) "(") (not (:stdin opts)))
                    (handle-eval root state-atom (vec args) opts ctx)

                    (and (= "declare" group) (= "read" sub) (empty? (drop 2 args)) (not (:declared-only opts)))
                    (handle-declare-read root state-atom ctx opts)

                    (and (= "declare" group) (= "add" sub))
                    (handle-declare-add root state-atom (vec (drop 2 args)) opts ctx)

                    (and (= "declare" group) (= "remove" sub))
                    (handle-declare-remove root state-atom (vec (drop 2 args)) opts ctx)

                    (and (string? group)
                         (not (some #{group} (group-names)))
                         (not= "help" group)
                         (not (str/starts-with? (str/triml group) "("))
                         (project-session/has-project-sources? root))
                    (or (handle-governed-plugin root state-atom group sub (vec (drop 2 args)) opts ctx)
                        (run (:service ctx) argv env-m cwd-str))

                    :else
                    (run (:service ctx) argv env-m cwd-str)))]
        (if (contains? res :envelope)
          (render-run-result res call?)
          (render-run-result {:envelope res :fmt (or (:format opts) "json") :debug (boolean (:debug opts))}
                             call?))))))

(defn- execution-turn
  "The turn of one service, a fair lock: `:turn` runs a thunk holding it and `:outside` runs
   one with it released by the calling thread."
  []
  (let [lock (ReentrantLock. true)]
    {:turn (fn [f]
             (.lock lock)
             (try (f) (finally (.unlock lock))))
     :outside (fn [f]
                (let [held (.getHoldCount lock)]
                  (dotimes [_ held] (.unlock lock))
                  (try (f) (finally (dotimes [_ held] (.lock lock))))))}))

(defn- eval-clock
  "Counts, for one `code eval`, the time the requests of its worker wait for the turn, which
   is not evaluation: `{:id :waited (fn [] ms) :waiting (fn [f]) :done (fn [])}`, kept in
   `clocks` under its id while it runs."
  [clocks]
  (let [id (str (random-uuid))
        state (atom {:waited 0 :since nil})
        now #(System/currentTimeMillis)
        clock {:id id
               :waited (fn []
                         (let [{:keys [waited since]} @state]
                           (+ waited (if since (- (now) since) 0))))
               :waiting (fn [] (swap! state assoc :since (now)))
               :got (fn [] (swap! state (fn [{:keys [waited since]}]
                                          {:waited (+ waited (if since (- (now) since) 0)) :since nil})))
               :done (fn [] (swap! clocks dissoc id))}]
    (swap! clocks assoc id clock)
    clock))

(defn- run-in-turn
  "The response to run request `req`, read from `r`: its input becomes `*in*` and the command
   runs holding the turn, as its caller."
  [root state-atom clocks req ^BufferedReader r]
  (let [input (link/read-input req r)
        clock (some->> (:eval req) (get @clocks))
        {:keys [turn]} (:service @state-atom)
        env (into {} (for [[k v] (:env req)] [(name k) (str v)]))
        run #(host/call-with env (or (:cwd req) root)
                             (fn []
                               (binding [*in* (clojure.lang.LineNumberingPushbackReader.
                                               (StringReader. (or input "")))]
                                 (run-in-resident root state-atom req))))]
    (when clock ((:waiting clock)))
    (turn (fn []
            (when clock ((:got clock)))
            (run)))))

(defn- part-writer
  "A writer that sends what is flushed to it over `conn` as parts named `part`."
  [conn part]
  (let [buf (StringBuilder.)
        send! (fn []
                (locking buf
                  (when (pos? (.length buf))
                    (let [text (str buf)]
                      (.setLength buf 0)
                      (link/write-response! conn {:part part :output text})))))]
    (proxy [java.io.Writer] []
      (write
        ([x]
         (locking buf
           (cond
             (string? x) (.append buf ^String x)
             (integer? x) (.append buf (char x))
             :else (.append buf (String. ^chars x)))))
        ([x off len]
         (locking buf
           (if (string? x)
             (.append buf (subs x off (+ off len)))
             (.append buf (String. ^chars x (int off) (int len)))))))
      (flush [] (send!))
      (close [] (send!)))))

(defn- run-stream
  "Runs the stream request `req` on this thread without holding the turn, its output sent over
   `conn` in parts and, when it takes input, `*in*` read from the rest of `r`. Without input,
   the connection ending interrupts the command. Returns its closing response."
  [root state-atom {:keys [argv env cwd stdin] :as req} conn ^BufferedReader r]
  (let [env (into {} (for [[k v] env] [(name k) (str v)]))
        cwd (or cwd root)
        ended (atom false)
        thread (Thread/currentThread)
        out (part-writer conn "out")
        err (part-writer conn "err")]
    (when-not stdin
      (doto (Thread. ^Runnable
                     (fn []
                       (try (while (not (neg? (.read r)))) (catch Throwable _ nil))
                       (locking ended
                         (when-not @ended (.interrupt thread))))
                     "kimun-stream-watch")
        (.setDaemon true)
        (.start)))
    (try
      (let [result (binding [*in* (clojure.lang.LineNumberingPushbackReader.
                                   (if stdin r (StringReader. "")))
                             *out* out
                             *err* err]
                     (let [res (host/call-with env cwd
                                               #(run (:service @state-atom) (vec argv) env cwd))]
                       (.flush ^java.io.Writer *out*)
                       (.flush ^java.io.Writer *err*)
                       res))]
        (render-run-result result false))
      (finally
        (locking ended (reset! ended true))
        ;; an interrupt left pending would close the channel at the next write
        (Thread/interrupted)))))

(defn- answer
  "Reads one request from `conn` and answers it. `server-state` holds what a `stop` needs."
  [{:keys [root state-atom clocks build idle-ms stop!]} ^SocketChannel conn key]
  (let [r (BufferedReader. (Channels/newReader conn "UTF-8"))
        line (.readLine r)
        req (when line (json/parse-string line true))
        op (:op req)
        pid (.pid (java.lang.ProcessHandle/current))
        reply #(link/write-response! conn %)]
    (cond
      (nil? req) nil

      (= "ping" op)
      (reply {:ok true :pid pid :protocol link/protocol-version :build build
              :groups (vec (sort (group-names)))})

      (= "status" op)
      (let [{:keys [sessions last-active]} @state-atom]
        (reply {:ok true
                :pid pid
                :root root
                :groups (vec (sort (group-names)))
                :sessions (count sessions)
                :last-syncs (ws/sessions-status state-atom)
                :idle-ms idle-ms
                :idle-elapsed-ms (- (System/currentTimeMillis) last-active)}))

      (= "stop" op)
      (do (reply {:ok true :stopped true})
          (stop!))

      (= "run" op)
      (let [stream? (boolean (:stream req))]
        (swap! state-atom assoc-in [:active key]
               {:stream? stream? :stdin? (boolean (:stdin req)) :thread (Thread/currentThread) :conn conn})
        (reply (if stream?
                 (run-stream root state-atom req conn r)
                 (run-in-turn root state-atom clocks req r))))

      :else
      (reply {:ok false :exit 6 :error "unknown resident op"}))))

(defn- serve-connection
  "Answers the one request of `conn` and closes it."
  [{:keys [state-atom] :as server} ^SocketChannel conn]
  (let [key (Object.)]
    (swap! state-atom assoc :last-active (System/currentTimeMillis))
    (try
      (answer server conn key)
      (catch Throwable t
        (try
          (link/write-response! conn {:ok false :exit 70 :error (or (ex-message t) (str t))})
          (catch Throwable _ nil)))
      (finally
        (try (.close conn) (catch Throwable _ nil))
        (swap! state-atom (fn [s] (-> s
                                      (update :active dissoc key)
                                      (assoc :last-active (System/currentTimeMillis)))))))))

(defn- drain!
  "Waits for the commands running to end, then ends the streams: one that reads input gets
   its end, another is interrupted."
  [state-atom]
  (let [active #(vals (:active @state-atom))
        deadline (+ (System/currentTimeMillis) 5000)]
    (while (some (complement :stream?) (active))
      (Thread/sleep 20))
    (doseq [{:keys [stream? stdin? ^Thread thread ^SocketChannel conn]} (active)
            :when stream?]
      (if stdin?
        (try (.shutdownInput conn) (catch Throwable _ nil))
        (.interrupt thread)))
    (while (and (seq (active)) (< (System/currentTimeMillis) deadline))
      (Thread/sleep 20))))

(defn serve-loop
  "Starts and runs the single-instance Unix socket server for `root` until
   stopped or idle for `idle-ms` with nothing running and no stream open; `build` is what
   `ping` says it is. Returns 0 on clean exit or 4 if another service already owns
   `lock-path`."
  [{:keys [root socket-path lock-path meta-path idle-ms build]}]
  (let [root (str (fs/real-path (fs/absolutize (or root "."))))
        sock-file (fs/path socket-path)
        lock-file (fs/path lock-path)
        meta-file (when meta-path (fs/path meta-path))
        idle-ms (long (or idle-ms link/default-idle-ms))
        build (or build (link/build-id))]
    (fs/create-dirs (fs/parent lock-file))
    (fs/create-dirs (fs/parent sock-file))
    (let [lock-ch (FileChannel/open (Paths/get (str lock-file) (into-array String []))
                                    (into-array StandardOpenOption [StandardOpenOption/CREATE StandardOpenOption/WRITE]))
          ;; a service that is ending keeps the lock while it writes what is left: the
          ;; next one waits for it instead of giving up
          ending (str lock-file ".ending")
          ending! #(try (spit ending "") (catch Throwable _ nil))
          flock (or (.tryLock lock-ch)
                    (when (fs/exists? ending) (.lock lock-ch)))]
      (if-not flock
        (do (.close lock-ch) 4)
        (let [_ (fs/delete-if-exists ending)
              clocks (atom {})
              state-atom (atom {:eval-cache (atom {})
                                :reading-mem-cache (atom {})
                                :decl-graph nil
                                :decl-graph-stats nil
                                :declare-read-cache nil
                                :sessions {}
                                :last-active (System/currentTimeMillis)
                                :active {}
                                :service (assoc (execution-turn)
                                                :socket (str sock-file)
                                                :clock #(eval-clock clocks))})
              _ (fs/delete-if-exists sock-file)
              server (ServerSocketChannel/open StandardProtocolFamily/UNIX)
              cleaned (atom false)
              stopping (atom false)
              ;; once: the shutdown hook runs after the loop already cleaned up, when
              ;; another service may have bound the same socket
              cleanup! (fn []
                         (when (compare-and-set! cleaned false true)
                           (ending!)
                           (try (.close server) (catch Throwable _ nil))
                           (ws/close-sessions! state-atom)
                           (graph-store/close-stores!)
                           (try (fs/delete-if-exists sock-file) (catch Throwable _ nil))
                           (when meta-file
                             (try (fs/delete-if-exists meta-file) (catch Throwable _ nil)))
                           (try (fs/delete-if-exists ending) (catch Throwable _ nil))
                           (try (.release flock) (catch Throwable _ nil))
                           (try (.close lock-ch) (catch Throwable _ nil))))
              ;; new connections are accepted while draining: a worker of `code eval` still asks
              stop! (fn []
                      (when (compare-and-set! stopping false true)
                        (drain! state-atom)
                        (ending!)
                        (try (.close server) (catch Throwable _ nil))))
              conn-server {:root root :state-atom state-atom :clocks clocks :build build
                           :idle-ms idle-ms :stop! stop!}]
          (try
            (.bind server (UnixDomainSocketAddress/of (str sock-file)))
            (when meta-file
              (spit (str meta-file) (pr-str {:pid (.pid (java.lang.ProcessHandle/current))
                                             :root root
                                             :socket (str sock-file)
                                             :started-at (str (java.time.Instant/now))
                                             :idle-ms idle-ms})))
            (.addShutdownHook (Runtime/getRuntime) (Thread. ^Runnable cleanup!))
            (graph-store/keep-stores-open!)
            (doto (Thread. ^Runnable
                           (fn []
                             (loop []
                               (Thread/sleep (max 50 (min 1000 (quot idle-ms 4))))
                               (when-not @cleaned
                                 (let [{:keys [active last-active]} @state-atom]
                                   (if (and (empty? active)
                                            (>= (- (System/currentTimeMillis) last-active) idle-ms))
                                     (stop!)
                                     (recur))))))
                           "kimun-resident-idle")
              (.setDaemon true)
              (.start))
            (loop []
              (when-let [conn (try (.accept server) (catch Throwable _ nil))]
                (.start (Thread. ^Runnable #(serve-connection conn-server conn) "kimun-connection"))
                (recur)))
            0
            (finally
              (cleanup!))))))))

(defn -main
  "Entry point of the service process: `--root DIR --socket FILE --lock FILE` and
   optionally `--meta FILE`, `--idle-ms MS` and `--build ID`, as the client passes
   them. Exits 0 when stopped or idle, 4 when another service owns the lock."
  [& argv]
  (let [{:strs [--root --socket --lock --meta --idle-ms --build]} (apply hash-map argv)]
    (System/exit (serve-loop {:root --root :socket-path --socket :lock-path --lock :meta-path --meta
                              :idle-ms (some-> --idle-ms parse-long) :build --build}))))
