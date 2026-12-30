(ns kimun.service.boot
  "What the service of a checkout does before loading itself: its compiled classes as a
   by-product of the load. The launcher (`kimun.service-link.interface/service-command`)
   names in the system property kimun.classes the directory of this build and, when it was not there, puts
   first on the classpath one of this launch, also the compile path: every namespace of the
   bricks is compiled into it and it is published whole with a rename. Each directory in use
   is held by a shared lock on `<dir>.lock`, so that those of other builds are deleted only
   when no service reads them. Requires nothing of kimun: what it loads would not be
   compiled. Whatever fails here, the service starts from sources."
  (:require [clojure.java.io :as io]
            [clojure.string :as str])
  (:import [java.io File]
           [java.nio.channels FileChannel FileLock OverlappingFileLockException]
           [java.nio.file CopyOption Files LinkOption OpenOption StandardCopyOption StandardOpenOption]
           [java.nio.file.attribute FileAttribute]))

(def ^:private unused-before-ms
  "How old a directory nobody holds must be to be deleted: a launch makes its own before the
   service that will hold it runs."
  (* 10 60 1000))

(def ^:private held
  "The locks of this process, kept until it ends."
  (atom []))

(defn- lock-file
  "The file whose lock holds directory `dir`: a staging copy goes with the one it is made from."
  ^File [dir]
  (io/file (str (str/replace (str dir) #"\.(staging|trash)$" "") ".lock")))

(defn- lock!
  "The lock on `file`, shared or not, or nil when it is held against that."
  ^FileLock [^File file shared?]
  (let [ch (FileChannel/open (.toPath file)
                             (into-array OpenOption [StandardOpenOption/CREATE
                                                     StandardOpenOption/READ
                                                     StandardOpenOption/WRITE]))]
    (or (try (.tryLock ch 0 Long/MAX_VALUE (boolean shared?))
             (catch OverlappingFileLockException _ nil))
        (do (.close ch) nil))))

(defn- delete-tree!
  "Deletes directory `dir` with all it holds."
  [^File dir]
  (when (.isDirectory dir)
    (run! delete-tree! (.listFiles dir)))
  (.delete dir))

(defn- move!
  "Renames directory `from` to `to` in one step; throws when `to` holds something."
  [^File from ^File to]
  (Files/move (.toPath from) (.toPath to) (into-array CopyOption [StandardCopyOption/ATOMIC_MOVE])))

(defn- link-tree!
  "Makes `to` with a hard link to every file under directory `from`."
  [^File from ^File to]
  (if (.isDirectory from)
    (do (Files/createDirectories (.toPath to) (make-array FileAttribute 0))
        (doseq [^File f (.listFiles from)]
          (link-tree! f (io/file to (.getName f)))))
    (Files/createLink (.toPath to) (.toPath from))))

(defn- brick-namespaces
  "Every namespace of the `src` of a brick on the classpath."
  []
  (for [entry (str/split (System/getProperty "java.class.path") (re-pattern File/pathSeparator))
        :when (re-find #"/(components|bases)/[^/]+/src$" entry)
        ^File f (file-seq (io/file entry))
        :let [path (str f)]
        :when (re-find #"\.cljc?$" path)]
    (-> (subs path (inc (count entry)))
        (str/replace #"\.cljc?$" "")
        (str/replace "_" "-")
        (str/replace "/" ".")
        symbol)))

(defn- compile-all!
  "Loads every namespace of the service writing its classes, those resolved on first use too."
  []
  (binding [*compile-files* true]
    (run! require (brick-namespaces))
    (require 'datomic.client.api 'datomic.local)))

(defn- publish!
  "Puts at `final` the classes of `dir`, whole or not at all, unless the sources changed since
   the launch named them. Another service may have published first."
  [^File dir ^File final build]
  (when (= build ((requiring-resolve 'kimun.service-link.interface/build-id)))
    (let [staging (io/file (str dir ".staging"))
          ;; Clojure loads a class only when it is newer than its source, and a checkout
          ;; moves dates without moving what the key is made of
          later (+ (System/currentTimeMillis) (* 100 365 24 60 60 1000))]
      (try
        (doseq [^File f (file-seq dir)
                :when (str/ends-with? (.getName f) "__init.class")]
          (.setLastModified f later))
        (link-tree! dir staging)
        (move! staging final)
        (catch java.io.IOException _
          (delete-tree! staging))))))

(defn- delete-unused!
  "Deletes the directories next to `final` that no service holds: those of older builds and
   what launches cut short left."
  [^File final ^File own]
  (let [before (- (System/currentTimeMillis) unused-before-ms)]
    (doseq [^File d (.listFiles (.getParentFile final))
            :when (and (.isDirectory d)
                       (not (contains? (set [(str final) (str own) (str own ".staging")]) (str d)))
                       (< (.lastModified d) before))]
      (let [file (lock-file d)]
        (when-let [lock (lock! file false)]
          (try
            (let [trash (if (str/ends-with? (str d) ".trash") d (io/file (str d ".trash")))]
              (when-not (= trash d)
                (move! d trash))
              (delete-tree! trash)
              (.delete file))
            (finally (.close (.channel lock)))))))))

(defn load!
  "Holds the classes this service runs, compiles and publishes them when the launch asks it,
   and deletes those nobody uses. Nothing without the property kimun.classes."
  []
  (when-let [target (System/getProperty "kimun.classes")]
    (let [final (io/file target)
          compile-dir (some-> (System/getProperty "clojure.compile.path") io/file)
          own (or compile-dir final)]
      (try
        (when-let [lock (lock! (lock-file own) true)]
          (swap! held conj lock))
        (when compile-dir
          (compile-all!)
          (publish! compile-dir final (System/getProperty "kimun.classes.build")))
        (doto (Thread. ^Runnable (fn []
                                   (try (delete-unused! final own)
                                        (catch Throwable _ nil)))
                       "kimun-classes-cleanup")
          (.setDaemon true)
          (.start))
        (catch Throwable t
          (binding [*out* *err*]
            (println "kimun: no compiled classes, loading from sources:" (ex-message t)))
          ;; a class cut short would be read as whole
          (when compile-dir
            (delete-tree! compile-dir)))))
    nil))
