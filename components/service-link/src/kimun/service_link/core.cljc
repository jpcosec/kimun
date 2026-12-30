(ns kimun.service-link.core
  "The link between a client and the service (docs/v2/drafts/diseno-servicio-y-cli.md): the
   framing of requests and responses, sending one, the identity of a build and the command
   that launches the service. It needs no other brick, so the client carries none of the
   domain. A request is one JSON line, followed by `:input-chars` raw
   characters of input when it says so. A response is any number of parts, each a
   `{:part \"out\"|\"err\" :output-chars n}` line and its raw text, and one closing line.
   The service runs on the JVM: in a checkout with the classpath of `projects/service`; in an
   installed bundle, from the service jar that sits next to the jar of the client."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import [java.io BufferedReader InputStream]
           [java.net StandardProtocolFamily UnixDomainSocketAddress]
           [java.nio ByteBuffer]
           [java.nio.channels Channels SocketChannel WritableByteChannel]))

(def protocol-version
  "The version of the protocol spoken over the socket. Raise it when a request or a
   response changes shape."
  2)

(def default-idle-ms
  "Default inactivity timeout (5 minutes) before a service exits."
  300000)

(defn- write-bytes!
  "Writes the first `n` bytes of `b` to `ch`, directly: the streams of `Channels` share a lock
   with a read that is blocked on the same socket."
  [^WritableByteChannel ch ^bytes b n]
  (let [buf (ByteBuffer/wrap b 0 (int n))]
    (while (.hasRemaining buf)
      (.write ch buf))))

(defn- send-text!
  "Writes string `s` to `ch` as UTF-8, one writer at a time."
  [ch ^String s]
  (let [b (.getBytes s "UTF-8")]
    (locking ch
      (write-bytes! ch b (alength b)))))

(defn write-response!
  "Writes response map `resp` to channel `ch`: one JSON line, its `:output` replaced by
   `:output-chars` (the length), then the output itself, raw. The output never goes
   inside the JSON: escaped there, a 23 MB `declare read` passed the JSON reader's
   20 M-char string limit, the client failed to parse it and silently ran the
   command locally (2026-12-09)."
  [ch resp]
  (let [output (:output resp)]
    (send-text! ch (str (json/generate-string (cond-> (dissoc resp :output)
                                                (string? output) (assoc :output-chars (count output))))
                        "\n"
                        output))))

(defn- read-chars
  "Exactly `n` characters of `r` as a string."
  [^BufferedReader r n]
  (let [buf (char-array n)]
    (loop [off 0]
      (when (< off n)
        (let [k (.read r buf (int off) (int (- n off)))]
          (when (neg? k)
            (throw (ex-info "resident response ended early" {:expected n :read off})))
          (recur (+ off k)))))
    (String. buf)))

(defn read-response
  "Reads a response from `r`: hands each part to `(on-part \"out\"|\"err\" text)` and returns
   the closing map with `:output` back, or nil when the connection ended before it."
  ([r] (read-response r nil))
  ([^BufferedReader r on-part]
   (when-let [line (.readLine r)]
     (let [head (json/parse-string line true)
           output (some->> (:output-chars head) (read-chars r))]
       (if-let [part (:part head)]
         (do (when on-part (on-part part output))
             (recur r on-part))
         (cond-> (dissoc head :output-chars)
           output (assoc :output output)))))))

(defn read-input
  "The input that follows request `req` on `r`, or nil when it carries none."
  [req r]
  (some->> (:input-chars req) (read-chars r)))

(defn- pump!
  "Copies `in` to `ch` in a daemon thread and then closes the sending half of `ch`."
  [^InputStream in ^SocketChannel ch]
  (doto (Thread. ^Runnable
                 (fn []
                   (try
                     (let [b (byte-array 8192)]
                       (loop []
                         (let [n (.read in b)]
                           (when-not (neg? n)
                             (write-bytes! ch b n)
                             (recur)))))
                     (.shutdownOutput ch)
                     ;; the service closed first: what is left of the input has no reader
                     (catch Throwable _ nil)))
                 "kimun-stdin")
    (.setDaemon true)
    (.start)))

