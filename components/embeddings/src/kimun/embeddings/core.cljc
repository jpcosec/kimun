(ns kimun.embeddings.core
  "The optional embeddings adapter (owner, 2026-12-16: «embeddings es opcional (igual que
   jev) pero tienen que ofrecerse y usarse apenas esten activos»): the long-lived Python
   process `adapters/embeddings/kimun_embeddings.py` (fastembed, a multilingual model), one
   JSON request per line, like the semantic adapter of `kimun.semantic-engine.process`.
   It scores a query against texts and keeps the vectors itself, and it also answers the
   vectors of texts on their own (for a caller that compares texts with each other): a
   request whose texts have no vector yet answers how many, and the adapter computes them
   between requests.

   It is **active** when its interpreter exists — `$KIMUN_EMBEDDINGS_PYTHON`, else
   `<repo>/adapters/embeddings/.venv/bin/python` (`bb embeddings-env` creates it) — and
   `KIMUN_EMBEDDINGS` is not `0`. `scorer` and `embedder` answer a function when active,
   nil otherwise: a caller that gets nil stays lexical. A failing adapter makes the
   function return nil (the caller falls back), never throw.
   The process starts on first use, is reused by the whole bb process and stops with it."
  (:require [kimun.host.interface :as host]
            [babashka.fs :as fs]
            [babashka.process :as p]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def ^:private lock (Object.))

(def ^:private state (atom nil))

(def ^:private hook-installed (atom false))

(def ^:private next-id (atom 0))

(def default-timeout-ms
  "How long one answer of the adapter may take before it is taken for hung, and how long
   a waiting `scorer` waits for the pending vectors."
  120000)

(def ^:private poll-ms 500)

(defn adapter-dir
  "The directory of the embeddings adapter."
  []
  (str (fs/path (semantic/repo-root) "adapters" "embeddings")))

(defn python-path
  "The interpreter: `$KIMUN_EMBEDDINGS_PYTHON`, else the venv of `adapter-dir`."
  []
  (or (not-empty (host/getenv "KIMUN_EMBEDDINGS_PYTHON"))
      (str (fs/path (adapter-dir) ".venv" "bin" "python"))))

(defn active?
  "True when the adapter is installed and not switched off with `KIMUN_EMBEDDINGS=0`."
  []
  (and (not= "0" (host/getenv "KIMUN_EMBEDDINGS"))
       (fs/exists? (python-path))
       (fs/exists? (fs/path (adapter-dir) "kimun_embeddings.py"))))

(defn- stop! []
  (when-let [{:keys [proc writer]} @state]
    (reset! state nil)
    (try (.close ^java.io.Writer writer) (catch Exception _ nil))
    (try (p/destroy-tree proc) (catch Exception _ nil)))
  nil)

(defn- start! []
  (when (compare-and-set! hook-installed false true)
    (.addShutdownHook (Runtime/getRuntime) (Thread. ^Runnable (fn [] (locking lock (stop!))))))
  (let [proc (p/process {:dir (adapter-dir) :err :inherit
                         :extra-env {"PYTHONIOENCODING" "utf-8"}}
                        (python-path) "kimun_embeddings.py")
        s {:proc proc
           :writer (io/writer (:in proc) :encoding "UTF-8")
           :reader (io/reader (:out proc) :encoding "UTF-8")}]
    (reset! state s)
    s))

(defn- request
  "Sends `payload`, answers the parsed answer map, or nil on an error answer (the process
   goes on) or on a hung or dead process (stopped; what it computed is saved)."
  [payload]
  (locking lock
    (try
      (let [{:keys [writer reader]} (or (when-let [s @state] (when (p/alive? (:proc s)) s))
                                        (do (stop!) (start!)))
            id (swap! next-id inc)]
        (.write ^java.io.Writer writer (str (json/generate-string (assoc payload "id" id)) "\n"))
        (.flush ^java.io.Writer writer)
        (let [answer (future
                       (loop []
                         (when-let [line (.readLine ^java.io.BufferedReader reader)]
                           (let [m (try (json/parse-string line) (catch Exception _ nil))]
                             (if (and (map? m) (= id (get m "id"))) m (recur))))))
              r (deref answer default-timeout-ms ::timeout)]
          (cond
            (or (= ::timeout r) (nil? r)) (do (future-cancel answer) (stop!) nil)
            (contains? r "error") nil
            :else r)))
      (catch Exception _ (stop!) nil))))

(defn await-answer
  "Calls `(ask)` every `interval-ms` while it answers `:pending` and `timeout-ms` has not
   passed; answers the last answer. Giving up stops nothing: the adapter goes on."
  [ask timeout-ms interval-ms]
  (let [deadline (+ (System/nanoTime) (* 1000000 timeout-ms))]
    (loop []
      (let [r (ask)]
        (if (and (:pending r) (< (System/nanoTime) deadline))
          (do (Thread/sleep (long interval-ms)) (recur))
          r)))))

(defn scorer
  "`(fn [query texts])` when the adapter is active, else nil. The function answers
   `{:scores [float …]}` (cosine of the query and each text), `{:pending n}` when `n`
   texts have no vector yet, or nil when the adapter fails. It answers at once; with
   `:wait?` it waits up to `:timeout-ms` for the pending ones."
  ([] (scorer {}))
  ([{:keys [wait? timeout-ms] :or {timeout-ms default-timeout-ms}}]
   (when (active?)
     (fn [query texts]
       (let [ask (fn []
                   (when-let [r (request {"query" query "texts" (vec texts)})]
                     (cond
                       (get r "scores") {:scores (get r "scores")}
                       (get r "pending") {:pending (get r "pending")})))]
         (if wait? (await-answer ask timeout-ms poll-ms) (ask)))))))

(defn embedder
  "`(fn [texts] [[float …] …])` when the adapter is active, else nil. The function waits up
   to `:timeout-ms` for the texts whose vectors are still being computed (`await-answer`,
   like `scorer` with `:wait?`) and answers the vectors in the order asked; it answers nil
   when the adapter fails, when the deadline passes, or when there are no texts. It never
   answers `{:pending n}`."
  ([] (embedder {}))
  ([{:keys [timeout-ms] :or {timeout-ms default-timeout-ms}}]
   (when (active?)
     (fn [texts]
       (when (seq texts)
         (let [ask (fn []
                     (when-let [r (request {"texts" (vec texts)})]
                       (cond
                         (get r "vectors") {:vectors (get r "vectors")}
                         (get r "pending") {:pending (get r "pending")})))]
           (some-> (await-answer ask timeout-ms poll-ms) :vectors)))))))
