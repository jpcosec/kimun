(ns kimun.watermark.core
  "Watermark of a project's sources over git blobs, comparison between two of
   them and the `prov:Activity` record of a mutation."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.canon :as canon]
            [kimun.kernel.interface.merkle :as merkle]
            [kimun.git.interface :as git]
            [kimun.include.interface :as include]
            [kimun.versioned-write.interface.write :as write-seen]
            [kimun.tree-sitter.interface :as ts]))

(def schema-version
  "Schema + extractor version included in every persisted `:kimun/watermark`."
  "3")

;; ---------------------------------------------------------------------------
;; Watermark computation (never touches .kimun/seen.edn)

(defn- clean-rel
  "Normalizes relative file path by trimming leading `./` and backslashes."
  [p]
  (-> (str p)
      (str/replace "\\" "/")
      (str/replace #"^(\./)+" "")))

(defn- decl-fingerprint
  "Canonical SHA-256 fingerprint over sorted declaration sources `{:file :text}`."
  [host decl-sources]
  (let [entries (->> (or decl-sources [])
                     (map (fn [{:keys [file text]}]
                            [(clean-rel file) (str text)]))
                     (sort-by first)
                     vec)]
    (canon/digest host {:schema-version schema-version
                        :parser-version ts/parser-version
                        :declarations entries})))

(defn- git-blob
  "The git blob hash of `bytes`, in the object format of the hash `like`."
  [like ^bytes bytes]
  (let [md (java.security.MessageDigest/getInstance (if (= 64 (count like)) "SHA-256" "SHA-1"))]
    (.update md (.getBytes (str "blob " (alength bytes) "\u0000") "UTF-8"))
    (str/join (map #(format "%02x" (bit-and % 0xff)) (.digest md bytes)))))

(defn- mark-of
  "The entry of a file whose content is `bytes`: `known`, its entry until now, when it
   says that content, else its SHA-256."
  [known ^bytes bytes]
  (let [sha (str "sha256:" (write-seen/content-hash bytes))]
    (if (and known (not= known sha) (= known (git-blob known bytes)))
      known
      sha)))

(defn- kept-form
  "`mark`, the entry computed for the file `f`, or `known`, its entry until now, when
   the two are written differently (a git blob hash and a SHA-256 of the same content
   are not equal) and `known` says the content `f` has."
  [known mark ^java.io.File f]
  (if (and known
           (not= known mark)
           (not= (str/starts-with? known "sha256:") (str/starts-with? mark "sha256:"))
           (not= "unreadable" known)
           (not= "unreadable" mark)
           (= known (mark-of known (fs/read-all-bytes (str f)))))
    known
    mark))

(defn compute
  "Computes the current project watermark without opening clean git-tracked
   files: `{:schema-version :parser-version :head :decl-fp :files {path sha}}`.
   Clean tracked files keep their git blob SHA; dirty/staged/untracked files
   in `file-paths` use their working-tree byte SHA-256. `known` is the `:files` of
   the watermark kept until now: a file whose entry there says the content it has
   keeps that entry, however it is written, so a file that did not change never
   looks changed because a sync wrote its entry one way and this one the other."
  ([host root decl-sources file-paths] (compute host root decl-sources file-paths nil))
  ([host root decl-sources file-paths known]
  (let [head (try (git/repo-head root)
                  (catch clojure.lang.ExceptionInfo _ nil))
        clean-blobs (or (when head (git/blob-hashes root [".kimun"])) {})
        dirty-paths (if head
                      (into #{}
                            (comp (map :path) (remove str/blank?))
                            (git/changed-since root head [".kimun"]))
                      (set file-paths))
        candidates (into #{}
                         (comp (map clean-rel)
                               (remove #(str/starts-with? % "kimun/")))
                         file-paths)
        files-map (reduce (fn [m p]
                            (let [^java.io.File f (include/file-of root p)
                                  as-known #(kept-form (get known p) % f)]
                              (cond
                                (and (.isFile f) (not (.canRead f)))
                                (assoc m p "unreadable")

                                (and (contains? clean-blobs p) (not (contains? dirty-paths p)))
                                (assoc m p (as-known (get clean-blobs p)))

                                :else
                                (if-let [h (write-seen/file-hash f)]
                                  (assoc m p (as-known (str "sha256:" h)))
                                  m))))
                          {}
                          (sort candidates))
        files-tree (merkle/build-tree host files-map)
        decl-leaves (into {}
                          (map (fn [{:keys [file text]}]
                                 [(clean-rel file) (canon/digest host (str text))]))
                          (or decl-sources []))]
    {:schema-version schema-version
     :parser-version ts/parser-version
     :head head
     :decl-fp (decl-fingerprint host decl-sources)
     :decl-merkle-root (:root (merkle/build-tree host decl-leaves))
     :merkle-root (:root files-tree)
     :files-tree files-tree
     :files files-map})))

(defn diff
  "Compares persisted `old-wm` with `new-wm` returning `{:mode :noop|:incremental-files|:rebuild
   :changed-files #{...} :deleted-files #{...}}`."
  [old-wm new-wm]
  (cond
    (or (nil? old-wm)
        (not= (:schema-version old-wm) (:schema-version new-wm))
        (not= (:parser-version old-wm) (:parser-version new-wm))
        (not= (:decl-fp old-wm) (:decl-fp new-wm)))
    {:mode :rebuild
     :changed-files (set (keys (:files new-wm)))
     :deleted-files #{}}

    (and (:files-tree old-wm) (:files-tree new-wm))
    (let [{:keys [changed? changed-branches changed-leaves deleted-leaves]}
          (merkle/diff-trees (:files-tree old-wm) (:files-tree new-wm))]
      (if-not changed?
        {:mode :noop :changed-files #{} :deleted-files #{}}
        {:mode :incremental-files
         :changed-branches changed-branches
         :changed-files changed-leaves
         :deleted-files deleted-leaves}))

    (= (:files old-wm) (:files new-wm))
    {:mode :noop :changed-files #{} :deleted-files #{}}

    :else
    (let [old-f (or (:files old-wm) {})
          new-f (or (:files new-wm) {})
          deleted (into #{} (remove #(contains? new-f %)) (keys old-f))
          changed (into #{}
                        (filter (fn [p] (not= (get old-f p) (get new-f p))))
                        (keys new-f))]
      {:mode :incremental-files
       :changed-files changed
       :deleted-files deleted})))

;; ---------------------------------------------------------------------------
;; Stat signature: what changed on disk, without git

(def ^:private stat-skipped-names
  "Names the stat walk never enters nor stats: git's own data and kimun's store."
  #{".git" ".kimun"})

(defn- stat-of
  "`[mtime size ctime]` of `f`, in nanoseconds for the times, read in one call; ctime
   moves with a write that keeps the other two, so two same-millisecond same-length
   edits still differ."
  [^java.io.File f]
  (try (let [a (java.nio.file.Files/readAttributes (.toPath f) "unix:lastModifiedTime,size,ctime"
                                                   (make-array java.nio.file.LinkOption 0))
             nano (fn [k] (let [i (.toInstant ^java.nio.file.attribute.FileTime (.get ^java.util.Map a k))]
                            (+ (* 1000000000 (.getEpochSecond i)) (.getNano i))))]
         [(nano "lastModifiedTime") (if (.canRead f) (.get ^java.util.Map a "size") -1) (nano "ctime")])
       ;; gone meanwhile, or a file system without these attributes
       (catch Exception _ [(.lastModified f) (.length f) 0])))

(defn- walk-stats
  "Stats of every file under `dir` as `{rel [mtime size ctime]}`, relative to `dir` and
   prefixed with `prefix`, never entering `.git`/`.kimun`, the paths of `ignored` (relative
   to `prefix`, so a caller walking a `:sources` folder passes its `@name/…` entries), nor
   following a linked directory (a link cannot cycle it). The ignore file of a skipped
   directory is still stat'ed, so a change of the rule that closes it is seen."
  ([^java.io.File dir] (walk-stats dir #{} ""))
  ([^java.io.File dir ignored prefix]
   (let [out (volatile! (transient {}))]
     (letfn [(visit [^java.io.File f ^String rel]
               (let [nm (.getName f)]
                 (when-not (contains? stat-skipped-names nm)
                   (cond
                     (fs/sym-link? f)
                     (when (.isFile f)
                       (vswap! out assoc! rel (stat-of f)))

                     (.isDirectory f)
                     (if (contains? ignored rel)
                       (let [gi (java.io.File. f include/ignore-file)]
                         (when (.isFile gi)
                           (vswap! out assoc! (str rel "/" include/ignore-file) (stat-of gi))))
                       (when-let [cs (.listFiles f)]
                         (doseq [^java.io.File c cs]
                           (visit c (str rel "/" (.getName c))))))

                     (.isFile f)
                     (when-not (contains? ignored rel)
                       (vswap! out assoc! rel (stat-of f)))))))]
       (when-let [cs (.listFiles dir)]
         (doseq [^java.io.File c cs]
           (visit c (if (str/blank? prefix) (.getName c) (str prefix "/" (.getName c))))))
       (persistent! @out)))))

(defn ignored-skip-set
  "The paths a stat walk of `root` must not enter nor stat because git ignores them and
   `kimun.include.edn` does not mark them `:generated` (`include/unreadable-ignored`):
   the project's own, plus each declared `:sources` folder's — a source that is a git
   repository has ignore rules of its own — under its `@name/…` name. Computed with git;
   the signature keeps it (`stat-signature`), so the fast walk needs no git."
  [root]
  (into (or (include/unreadable-ignored root) #{})
        (mapcat (fn [[name declared]]
                  (let [fp (fs/path declared)
                        abs (str (if (fs/absolute? fp) fp (fs/path root declared)))]
                    (when (.isDirectory (java.io.File. abs))
                      (map #(str "@" name "/" %)
                           (or (include/unreadable-ignored abs) #{}))))))
        (include/source-decls root)))

(defn stat-signature
  "Stats of everything a session of `root` may read, walking the disk without git:
   every file under `root` (project files, declarations, lock, include and ignore
   rules) except `.git`/`.kimun` and the paths of `ignored` (`ignored-skip-set`: what git
   ignores and no `:generated` glob marks, so it cannot be read), the files of each
   declared `:sources` folder under their `@name/…` names (same skip set), the files of
   `extra-files` (`{:rel label :abs path}`, the `pkg.edn` and `.clj` entry of each
   `kimun.lock.edn` package, inside or outside `root`), and `.git/info/exclude` when it
   is a plain file. Returns `{:stats {rel [mtime size ctime]} :ignored ignored}`; equal
   signatures mean nothing the session may read changed on disk. A commit or a branch
   change that touches no file does not change it; a change of an ignore rule does (the
   rules are stat'ed, also the one of a closed folder), and the slow path then recomputes
   `ignored-skip-set` and keeps the new signature."
  ([root] (stat-signature root nil nil))
  ([root extra-files] (stat-signature root extra-files nil))
  ([root extra-files ignored]
   (let [ignored (or ignored #{})
         own (walk-stats (java.io.File. (str root)) ignored "")
         srcs (into {}
                    (mapcat (fn [[name declared]]
                              (let [fp (fs/path declared)
                                    abs (str (if (fs/absolute? fp) fp (fs/path root declared)))]
                                (when (.isDirectory (java.io.File. abs))
                                  (concat (walk-stats (java.io.File. abs) ignored (str "@" name))
                                          (let [f (fs/file abs ".git" "info" "exclude")]
                                            (when (fs/regular-file? f)
                                              {(str "@" name "/.git/info/exclude") (stat-of f)})))))))
                    (include/source-decls root))
         locks (into {}
                     (keep (fn [{:keys [rel abs]}]
                             (let [f (java.io.File. (str abs))]
                               (when (.isFile f) [rel (stat-of f)]))))
                     extra-files)
         exclude (let [f (fs/file root ".git" "info" "exclude")]
                   (when (fs/regular-file? f)
                     {".git/info/exclude" (stat-of f)}))]
     {:stats (into {} (concat own srcs locks exclude))
      :ignored ignored})))

;; ---------------------------------------------------------------------------
;; A watermark kept up to date file by file, saying the content that was read

(defn- re-root
  "`wm` with a `:merkle-root` that tells its `:files` apart from the ones of `old`."
  [host old wm]
  (let [a (:files old)
        b (:files wm)
        changes (into (sorted-map)
                      (comp (distinct) (remove #(= (get a %) (get b %))) (map (fn [p] [p (get b p "absent")])))
                      (concat (keys a) (keys b)))]
    (cond-> (dissoc wm :files-tree)
      (seq changes) (assoc :merkle-root (canon/digest host {:root (:merkle-root old) :changes changes})))))

(defn observe
  "`wm` with the entries of `paths` as the files under `root` are now, without those of
   `gone`, which the project no longer has, whether deleted or now ignored by git, and
   with the commit HEAD is at now: what a sync takes before reading them."
  [host root wm paths gone]
  (re-root host wm
           (update (assoc wm :head (try (git/repo-head root)
                                        (catch clojure.lang.ExceptionInfo _ nil)))
                   :files
                   (fn [files]
                     (reduce (fn [m p]
                               (let [p (clean-rel p)
                                     ^java.io.File f (include/file-of root p)]
                                 (cond
                                   (str/starts-with? p "kimun/") m
                                   (not (.isFile f)) (dissoc m p)
                                   (not (.canRead f)) (assoc m p "unreadable")
                                   :else (assoc m p (mark-of (get m p) (fs/read-all-bytes (str f)))))))
                             (apply dissoc (or files {}) (map clean-rel gone))
                             paths)))))

(defn as-read
  "`wm` saying, for every path of `read` (`{path text}`), the text that was read, which
   may no longer be the one on disk."
  [host wm read]
  (re-root host wm
           (update wm :files
                   (fn [files]
                     (reduce-kv (fn [m p text]
                                  (let [p (clean-rel p)]
                                    (if (or (nil? text) (str/starts-with? p "kimun/"))
                                      m
                                      (assoc m p (mark-of (get m p) (.getBytes ^String text "UTF-8"))))))
                                (or files {})
                                read)))))

;; ---------------------------------------------------------------------------
;; PROV activity helper

(defn prov-activity
  "Builds a normalized `prov:Activity` record for an actor mutation/delta."
  [host {:keys [actor at retract-sources asserted-ids used-hashes]}]
  (let [at-ts (or at (str (java.time.Instant/now)))
        actor-str (or (when (not (str/blank? (str actor))) (str actor)) "kimun")
        base {:actor actor-str
              :at at-ts
              :retract-sources (vec (sort (or retract-sources [])))
              :generated (vec (sort (or asserted-ids [])))
              :used (vec (sort-by first (or used-hashes {})))}
        id (canon/digest host base)]
    (assoc base :id id)))
