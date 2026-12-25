(ns kimun.cli.client
  "Thin forwarding client of the kimun service: computes the project root without
   spawning git, locates the service of the project over a Unix domain socket or
   starts it (replacing one of another build), and forwards the command (relaying stdin
   and the parts of the answer of a stream one). Without a service there is no answer but
   the failure that says why."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [kimun.cli.line :as line]
            [kimun.envelope.interface :as envelope]
            [kimun.out.interface.out :as out]
            [kimun.service-link.interface :as link])
  (:import [java.io File]
           [java.lang ProcessBuilder$Redirect]))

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
  (subs (link/sha256-str s) 0 16))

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

(defn- stream-of
  "Nil for a command that answers once; else `{:stdin bool}`: its answer arrives in parts
   while it runs and, with `:stdin`, it reads the input as it arrives."
  [{[g sub] :args opts :opts}]
  (when-not (or (:help opts) (:version opts))
    (cond
      (contains? #{"mcp" "repl"} g) {:stdin true}
      (or (= "serve" g) (and (= "stores" g) (= "heartbeat" sub))) {:stdin false})))

(defn send-request
  "Sends one request to the service at `sock-path` (`kimun.service-link.interface`)."
  ([sock-path req] (link/send-request sock-path req))
  ([sock-path req opts] (link/send-request sock-path req opts)))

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
   `opts`: `:idle-ms`, `:meta` (the file it describes itself in), `:inherit-err?` and
   `:err-file` (where its error output goes; discarded without either)."
  [root paths env {:keys [idle-ms meta inherit-err? err-file build]}]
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
                     meta (into ["--meta" meta]))
                   env))
        pb (ProcessBuilder. ^java.util.List cmd)]
    (.directory pb (File. (str root)))
    (.redirectInput pb (ProcessBuilder$Redirect/from (File. "/dev/null")))
    (.redirectOutput pb ProcessBuilder$Redirect/DISCARD)
    (.redirectError pb (cond
                         inherit-err? ProcessBuilder$Redirect/INHERIT
                         err-file (ProcessBuilder$Redirect/to (File. (str err-file)))
                         :else ProcessBuilder$Redirect/DISCARD))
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

(defn stop-and-wait!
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

(def ^:private err-tail-chars
  "How much of the end of the error output of a service that did not start is told."
  2000)

(defn- err-tail
  "The end of the file `f`, or nil when it says nothing."
  [f]
  (when (fs/exists? f)
    (let [text (str/trim (slurp (str f)))]
      (when-not (str/blank? text)
        (subs text (max 0 (- (count text) err-tail-chars)))))))

(defn- not-started
  "The failure of a service of `root` that did not answer: `why`, and the end of what it
   wrote to `err-file`."
  [root why err-file]
  (let [tail (err-tail err-file)]
    (ex-info (cond-> (str "the service of " root " did not start: " why)
               tail (str "\n" tail))
             {:type :resident/unavailable})))

(defn ensure-resident!
  "Ensures a service of this build and protocol is listening at `(:socket paths)`
   for `root`: one of another is stopped, and a missing one is spawned and polled
   until ready. Returns its `ping` map; throws the reason (`:type` in the `ex-data`) when
   there is none."
  [root paths env]
  (let [build (link/build-id)
        socket (:socket paths)
        ours? (fn [p] (and (= link/protocol-version (:protocol p)) (= build (:build p))))
        found (ping socket)]
    (if (and found (ours? found))
      found
      (let [_ (when found (stop-and-wait! socket found))
            ;; one per client: those that start together do not overwrite each other's
            err-file (fs/path (:dir paths) (str "err-" (.pid (java.lang.ProcessHandle/current))))
            proc (spawn-service! root paths env {:idle-ms (idle-ms-from env) :build build
                                                 :err-file err-file})
            deadline (+ (System/currentTimeMillis) ready-timeout-ms)]
        (try
          (loop []
            (or (let [p (ping socket)]
                  (when (and p (ours? p))
                    (drop-loser! proc p)
                    p))
                (cond
                  (>= (System/currentTimeMillis) deadline)
                  (throw (not-started root (str "no answer in " (quot ready-timeout-ms 1000) " s") err-file))
                  ;; 4: another client's service won the lock and is still loading; wait for it
                  (and (not (.isAlive proc)) (not= 4 (.exitValue proc)))
                  (throw (not-started root (str "it ended with code " (.exitValue proc)) err-file))
                  :else (do (Thread/sleep 20) (recur)))))
          (finally (fs/delete-if-exists err-file)))))))

(defn- failed
  "The answer of a command that failed here, with `exit`. On a stream command stdout belongs
   to what it was saying, so it goes to stderr."
  [{:keys [opts bad] :as parsed} type message data exit]
  (let [fmt (let [f (:format opts)] (if (and f (empty? bad)) f "json"))
        text (out/emit (envelope/failure type message data exit) fmt)]
    (if (stream-of parsed)
      {:err (str text "\n") :exit exit}
      {:output text :err "" :exit exit})))

(defn- interrupted
  "The answer to a request that left and got no response: it may have run, so it is not
   retried."
  [argv parsed]
  (failed parsed :resident/interrupted
          "the service got the command and the connection ended with no answer: it may have run; check before running it again"
          {:argv (vec argv)}
          70))

(defn- print-part!
  "Prints `text`, a part of the answer named `part`, as it arrives."
  [part text]
  (binding [*out* (if (= "err" part) *err* *out*)]
    (print text)
    (flush)))

(defn- service-root
  "The directory the service of `argv` runs in: its project root, else (a `--store` that
   names nothing) `cwd`, so the command itself says what is wrong."
  [argv cwd]
  (let [root (project-root-fast argv cwd)]
    (if (fs/directory? root) root (str (fs/real-path (fs/absolutize (or cwd ".")))))))

(defn forward
  "Runs `argv` on the service of its project and returns `{:output str :err str :exit n
   :streamed bool}`. A request that was sent whole is never run a second time: without an
   answer it is the failure `resident/interrupted`. Without a service it is the failure
   that says why: `resident/no-java` or `resident/unavailable`."
  [argv env cwd]
  (let [parsed (line/parse argv)]
    (try
      (let [root (service-root argv cwd)
            paths (runtime-paths env root)
            stream (stream-of parsed)
            _ (ensure-resident! root paths env)
            resp (send-request
                  (:socket paths)
                  (cond-> {:op "run"
                           :argv (vec argv)
                           :env (into {} env)
                           :cwd (str cwd)}
                    stream (assoc :stream true :stdin (:stdin stream)))
                  (cond
                    stream {:on-part print-part! :stdin (when (:stdin stream) System/in)}
                    (:stdin (:opts parsed)) {:input #(slurp *in*)}
                    :else {}))]
        (cond
          (nil? resp) (failed parsed :resident/unavailable
                              (str "no connection to the service of " root) {:root root} 70)
          (not (contains? resp :exit)) (interrupted argv parsed)
          :else {:output (:output resp)
                 :err (:err resp)
                 :exit (int (:exit resp))
                 :streamed (boolean (:streamed resp))}))
      (catch Throwable t
        (if (:sent (ex-data t))
          (interrupted argv parsed)
          (let [type (get (ex-data t) :type :resident/unavailable)]
            (failed parsed type (or (ex-message t) (str (class t))) {:argv (vec argv)}
                    (if (= :resident/no-java type) 7 70))))))))