(defn send-request
  "Sends request map `req` over Unix domain socket `sock-path` and returns the response map,
   or nil when not connected. Options: `:input`, a function called once connected whose string
   goes with the request; `:stdin`, a stream relayed as it arrives after the request;
   `:on-part`, what gets the parts of the response. Once the request has left whole, any way
   of getting no response throws an `ex-info` with `:sent true`."
  ([sock-path req] (send-request sock-path req {}))
  ([sock-path req {:keys [input stdin on-part]}]
   (let [addr (UnixDomainSocketAddress/of (str sock-path))
         ch (SocketChannel/open StandardProtocolFamily/UNIX)]
     (try
       (when (.connect ch addr)
         (let [r (BufferedReader. (Channels/newReader ch "UTF-8"))
               text (when input (input))]
           (send-text! ch (str (json/generate-string (cond-> req text (assoc :input-chars (count text))))
                               "\n"
                               text))
           (when stdin (pump! stdin ch))
           (let [[resp cause] (try [(read-response r on-part) nil]
                                   (catch Exception e [nil e]))]
             (or resp
                 (throw (ex-info "the request was sent and no response came" {:sent true} cause))))))
       (finally
         (try (.close ch) (catch Throwable _ nil)))))))

(def min-java
  "The oldest Java that runs the service: the one CI tests with."
  21)

(def service-jar-name
  "The file name of the service jar in the `lib/` of a bundle; its digest is next to it,
   with `.sha256` appended."
  "kimun-service.jar")

(defn- hex
  "Lower-case hex of the bytes `b`."
  [^bytes b]
  (str/join (map #(format "%02x" (bit-and % 0xff)) b)))

(defn sha256-str
  "Lower-case hex SHA-256 of the UTF-8 encoding of `s`."
  [^String s]
  (hex (.digest (java.security.MessageDigest/getInstance "SHA-256") (.getBytes s "UTF-8"))))

(defn- sha256-file
  "Lower-case hex SHA-256 of the bytes of file `f`."
  [f]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream (fs/file f))]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update md buf 0 n)
              (recur))))))
    (hex (.digest md))))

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
  (sha256-str
   (str/join "\n" (for [f (sort (map str files))]
                    (str (fs/relativize root f) " " (sha256-file f))))))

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

(defn- service-jar
  "The service jar of the installed bundle this client runs from, or nil: it sits next to
   the jar of the client."
  []
  (let [own (System/getProperty "java.class.path")]
    (when (and own (fs/regular-file? own))
      (str (fs/path (fs/parent (fs/absolutize own)) service-jar-name)))))

(defn build-id
  "The identity of the build of the service this process would launch: the digest of the
   sources of `projects/service` in a checkout, of the service jar when installed (read from
   the file the release writes next to it). \"unknown\" for a classpath that is neither."
  []
  (if-let [root (checkout-root)]
    (digest root (source-files root))
    (let [jar (service-jar)
          kept (some-> jar (str ".sha256"))]
      (cond
        (and kept (fs/exists? kept)) (str/trim (slurp kept))
        (and jar (fs/regular-file? jar)) (sha256-file jar)
        :else "unknown"))))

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
      (let [{:keys [exit out err]}
            (try (process/shell {:dir (str (fs/path root "projects" "service"))
                                 :out :string :err :string :continue true}
                                "clojure" "-Spath")
                 (catch java.io.IOException e
                   {:exit 127 :err (str "a checkout needs the Clojure CLI: " (ex-message e))}))]
        (when-not (zero? exit)
          (throw (ex-info (str "`clojure -Spath` of projects/service failed: " (str/trim err)) {:exit exit})))
        (fs/create-dirs (fs/parent cached))
        (spit (str cached) out)
        (str/trim out)))))

(defn- java-version
  "What the java at `java` says of its version, or nil when it does not run."
  [java]
  (try
    (let [{:keys [err out]} (process/shell {:out :string :err :string :continue true} java "-version")]
      (str err out))
    (catch Exception _ nil)))

