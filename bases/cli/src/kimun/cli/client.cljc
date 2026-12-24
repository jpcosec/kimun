(ns kimun.cli.client
  "Thin forwarding client of the kimun service: computes the project root without
   spawning git, locates the service of the project over a Unix domain socket or
   starts it (replacing one of another build), forwards the command as one JSON
   line, and runs in process when the service cannot be reached."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.command.interface :as command]
            [kimun.envelope.interface :as envelope]
            [kimun.host.interface :as host]
            [kimun.out.interface.out :as out]
            [kimun.service-link.interface :as link])
  (:import [java.io BufferedReader BufferedWriter File]
           [java.lang ProcessBuilder$Redirect]
           [java.net StandardProtocolFamily UnixDomainSocketAddress]
           [java.nio.channels Channels SocketChannel]))

(defn- store-opt
  "Extracts `--store PATH` or `--store=PATH` from `argv`, or nil."
  [argv]
  (loop [xs (seq argv)]
    (when-let [t (first xs)]
      (cond
        (= t "--") nil
        (= t "--store") (second xs)
        (str/starts-with? t "--store=") (subs t 8)
        :else (recur (next xs))))))

(defn project-root-fast
  "Resolves the project root for `argv` and `cwd` using filesystem checks only
   (no git subprocess): honors `--store`, else walks up from `cwd` for `kimun/`
   or `.kimun/`, else `.git`, else `cwd`."
  [argv cwd]
  (let [cwd-abs (fs/real-path (fs/absolutize (or cwd ".")))]
    (if-let [s (store-opt argv)]
      (let [sp (fs/absolutize (if (fs/absolute? s) (fs/path s) (fs/path cwd-abs s)))
            sp-real (if (fs/exists? sp) (fs/real-path sp) (fs/normalize sp))]
        (if (= ".kimun" (str (fs/file-name sp-real)))
          (str (or (fs/parent sp-real) sp-real))
          (str sp-real)))
      (let [ancestors (take-while some? (iterate fs/parent cwd-abs))
            with-kimun (first (filter #(or (fs/directory? (fs/path % "kimun"))
                                           (fs/directory? (fs/path % ".kimun")))
                                      ancestors))
            with-git (when-not with-kimun
                       (first (filter #(fs/exists? (fs/path % ".git")) ancestors)))]
        (str (or with-kimun with-git cwd-abs))))))

(defn- sha256-hex16
  "First 16 hex characters of SHA-256 of UTF-8 string `s`."
  [s]
  (subs (host/sha256-str s) 0 16))

(def ^:private resident-env
  "The variables a resident reads from its own start, not from each request: with other
   values the request needs another resident."
  ["KIMUN_SEMANTIC_PYTHON" "KIMUN_SEMANTIC_ADAPTER"])

(defn runtime-paths
  "Returns `{:dir :socket :lock :meta}` outside the project tree for `root` and the values of
   `resident-env` in `env`."
  [env root]
  (let [base (or (not-empty (get env "KIMUN_RESIDENT_DIR"))
                 (not-empty (get env "XDG_RUNTIME_DIR"))
                 (System/getProperty "java.io.tmpdir"))
        own (for [k resident-env
                  :let [v (not-empty (get env k))]
                  :when v]
              (str k "=" v))
        dir (fs/path base "kimun-resident" (sha256-hex16 (str/join "\n" (cons root own))))]
    {:dir (str dir)
     :socket (str (fs/path dir "s"))
     :lock (str (fs/path dir "lock"))
     :meta (str (fs/path dir "meta.edn"))}))

(def ^:private non-forwardable-groups
  "Command groups that must execute locally rather than through the resident."
  #{"help" "version" "repl" "serve" "mcp" "resident" "pod"})

(defn- parsed
  "`argv` as `{:args :opts}`, or nil when it does not parse."
  [argv env]
  (try (command/parse-args argv env command/group-specs) (catch Exception _ nil)))

(defn forwardable?
  "True when CLI `argv` under `env` should be forwarded to a per-project
   resident process."
  [argv env]
  (let [argv (vec argv)
        ;; the group is the first positional, wherever the options are
        [g sub] (or (:args (parsed argv env)) argv)
        before-dash (take-while #(not= "--" %) argv)]
    (boolean
     (and (not= "1" (get env "KIMUN_NO_RESIDENT"))
          (seq argv)
          (not (contains? non-forwardable-groups g))
          (not (and (= "stores" g) (= "heartbeat" sub)))
          (not-any? #{"--help" "-h" "--version" "--stdin"} before-dash)))))

(defn send-request
  "Sends one JSON request map over Unix domain socket `sock-path` and returns
   the response map. Returns nil when not connected. Once the request has left
   whole, any way of getting no response throws an `ex-info` with `:sent true`."
  [sock-path req]
  (let [addr (UnixDomainSocketAddress/of (str sock-path))
        ch (SocketChannel/open StandardProtocolFamily/UNIX)]
    (try
      (when (.connect ch addr)
        (let [w (BufferedWriter. (Channels/newWriter ch "UTF-8"))
              r (BufferedReader. (Channels/newReader ch "UTF-8"))]
          (.write w (str (json/generate-string req) "\n"))
          (.flush w)
          (let [[resp cause] (try [(link/read-response r) nil]
                                  (catch Exception e [nil e]))]
            (or resp
                (throw (ex-info "the request was sent and no response came" {:sent true} cause))))))
      (finally
        (try (.close ch) (catch Throwable _ nil))))))

(defn- idle-ms-from
  "Resolves resident idle timeout in ms from `env` (`KIMUN_RESIDENT_IDLE_MS`)."
  [env]
  (if-let [v (not-empty (get env "KIMUN_RESIDENT_IDLE_MS"))]
    (or (try (let [n (Long/parseLong (str/trim v))] (when (pos? n) n))
             (catch Throwable _ nil))
        link/default-idle-ms)
    link/default-idle-ms))

(defn spawn-service!
  "Starts the service process for `root` with environment `env`, closing all
   inherited file descriptors > 2 before `exec` so caller locks are never held.
   `opts`: `:idle-ms`, `:meta` (the file it describes itself in) and `:inherit-err?`."
  [root paths env {:keys [idle-ms meta inherit-err? build]}]
  (fs/create-dirs (:dir paths))
  (let [cmd (into ["sh" "-c"
                   "for fd in /proc/$$/fd/*; do n=${fd##*/}; case \"$n\" in ''|*[!0-9]*) ;; *) [ \"$n\" -gt 2 ] && eval \"exec ${n}>&-\" 2>/dev/null || true ;; esac; done; exec \"$@\""
                   "_"]
                  (link/service-command
                   (cond-> ["--root" root
                            "--socket" (:socket paths)
                            "--lock" (:lock paths)
                            "--idle-ms" (str idle-ms)
                            "--build" (or build (link/build-id))]
                     meta (into ["--meta" meta]))))
        pb (ProcessBuilder. ^java.util.List cmd)]
    (.directory pb (File. (str root)))
    (.redirectInput pb (ProcessBuilder$Redirect/from (File. "/dev/null")))
    (.redirectOutput pb ProcessBuilder$Redirect/DISCARD)
    (.redirectError pb (if inherit-err? ProcessBuilder$Redirect/INHERIT ProcessBuilder$Redirect/DISCARD))
    (let [pb-env (.environment pb)]
      (doseq [[k v] env]
        (when (and (string? k) (string? v))
          (.put pb-env k v))))
    (.start pb)))

(defn- ping
  "The `ping` map of the service at `socket`, or nil."
  [socket]
  (try
    (let [resp (send-request socket {:op "ping"})]
      (when (true? (:ok resp)) resp))
    (catch Throwable _ nil)))

(defn- stop-and-wait!
  "Stops the service that answered `ping-map` at `socket`, after the request it is
   running, and waits for its process to end."
  [socket ping-map]
  (try (send-request socket {:op "stop"}) (catch Throwable _ nil))
  (when-let [pid (:pid ping-map)]
    (let [handle (.orElse (java.lang.ProcessHandle/of (long pid)) nil)
          deadline (+ (System/currentTimeMillis) 30000)]
      (while (and handle (.isAlive handle) (< (System/currentTimeMillis) deadline))
        (Thread/sleep 20)))))

(def ^:private ready-timeout-ms
  "How long a new service has to answer: a cold JVM loads in seconds."
  60000)

(defn- drop-loser!
  "Ends `proc`, the service this client started, when the one that answered `ping-map` is
   another: left loading, it would take the lock as soon as the winner stops."
  [^Process proc ping-map]
  (when (and (:pid ping-map) (not= (.pid proc) (long (:pid ping-map))))
    (.destroy proc)
    (.waitFor proc 5 java.util.concurrent.TimeUnit/SECONDS)))

(defn ensure-resident!
  "Ensures a service of this build and protocol is listening at `(:socket paths)`
   for `root`: one of another is stopped, and a missing one is spawned and polled
   until ready. Returns its `ping` map when ready, else nil."
  [root paths env]
  (let [build (link/build-id)
        socket (:socket paths)
        ours? (fn [p] (and (= link/protocol-version (:protocol p)) (= build (:build p))))
        found (ping socket)]
    (if (and found (ours? found))
      found
      (let [_ (when found (stop-and-wait! socket found))
            proc (spawn-service! root paths env {:idle-ms (idle-ms-from env) :build build})
            deadline (+ (System/currentTimeMillis) ready-timeout-ms)]
        (loop []
          (or (let [p (ping socket)]
                (when (and p (ours? p))
                  (drop-loser! proc p)
                  p))
              (cond
                (>= (System/currentTimeMillis) deadline) nil
                ;; 4: another client's service won the lock and is still loading; wait for it
                (and (not (.isAlive proc)) (not= 4 (.exitValue proc))) nil
                :else (do (Thread/sleep 20) (recur)))))))))

(defn- interrupted
  "The forwarded answer to a request that left and got no response: it may have
   run, so it is neither retried nor run locally."
  [argv env]
  (let [fmt (or (:format (:opts (parsed argv env))) "json")
        envelope (envelope/failure :resident/interrupted
                                   "the service got the command and the connection ended with no answer: it may have run; check before running it again"
                                   {:argv (vec argv)}
                                   70)]
    {:forwarded true :output (out/emit envelope fmt) :err "" :exit 70 :streamed false}))

(defn try-forward
  "Attempts to forward `argv` to the per-project service. Returns
   `{:forwarded true :output str :err str :exit n :streamed bool}` or
   `{:forwarded false}` when not forwardable, or `{:forwarded false :failure msg}` when
   the service could not be reached (the caller then runs locally, and says so). A
   request that was sent whole is never run a second time: without an answer it is
   the failure `resident/interrupted`."
  [argv env cwd]
  (if-not (forwardable? argv env)
    {:forwarded false}
    (try
      (let [root (project-root-fast argv cwd)
            paths (runtime-paths env root)]
        (if-not (ensure-resident! root paths env)
          {:forwarded false :failure "it did not start"}
          (if-let [resp (send-request (:socket paths)
                                      {:op "run"
                                       :argv (vec argv)
                                       :env (into {} env)
                                       :cwd (str cwd)})]
            (if-not (contains? resp :exit)
              (interrupted argv env)
              {:forwarded true
               :output (:output resp)
               :err (:err resp)
               :exit (int (:exit resp))
               :streamed (boolean (:streamed resp))})
            {:forwarded false})))
      (catch Throwable t
        (if (:sent (ex-data t))
          (interrupted argv env)
          {:forwarded false
           :failure (or (ex-message t) (str (class t)))})))))
