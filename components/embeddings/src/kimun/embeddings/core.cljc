(ns kimun.embeddings.core
  "The optional embeddings adapter (owner, 2026-12-16: «embeddings es opcional (igual que
   jev) pero tienen que ofrecerse y usarse apenas esten activos»): the long-lived Python
   process `adapters/embeddings/kimun_embeddings.py` (fastembed, a multilingual model), one
   JSON request per line, like the semantic adapter of `kimun.semantic-engine.process`.

   It is **active** when its interpreter exists — `$KIMUN_EMBEDDINGS_PYTHON`, else
   `<repo>/adapters/embeddings/.venv/bin/python` (`bb embeddings-env` creates it) — and
   `KIMUN_EMBEDDINGS` is not `0`. `embedder` answers a function `(fn [texts] vectors)`
   (L2-normalized vectors) when active, nil otherwise: a caller that gets nil stays lexical.
   A failing adapter makes the function return nil (the caller falls back), never throw.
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
  "How long one embedding request may take (the first one loads the model)."
  120000)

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
  "Sends `texts`, answers the parsed answer map or nil (timeout, dead process, error)."
  [texts timeout-ms]
  (locking lock
    (let [{:keys [writer reader proc]} (or (when-let [s @state] (when (p/alive? (:proc s)) s))
                                           (do (stop!) (start!)))
          id (swap! next-id inc)]
      (try
        (.write ^java.io.Writer writer (str (json/generate-string {"id" id "texts" (vec texts)}) "\n"))
        (.flush ^java.io.Writer writer)
        (let [answer (future
                       (loop []
                         (when-let [line (.readLine ^java.io.BufferedReader reader)]
                           (let [m (try (json/parse-string line) (catch Exception _ nil))]
                             (if (and (map? m) (= id (get m "id"))) m (recur))))))
              r (deref answer timeout-ms ::timeout)]
          (if (or (= ::timeout r) (nil? r) (contains? r "error"))
            (do (when (= ::timeout r) (future-cancel answer) (stop!)) nil)
            r))
        (catch Exception _ (stop!) nil)))))

(defn embedder
  "`(fn [texts] [[float …] …])` when the adapter is active, else nil. The function answers
   nil when the adapter fails, so a caller can fall back."
  ([] (embedder {}))
  ([{:keys [timeout-ms] :or {timeout-ms default-timeout-ms}}]
   (when (active?)
     (fn [texts]
       (when (seq texts)
         (some-> (request texts timeout-ms) (get "vectors")))))))
