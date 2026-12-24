(ns kimun.service-link.core
  "The link between a client and the service (docs/v2/drafts/diseno-servicio-y-cli.md): the
   framing of a response, the identity of a build and the command that launches the service.
   In a checkout the service runs on the JVM with the classpath of `projects/service`; in an
   installed bundle, with the runtime and jar of the client."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.command.interface :as command]
            [kimun.host.interface :as host])
  (:import [java.io BufferedReader]))

(def protocol-version
  "The version of the protocol spoken over the socket. Raise it when a request or a
   response changes shape."
  1)

(def default-idle-ms
  "Default inactivity timeout (5 minutes) before a service exits."
  300000)

(defn write-response!
  "Writes response map `resp` to `w`: one JSON line, its `:output` replaced by
   `:output-chars` (the length), then the output itself, raw. The output never goes
   inside the JSON: escaped there, a 23 MB `declare read` passed the JSON reader's
   20 M-char string limit, the client failed to parse it and silently ran the
   command locally (2026-12-09)."
  [^java.io.Writer w resp]
  (let [output (:output resp)]
    (.write w (str (json/generate-string (cond-> (dissoc resp :output)
                                           (string? output) (assoc :output-chars (count output))))
                   "\n"))
    (when (string? output) (.write w ^String output))
    (.flush w)))

(defn read-response
  "Reads a response written by `write-response!` from `r` (or a plain JSON line):
   the map with `:output` back, or nil when empty."
  [^BufferedReader r]
  (when-let [line (.readLine r)]
    (let [head (json/parse-string line true)]
      (if-let [n (:output-chars head)]
        (let [buf (char-array n)]
          (loop [off 0]
            (when (< off n)
              (let [k (.read r buf (int off) (int (- n off)))]
                (when (neg? k)
                  (throw (ex-info "resident response ended early" {:expected n :read off})))
                (recur (+ off k)))))
          (-> head (dissoc :output-chars) (assoc :output (String. buf))))
        head))))

(defn- checkout-root
  "The checkout these sources are read from, or nil when they come from a jar."
  []
  (when-let [url (io/resource "kimun/service_link/core.cljc")]
    (when (= "file" (.getProtocol url))
      ;; <root>/components/service-link/src/kimun/service_link/core.cljc
      (let [root (nth (iterate fs/parent (fs/path (.toURI url))) 6)]
        (when (fs/regular-file? (fs/path root "projects" "service" "deps.edn"))
          (str root))))))

(defn- read-deps
  "The `deps.edn` of directory `dir`."
  [dir]
  (edn/read-string (slurp (str (fs/path dir "deps.edn")))))

(defn- brick-dirs
  "The directories of the bricks `projects/service` of checkout `root` includes."
  [root]
  (let [project (fs/path root "projects" "service")]
    (vec (sort (for [{:local/keys [root]} (vals (:deps (read-deps project)))
                     :when root]
                 (str (fs/normalize (fs/path project root))))))))

(defn- digest
  "One digest of `files`: their paths relative to `root` and their contents."
  [root files]
  (host/sha256-str
   (str/join "\n" (for [f (sort (map str files))]
                    (str (fs/relativize root f) " " (host/sha256-file f))))))

(defn- source-files
  "Every file the service of checkout `root` is made of."
  [root]
  (cons (fs/path root "projects" "service" "deps.edn")
        (for [brick (brick-dirs root)
              ;; a brick without `src` is only resources, at its own directory
              sub ["src" "resources" "."]
              :let [dir (fs/path brick sub)]
              :when (and (fs/directory? dir)
                         (or (not= "." sub) (not (fs/directory? (fs/path brick "src")))))
              f (fs/glob dir "**")
              :when (fs/regular-file? f)]
          (fs/normalize f))))

(defn build-id
  "The identity of the build of the service this process would launch: the digest of the
   sources of `projects/service` in a checkout, of the jar when installed. \"unknown\" for a
   classpath that is neither."
  []
  (if-let [root (checkout-root)]
    (digest root (source-files root))
    (let [jar (System/getProperty "java.class.path")]
      (if (and jar (fs/regular-file? jar))
        (host/sha256-file jar)
        "unknown"))))

(defn- classpath
  "The classpath of `projects/service` in checkout `root`, as `clojure -Spath` gives it,
   kept in `.cpcache` under the digest of its `deps.edn` files."
  [root]
  (let [deps (map #(fs/path % "deps.edn") (cons (fs/path root "projects" "service") (brick-dirs root)))
        cached (fs/path root ".cpcache" (str "kimun-service-" (subs (digest root (filter fs/exists? deps)) 0 16) ".cp"))
        usable (fn [cp] (and (not (str/blank? cp)) (every? fs/exists? (str/split cp #":"))))
        kept (when (fs/exists? cached) (str/trim (slurp (str cached))))]
    (if (and kept (usable kept))
      kept
      (let [{:keys [exit out err]} (process/shell {:dir (str (fs/path root "projects" "service"))
                                                   :out :string :err :string :continue true}
                                                  "clojure" "-Spath")]
        (when-not (zero? exit)
          (throw (ex-info (str "`clojure -Spath` of projects/service failed: " (str/trim err)) {:exit exit})))
        (fs/create-dirs (fs/parent cached))
        (spit (str cached) out)
        (str/trim out)))))

(defn service-command
  "The command vector that runs the service with the arguments `args`."
  [args]
  (if-let [root (checkout-root)]
    ;; babashka.config is how the components find the pod of the checkout
    (into ["java" (str "-Dbabashka.config=" (fs/path root "bb.edn"))
           "-cp" (classpath root) "clojure.main" "-m" "kimun.service.core"]
          args)
    (command/launch-command 'kimun.service.core args {:config? true})))