(defn- java-major
  "The major version of the text `java-version` answered, or nil when it does not say."
  [version]
  (some-> (re-find #"version \"(\d+)" (str version)) second parse-long))

(defn- checked-java
  "`{:java path :version text}` of the java that runs the service (`java-executable`)."
  [env]
  (let [home (not-empty (get env "JAVA_HOME"))
        path (not-empty (get env "PATH"))
        java (if home
               (let [j (fs/path home "bin" "java")]
                 (when (fs/executable? j) (str j)))
               (some-> (fs/which "java" (if path {:paths (str/split path (re-pattern java.io.File/pathSeparator))} {}))
                       str))
        need (str "kimun needs Java " min-java " or newer to run its service")]
    (when-not java
      (throw (ex-info (str need ": "
                           (if home
                             (str "JAVA_HOME=" home " has no bin/java")
                             "there is no `java` on PATH and JAVA_HOME is not set"))
                      {:type :resident/no-java})))
    (let [version (java-version java)
          major (java-major version)]
      (when (and major (< major min-java))
        (throw (ex-info (str need ": " java " is Java " major) {:type :resident/no-java})))
      {:java java :version version})))

(defn java-executable
  "The java that runs the service under the environment `env`: the one of `JAVA_HOME` when
   set, else the one on `PATH`. Throws `:resident/no-java` when there is none or it is older
   than `min-java`."
  [env]
  (:java (checked-java env)))

(defn- cache-home
  "The user's cache directory under `env`: `$XDG_CACHE_HOME` when absolute, else `~/.cache`."
  [env]
  (let [xdg (not-empty (get env "XDG_CACHE_HOME"))]
    (if (and xdg (fs/absolute? xdg))
      (fs/path xdg)
      (fs/path (or (not-empty (get env "HOME")) (System/getProperty "user.home")) ".cache"))))

(defn- compiled-classes
  "Where the service of checkout `root` keeps its compiled classes, outside the tree:
   `<cache>/kimun/classes/<checkout>/<key>`, the key one of the sources (`build`), the
   classpath and the java `version`. Returns `{:dir first-classpath-entry :properties [..]}`:
   the directory already published or, when there is none, a new one of this launch that
   `kimun.service.boot` compiles into and publishes. Nil when it cannot be made: the
   service then loads from sources."
  [root env build cp version]
  (try
    (let [final (fs/path (cache-home env) "kimun" "classes" (subs (sha256-str root) 0 16)
                         (subs (sha256-str (str/join "\n" [build cp version])) 0 32))
          published? (fs/directory? final)
          dir (if published? final (fs/path (str final ".tmp-" (random-uuid))))]
      ;; the JVM ignores a classpath entry that is not there when it starts
      (fs/create-dirs dir)
      {:dir (str dir)
       :properties (cond-> [(str "-Dkimun.classes=" final)
                            (str "-Dkimun.classes.build=" build)]
                     (not published?) (conj (str "-Dclojure.compile.path=" dir)))})
    (catch java.io.IOException _ nil)))

(defn service-command
  "The command vector that runs the service with the arguments `args` under the environment
   `env`. In a checkout it runs the compiled classes of its build (`compiled-classes`)."
  [args env]
  (let [{:keys [java version]} (checked-java env)]
    (if-let [root (checkout-root)]
      (let [cp (classpath root)
            {:keys [dir properties]} (compiled-classes root env (build-id) cp version)]
        ;; babashka.config is how the components find the pod of the checkout
        (-> [java (str "-Dbabashka.config=" (fs/path root "bb.edn"))]
            (into properties)
            (into ["-cp" (if dir (str dir java.io.File/pathSeparator cp) cp)
                   "clojure.main" "-e" "((requiring-resolve 'kimun.service.boot/load!))"
                   "-m" "kimun.service.core"])
            (into args)))
      (let [jar (service-jar)]
        (when-not (and jar (fs/regular-file? jar))
          (throw (ex-info (str "this installation has no service jar: " (or jar service-jar-name))
                          {:type :resident/unavailable})))
        (into [java "-jar" jar "-m" "kimun.service.core"] args)))))
