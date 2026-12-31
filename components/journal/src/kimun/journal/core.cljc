(ns kimun.journal.core
  "Provenance and revert for every write (K1): the single funnel `record-write!`
   through which all SDK/authoring writes pass, the activity log outside the
   working tree, and `revert!`.

   An activity is `{:id :actor :op :at :reason? :group? :reverts?
   :entries [{:path :before :after :created-dirs}]}` where `:before`/`:after`
   are `{:sha256 :git-blob}` or `:absent`. The log lives in the git ref
   `refs/kimun/activities` (one commit per activity, chained to the previous,
   its EDN plus a tree pointing at the before/after blobs) so `git gc` never
   prunes it and `git status` never sees it; with no git repository the
   fallback is `.kimun/activities/` (gitignored by project convention). There
   is no `kimun/activities.edn` file.

   A write says what it is going to do before touching any file (a directory
   under the git dir, or `.kimun/activities/pending/`, with the versions before and after):
   when the process dies in between, the next write or reading of the log
   commits the activity of the files that did change, and forgets the rest.

   Paths outside the project root are written only under external roots
   declared in `kimun.include.edn` (`:include/external-roots`) or given in
   opts; anything else raises `:write/outside-roots` and writes nothing."
  (:refer-clojure :exclude [revert!])
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.action.interface.hooks :as hooks]
            [kimun.kernel.interface.err :as err]
            [kimun.git.interface :as git]
            [kimun.graph-query.interface :as graph-query]
            [kimun.host.interface :as host]
            [kimun.include.interface :as include]
            [kimun.versioned-write.interface.write :as write-seen]
            [kimun.session.interface.session :as session]
            [kimun.watermark.interface :as watermark])
  (:import [java.nio.file Files StandardCopyOption]
           [java.nio.file StandardOpenOption]))

(def ref-name
  "The git ref of the activity log, outside the working tree."
  "refs/kimun/activities")

(defn now-iso
  "This instant as an ISO-8601 string (an activity's `:at`)."
  []
  (str (java.time.Instant/now)))

(defn- real-root [root]
  (fs/real-path (fs/absolutize root)))

(defn- abs-normalized
  "Lexically normalized absolute `fs/Path` of `p` (resolving `.`/`..`)."
  [p]
  (.normalize (fs/absolutize (str p))))

(defn include-external-roots
  "The `:include/external-roots` of `<root>/kimun.include.edn`, or [] when the
   file is absent/unreadable or declares none."
  [root]
  (let [f (fs/path root "kimun.include.edn")]
    (if (fs/regular-file? f)
      (try
        (vec (map str (or (:include/external-roots (edn/read-string (slurp (str f)))) [])))
        (catch Exception _ []))
      [])))

(defn- external-root-abs
  "Canonical absolute string of external root `r` (relative to `root`)."
  [root r]
  (str (write-seen/real-target
        (abs-normalized (if (fs/absolute? (fs/path (str r)))
                          (str r)
                          (str (fs/path (real-root root) (str r))))))))

(defn- under?
  "True when canonical absolute string `abs` is `root` itself or under it."
  [abs root]
  (or (= abs root) (str/starts-with? abs (str root "/"))))

(defn- relative-under
  "`abs` relative to the directory `root` (empty for itself), or nil outside it."
  [abs root]
  (when (under? abs root)
    (if (= abs root) "" (subs abs (inc (count root))))))

(defn- protected?
  "True when the relative path `rel` goes through `.git` or `.kimun`."
  [rel]
  (boolean (some #{".git" ".kimun"} (str/split (str/lower-case (str rel)) #"/"))))

(defn resolve-entry
  "Resolves entry `{:path p :delete? d}` against `root` and `opts`
   (`:external-roots`, `:allow-protected?`): `{:abs :path :external?}` of what
   the write changes, where `:path` is the project-relative path inside the root
   or the absolute path outside it. A write through symbolic links changes their
   target, so that is what is returned and checked; a delete removes the link
   named. Reads no file. Raises `:write/outside-roots` for any other outside
   path, and `:path/forbidden` for a path or link target through `.git`/
   `.kimun` (unless `:allow-protected?`) or a link leaving the project for a
   place not declared as external root."
  [root entry {:keys [external-roots allow-protected?]}]
  (let [p (str (:path entry))
        _ (when (or (str/blank? p) (str/includes? p "\u0000"))
            (err/raise :write/outside-roots "empty or invalid write path" {:path p}))
        _ (when (include/source-named? root p)
            (err/raise :path/forbidden
                       "a path naming a declared read-only source (@name/…) cannot be written"
                       {:path p}))
        rroot (real-root root)
        croot (str rroot)
        written (abs-normalized (if (fs/absolute? (fs/path p)) p (str (fs/path rroot p))))
        named (write-seen/entry-path written)
        target (if (:delete? entry) named (write-seen/real-target named))
        cand (str target)
        linked? (not= cand (str named))
        named-rel (relative-under (str named) croot)
        rel (relative-under cand croot)
        forbid (fn [why path] (err/raise :path/forbidden why {:path path}))]
    (when (and (not allow-protected?)
               (or (protected? named-rel) (protected? rel)))
      (forbid "path targets a protected directory" (or named-rel rel)))
    (when (and linked? (fs/directory? target))
      (err/raise :path/not-a-file (str p " is a link to a directory, not a file") {:path p}))
    (if rel
      (do (when (str/blank? rel)
            (forbid "path targets a protected directory" rel))
          {:abs target :path rel :external? false})
      (let [roots (vec (concat (map #(external-root-abs root %) (or external-roots []))
                               (map #(external-root-abs root %) (include-external-roots root))))
            hit (first (filter #(under? cand %) roots))]
        (when-not hit
          ;; named inside the project: a link, in any segment, takes it out
          (when-let [inside (relative-under (str written) croot)]
            (forbid "symlink target leaves project root" inside))
          (err/raise :write/outside-roots
                     (str "path `" p "` is outside the project and not under a declared external root")
                     {:path p
                      :external-roots roots}))
        (when (and linked? (not allow-protected?) (protected? (relative-under cand hit)))
          (forbid "symlink targets a protected dir" p))
        {:abs target :path cand :external? true :external-root hit}))))

(defn outside-project?
  "True when `path` resolves outside `root` (without raising): the routing
   test of the SDK writers."
  [root path opts]
  (try
    (:external? (resolve-entry root {:path path :delete? (:delete? opts)} opts))
    (catch clojure.lang.ExceptionInfo e
      (if (= :write/outside-roots (:type (ex-data e))) true (throw e)))))

(defn- ->bytes [x]
  (cond
    (nil? x) nil
    (bytes? x) x
    :else (.getBytes (str x) "UTF-8")))

(defn- read-bytes-if-exists [abs]
  (when (fs/regular-file? abs)
    (fs/read-all-bytes abs)))

(defn- read-state
  "What is at `abs`: `{:bytes b}` of a regular file, `{:bytes b :link? true}` of a
   symbolic link (`b` is the path it holds, not what is there), or nil."
  [abs]
  (if (fs/sym-link? abs)
    {:bytes (->bytes (str (fs/read-link abs))) :link? true}
    (when-let [bs (read-bytes-if-exists abs)]
      {:bytes bs})))

(defn- version-of
  "The `:before`/`:after` value of `bytes` (nil = `:absent`), of a link when `link?`."
  ([bs] (version-of bs false))
  ([bs link?]
   (if (nil? bs)
     :absent
     (cond-> {:sha256 (write-seen/content-hash bs) :git-blob nil}
       link? (assoc :link true)))))

(defn- disk-version [abs]
  (let [{:keys [bytes link?]} (read-state abs)]
    (version-of bytes link?)))

(defn- same-version? [a b]
  (cond
    (and (= :absent a) (= :absent b)) true
    (and (map? a) (map? b)) (and (= (:sha256 a) (:sha256 b))
                                 (= (boolean (:link a)) (boolean (:link b))))
    :else false))

(defn- missing-ancestors
  "Ancestor directories of `abs` (from `boundary`, exclusive) that do not
   exist yet, as store-path strings."
  [boundary abs]
  (let [b (str boundary)
        parent (str (fs/parent abs))]
    (loop [cur parent out []]
      (if (or (nil? cur) (= cur b) (not (str/starts-with? cur (str b "/"))))
        out
        (if (fs/exists? cur)
          out
          (recur (str (fs/parent cur)) (conj out cur)))))))

(defn- write-bytes-atomic! [abs ^bytes bs]
  (fs/create-dirs (fs/parent abs))
  (let [tmp (fs/path (fs/parent abs) (str "." (fs/file-name abs) ".tmp-" (System/nanoTime)))]
    (try
      (Files/write (.toPath (fs/file tmp)) bs (into-array StandardOpenOption []))
      (try
        (Files/move (.toPath (fs/file tmp)) (.toPath (fs/file abs))
                    (into-array java.nio.file.CopyOption
                                [StandardCopyOption/REPLACE_EXISTING StandardCopyOption/ATOMIC_MOVE]))
        (catch Exception _
          (Files/move (.toPath (fs/file tmp)) (.toPath (fs/file abs))
                      (into-array java.nio.file.CopyOption [StandardCopyOption/REPLACE_EXISTING]))))
      (finally
        (fs/delete-if-exists tmp)))))

(defn- put!
  "Leaves at `abs` the content `bs`, a link to it when `link?`, or nothing when nil."
  [abs ^bytes bs link?]
  (cond
    (nil? bs) (fs/delete-if-exists abs)
    link? (do (fs/delete-if-exists abs)
              (fs/create-sym-link abs (String. bs "UTF-8")))
    :else (write-bytes-atomic! abs bs)))

(defn- default-write!
  "Writes/deletes every prepared entry on disk (the funnel's own write)."
  [prepared]
  (doseq [{:keys [abs content delete?]} prepared]
    (if delete?
      (fs/delete-if-exists abs)
      (write-bytes-atomic! abs (->bytes content)))))

(defn- restore-snapshot!
  "Puts the prepared entries the write changed back to what they were (content,
   link or nothing), leaving the others alone, and removes directories the write
   created that are now empty."
  [prepared]
  (doseq [{:keys [abs before-bytes before-link?]} prepared]
    (try
      (when-not (same-version? (version-of before-bytes before-link?) (disk-version abs))
        (put! abs before-bytes before-link?))
      (catch Throwable _ nil)))
  (doseq [d (sort-by count > (distinct (mapcat :created-dirs prepared)))]
    (try
      (when (and (fs/directory? d) (empty? (fs/list-dir d)))
        (fs/delete d))
      (catch Throwable _ nil))))

;; ---------------------------------------------------------------------------
;; What a write is about to do, kept until its activity is committed

(def ^:private in-flight
  "The ids of the writes this process is in the middle of."
  (atom #{}))

(defn- pending-dir [root]
  (let [r (git/run root ["rev-parse" "--git-dir"])]
    (if (zero? (:exit r))
      (let [d (str/trim (str (:out r)))]
        (fs/path (if (fs/absolute? (fs/path d)) d (fs/path root d)) "kimun-pending"))
      (fs/path root ".kimun" "activities" "pending"))))

(defn- spit-atomic! [f ^bytes bs]
  (let [tmp (str f ".tmp")]
    (fs/write-bytes tmp bs)
    (fs/move tmp f {:replace-existing true :atomic-move true})))

(defn- blob-file [dir i version]
  (fs/path dir (str i "-" (name version))))

(defn- begin!
  "Keeps in `pending/<id>/` what `record` (entries with `:abs` and `:before-bytes`)
   is about to change. Returns `(fn [abs bytes])`, to call before each file is
   replaced (`bytes`) or deleted (nil)."
  [pending record]
  (let [dir (fs/path pending (:id record))
        entries (:entries record)
        index (into {} (map-indexed (fn [i e] [(str (:abs e)) [i e]])) entries)]
    (fs/create-dirs dir)
    (doseq [[i e] (map-indexed vector entries)
            :when (:before-bytes e)]
      (fs/write-bytes (blob-file dir i :before) (:before-bytes e)))
    (spit-atomic! (fs/path dir "intent.edn")
                  (.getBytes (pr-str (assoc record :entries
                                            (mapv (fn [e] {:path (:path e)
                                                           :abs (str (:abs e))
                                                           :before (version-of (:before-bytes e) (:before-link? e))
                                                           :after-link? (boolean (:link (:after e)))
                                                           :created-dirs (vec (:created-dirs e))})
                                                  entries)))
                             "UTF-8"))
    (fn [abs ^bytes bs]
      (when-let [[i e] (index (str abs))]
        (cond
          (nil? bs) (fs/write-bytes (blob-file dir i :deleted) (byte-array 0))
          ;; putting the old content back is not what the write is for
          (not= (version-of bs) (version-of (:before-bytes e)))
          (do (fs/delete-if-exists (blob-file dir i :deleted))
              (spit-atomic! (blob-file dir i :after) bs)))))))

(defn- forget! [pending id]
  (fs/delete-tree (fs/path pending id)))

(defn- in-pending
  "Runs `(f)` as the owner of the write `id`: its lock is held, so no other
   process takes it for an interrupted one."
  [pending id f]
  (swap! in-flight conj id)
  (try
    (write-seen/with-write-lock! (fs/path pending (str id ".lock")) {:timeout-ms 0} f)
    (finally
      (swap! in-flight disj id)
      (fs/delete-if-exists (fs/path pending (str id ".lock"))))))

;; ---------------------------------------------------------------------------
;; Persistence: git ref `refs/kimun/activities`, fallback `.kimun/activities/`

(defn- fallback-dir [root] (fs/path root ".kimun" "activities"))

(defn- git-mode? [root] (boolean (git/repo-root root)))

(defn- hash-object!
  "Stores `bs` in `root`'s object database (`git hash-object -w`); returns the blob sha."
  [root ^bytes bs]
  (let [r (git/run root ["hash-object" "-w" "--stdin"] :in bs)]
    (when-not (zero? (:exit r))
      (err/raise :write/git-error (str "git hash-object failed: " (str/trim (str (:err r)))) {}))
    (str/trim (str (:out r)))))

(defn- commit-activity-git!
  "Commits `record` (entries' blobs already in `:before-bytes`/`:after-bytes`)
   as the next commit of `refs/kimun/activities`, chained to its previous tip.
   Returns the record with `:git-blob`s filled."
  [root record]
  (let [repo (git/repo-root root)
        filled (vec (map-indexed
                     (fn [i e]
                       (cond-> e
                         (not= :absent (:before e))
                         (assoc-in [:before :git-blob] (hash-object! repo (:before-bytes e)))
                         (not= :absent (:after e))
                         (assoc-in [:after :git-blob] (hash-object! repo (:after-bytes e)))))
                     (:entries record)))
        record (assoc record :entries filled)
        record (update record :entries (fn [es] (mapv #(dissoc % :before-bytes :after-bytes) es)))
        edn-str (str (pr-str record) "\n")
        edn-blob (hash-object! repo (.getBytes edn-str "UTF-8"))]
    (let [gd (let [r (git/run repo ["rev-parse" "--git-dir"])]
               (if (zero? (:exit r))
                 (let [sv (str/trim (str (:out r)))]
                   (if (fs/absolute? (fs/path sv)) sv (str (fs/path repo sv))))
                 (str (fs/path repo ".git"))))
          lock (fs/path gd "kimun-activities.lock")]
      (write-seen/with-write-lock! lock {:timeout-ms 10000}
        (fn []
          (letfn [(attempt []
                    (let [prev-r (git/run repo ["rev-parse" "--verify" "-q" (str ref-name "^{commit}")])
                          prev (when (zero? (:exit prev-r)) (str/trim (str (:out prev-r))))
                          tmp-idx (fs/create-temp-file {:prefix "kimun-act-idx-"})]
                      (try
                        (let [env {"GIT_INDEX_FILE" (str tmp-idx)}
                              run (fn [args] (git/run repo args :env env))
                              _ (run ["read-tree" "--empty"])
                              infos (vec (concat [["activity.edn" edn-blob]]
                                                 (mapcat (fn [i e]
                                                           (cond-> []
                                                             (not= :absent (:before e))
                                                             (conj [(str "entries/" i "/before") (get-in e [:before :git-blob])])
                                                             (not= :absent (:after e))
                                                             (conj [(str "entries/" i "/after") (get-in e [:after :git-blob])])))
                                                         (range) filled)))
                              _ (doseq [[path sha] infos]
                                  (let [r (run ["update-index" "--add" "--cacheinfo" (str "100644," sha "," path)])]
                                    (when-not (zero? (:exit r))
                                      (err/raise :write/git-error
                                                 (str "git update-index " path " failed: " (str/trim (str (:err r)))) {}))))
                              tree-r (run ["write-tree"])
                              _ (when-not (zero? (:exit tree-r))
                                  (err/raise :write/git-error (str "git write-tree failed: " (str/trim (str (:err tree-r)))) {}))
                              tree (str/trim (str (:out tree-r)))
                              cenv {"GIT_AUTHOR_NAME" "kimun"
                                    "GIT_AUTHOR_EMAIL" "kimun@localhost"
                                    "GIT_COMMITTER_NAME" "kimun"
                                    "GIT_COMMITTER_EMAIL" "kimun@localhost"
                                    "GIT_AUTHOR_DATE" (str (:at record))
                                    "GIT_COMMITTER_DATE" (str (:at record))}
                              cargs (cond-> ["commit-tree" tree]
                                      prev (into ["-p" prev])
                                      true (into ["-m" (str "kimun activity " (:id record) " (" (name (or (:op record) :write)) ")")]))
                              cr (git/run repo cargs :env cenv)
                              _ (when-not (zero? (:exit cr))
                                  (err/raise :write/git-error (str "git commit-tree failed: " (str/trim (str (:err cr)))) {}))
                              new-commit (str/trim (str (:out cr)))
                              ur (git/run repo (if prev
                                                 ["update-ref" ref-name new-commit prev]
                                                 ["update-ref" ref-name new-commit]))]
                          (when (zero? (:exit ur))
                            ::done))
                        (finally
                          (fs/delete-if-exists tmp-idx)))))]
            (loop [n 0]
              (if (= ::done (attempt))
                record
                (if (< n 3)
                  (recur (inc n))
                  (err/raise :write/git-error (str "could not update " ref-name) {}))))))))))

(defn- commit-activity-fallback!
  "Stores `record` under `.kimun/activities/<id>/` with its blobs, appending
   the id to `index.edn` (the chronological order) under the activities lock."
  [root record]
  (let [dir (fallback-dir root)
        lock (fs/path root ".kimun" "activities.lock")]
    (write-seen/with-write-lock! lock {:timeout-ms 10000}
      (fn []
        (let [adir (fs/path dir (str (:id record)))]
          (fs/create-dirs (fs/path adir "entries"))
          (doseq [[i e] (map-indexed vector (:entries record))]
            (when (some? (:before-bytes e))
              (fs/write-bytes (fs/path adir "entries" (str i "-before")) (:before-bytes e)))
            (when (some? (:after-bytes e))
              (fs/write-bytes (fs/path adir "entries" (str i "-after")) (:after-bytes e))))
          (let [clean (update record :entries (fn [es] (mapv #(dissoc % :before-bytes :after-bytes) es)))]
            (fs/write-bytes (fs/path adir "activity.edn") (.getBytes (str (pr-str clean) "\n") "UTF-8"))
            (let [idx-file (fs/path dir "index.edn")
                  idx (if (fs/regular-file? idx-file)
                        (try (edn/read-string (slurp (str idx-file))) (catch Exception _ []))
                        [])
                  idx' (conj (vec idx) (str (:id record)))]
              (fs/write-bytes idx-file (.getBytes (str (pr-str idx') "\n") "UTF-8")))
            clean))))))

(defn- commit-activity!
  "Persists `record` in the log (git mode or fallback) and returns the stored record."
  [root record]
  (if (git-mode? root)
    (commit-activity-git! root record)
    (commit-activity-fallback! root record)))

(defn- parse-cat-file-batch
  "Parses the `:out` bytes of one `git cat-file --batch` fed `requests` (one per line,
   in order): per request the object's bytes, or nil when git answered `missing`. The
   protocol announces each object's size in BYTES, so contents are cut by bytes, never
   by characters (a multi-byte UTF-8 `:reason` would shift a char-based cut and every
   later entry with it)."
  [^bytes out requests]
  (let [len (alength out)]
    (loop [pos 0, reqs (seq requests), acc (transient [])]
      (if (nil? reqs)
        (persistent! acc)
        (let [nl (loop [i pos] (if (and (< i len) (not= 10 (aget out i))) (recur (inc i)) i))
              parts (str/split (String. out pos (- nl pos) "UTF-8") #" ")]
          (if (and (= 2 (count parts)) (= "missing" (second parts)))
            (recur (inc nl) (next reqs) (conj! acc nil))
            (let [size (Long/parseLong (nth parts 2))
                  start (inc nl)]
              (recur (+ start size 1) (next reqs)
                     (conj! acc (java.util.Arrays/copyOfRange out start (+ start size)))))))))))

(defn- read-activity-edns
  "The parsed `activity.edn` of every `commit` (oldest first) of `repo`'s activity ref,
   with ONE `git cat-file --batch` instead of one process per commit: all
   `<commit>:activity.edn` go on stdin. A commit whose `activity.edn` is missing or
   unreadable EDN is skipped."
  [repo commits]
  (if (empty? commits)
    []
    (let [reqs (mapv #(str % ":activity.edn") commits)
          in (.getBytes (str/join "\n" (conj reqs "")) "UTF-8")
          r (git/run repo ["cat-file" "--batch"] :in in :out-bytes true)]
      (if (and (zero? (:exit r)) (bytes? (:out r)))
        (vec (keep (fn [bs]
                     (when bs
                       (try (edn/read-string (String. ^bytes bs "UTF-8"))
                            (catch Exception _ nil))))
                   (parse-cat-file-batch (:out r) reqs)))
        []))))

(defn- logged-activities [root]
  (if-let [repo (git/repo-root root)]
    (let [r (git/run repo ["rev-list" "--reverse" ref-name])]
      (if (zero? (:exit r))
        (read-activity-edns repo (remove str/blank? (str/split-lines (str (:out r)))))
        []))
    (let [dir (fallback-dir root)
          idx-file (fs/path dir "index.edn")]
      (if (fs/regular-file? idx-file)
        (vec (keep (fn [id]
                     (let [f (fs/path dir (str id) "activity.edn")]
                       (when (fs/regular-file? f)
                         (try (edn/read-string (slurp (str f))) (catch Exception _ nil)))))
                   (try (edn/read-string (slurp (str idx-file))) (catch Exception _ []))))
        []))))

(defn- temp-files
  "The half written copies of `abs` left next to it."
  [abs]
  (let [parent (fs/parent abs)
        prefix (str "." (fs/file-name abs) ".tmp-")]
    (when (fs/directory? parent)
      (filter #(str/starts-with? (fs/file-name %) prefix) (fs/list-dir parent)))))

(defn- settle!
  "Commits or forgets the interrupted write kept in `pending/<id>/`: the files that
   no longer are as before, and were about to be written, make its activity. A
   revert that stopped halfway is finished first."
  [root pending id]
  (let [dir (fs/path pending id)
        intent (fs/path dir "intent.edn")
        ;; without it nothing was about to be written yet
        record (when (fs/regular-file? intent) (edn/read-string (slurp (str intent))))
        ;; another project of the same repository keeps its own here
        ours? (or (nil? record) (= (:root record) (str (real-root root))))]
    (when (and ours? record)
      (when (not-any? #(= id (:id %)) (logged-activities root))
        (let [entries (vec (map-indexed
                            (fn [i e]
                              (let [after (blob-file dir i :after)]
                                (assoc e
                                       :before-bytes (read-bytes-if-exists (blob-file dir i :before))
                                       :after-bytes (read-bytes-if-exists after)
                                       :meant? (or (fs/exists? after) (fs/exists? (blob-file dir i :deleted))))))
                            (:entries record)))
              untouched? (fn [e] (same-version? (disk-version (:abs e)) (:before e)))
              _ (doseq [e entries, tmp (temp-files (:abs e))]
                  (fs/delete-if-exists tmp))
              left (filterv untouched? entries)
              finish? (and (seq (:reverts record))
                           (< (count left) (count entries))
                           (every? :meant? left))
              _ (when finish?
                  (doseq [{:keys [abs after-bytes after-link?]} left]
                    (put! abs after-bytes after-link?)))
              done (filterv #(and (:meant? %) (not (untouched? %))) entries)]
          (doseq [d (sort-by count > (distinct (mapcat :created-dirs entries)))]
            (when (and (fs/directory? d) (empty? (fs/list-dir d)))
              (fs/delete d)))
          (when (seq done)
            (commit-activity!
             root
             (-> record
                 (dissoc :root)
                 (cond-> (< (count done) (count entries)) (dissoc :reverts))
                 (assoc :entries (mapv (fn [e]
                                         {:path (:path e)
                                          :before (:before e)
                                          :after (version-of (:after-bytes e) (:after-link? e))
                                          :created-dirs (:created-dirs e)
                                          :before-bytes (:before-bytes e)
                                          :after-bytes (:after-bytes e)})
                                       done))))))))
    (when ours?
      (fs/delete-tree dir))))

(defn- recover!
  "Settles every write of `root` that a dead process left pending."
  [root]
  (let [pending (pending-dir root)]
    (when (fs/directory? pending)
      (when-let [ids (seq (for [d (fs/list-dir pending)
                                :when (and (fs/directory? d) (not (contains? @in-flight (fs/file-name d))))]
                            (fs/file-name d)))]
        (write-seen/with-write-lock! (write-seen/lock-path root) {}
          (fn []
            (doseq [id ids]
              (try
                (in-pending pending id #(settle! root pending id))
                ;; its writer is alive
                (catch clojure.lang.ExceptionInfo e
                  (when-not (= :write/lock-timeout (:type (ex-data e)))
                    (throw e)))))))))))

(defn read-activities
  "Every activity of `root`'s log, oldest first: from `refs/kimun/activities`
   in a git repository, from `.kimun/activities/index.edn` otherwise. [] when
   there is no log yet. The writes a dead process left pending are settled first."
  [root]
  (recover! root)
  (logged-activities root))

(defn blob-bytes
  "The recoverable bytes of entry `idx`'s `version` (`:before`/`:after`) of
   `record` in `root`, or nil when that version is `:absent`."
  [root record idx version]
  (let [e (nth (:entries record) idx)
        v (get e version)]
    (when (not= :absent v)
      (if-let [sha (:git-blob v)]
        (let [r (git/run root ["cat-file" "blob" sha] :out-bytes true)]
          (when-not (zero? (:exit r))
            (err/raise :write/git-error (str "git cat-file blob " sha " failed") {}))
          (:out r))
        (let [f (fs/path (fallback-dir root) (str (:id record)) "entries"
                         (str idx (when (= :before version) "-before") (when (= :after version) "-after")))]
          (when (fs/regular-file? f)
            (fs/read-all-bytes f)))))))

(defn reverted-set
  "The set of activity ids currently reverted: an id appears when a revert
   activity reverted it and that revert has not itself been reverted (in
   chronological application)."
  [acts]
  (let [by-id (into {} (map (juxt :id identity)) acts)]
    (:reverted
     (reduce (fn [{:keys [reverted]} act]
               (let [targets (:reverts act)
                     unrevert (into #{} (mapcat :reverts) (keep by-id targets))]
                 {:reverted (-> reverted
                                (into targets)
                                (into (remove #(contains? (set targets) %) unrevert)))}))
             {:reverted #{}}
             acts))))

(defn filter-activities
  "The activities of `root` matching `opts` (`:group :actor :path :since` —
   `:since` an ISO instant string, inclusive), oldest first."
  [root opts]
  (let [{:keys [group actor path since]} opts
        path-s (when (some? path) (str path))]
    (vec (filter (fn [a]
                   (and (or (nil? group) (= (str group) (some-> (:group a) str)))
                        (or (nil? actor) (= (str actor) (str (:actor a))))
                        (or (nil? path-s) (boolean (some #(= path-s (str (:path %))) (:entries a))))
                        (or (nil? since) (not (neg? (compare (str (:at a)) (str since)))))))
                 (read-activities root)))))

(defn activity
  "The activity `id` of `root`'s log; raises `:write/not-found` when absent."
  [root id]
  (or (first (filter #(= (str id) (str (:id %))) (read-activities root)))
      (err/raise :write/not-found (str "no activity `" id "`") {:id (str id)})))

(defn- fire-after-activity!
  "Fires `:after-activity` hooks for `act`: the caller's
   `:after-activity-fn`, or the hooks of `:db` run through `:execute`
   (transacted into `:session` when given). Returns the hook answers."
  [act {:keys [after-activity-fn db execute session query-fn]}]
  (cond
    after-activity-fn (vec (or (after-activity-fn act) []))
    (and db execute)
    (let [fire (fn [query-fn]
                 (mapv (fn [hook]
                         (hooks/run! db hook {:type :after-activity :subject (:id act)}
                                     {:execute execute :host host/host :query-fn query-fn}))
                       (hooks/select db :after-activity)))
          results (if-let [q (or query-fn (some-> session session/query-fn))]
                    (fire q)
                    (graph-query/with-db db fire))]
      (when (and session (seq results))
        (when-let [ops (seq (hooks/session-ops results))]
          (session/transact! session ops)))
      results)
    :else []))

(defn mirror-activity!
  "Mirrors `act` as a `prov:Activity` in `session` (when it is open):
   the existing `watermark/prov-activity` record plus `:activity-id`/`:op`/
   `:group`/`:reverts`. Returns the prov record or nil."
  [session act]
  (when (and session (session/open? session))
    (let [paths (mapv (comp str :path) (:entries act))
          asserted (vec (keep (fn [e] (when (not= :absent (:after e)) (str (:path e)))) (:entries act)))
          used (into {} (keep (fn [e]
                                (when (map? (:before e))
                                  [(str (:path e)) (:sha256 (:before e))])))
                                (:entries act))
          prov (watermark/prov-activity host/host
                                     {:actor (:actor act)
                                      :at (:at act)
                                      :retract-sources paths
                                      :asserted-ids asserted
                                      :used-hashes used})]
      (session/publish! session {:activity (cond-> prov
                                            true (assoc :activity-id (:id act) :op (:op act) :kind :activity)
                                            (:group act) (assoc :group (:group act))
                                            (seq (:reverts act)) (assoc :reverts (vec (:reverts act))))})
      prov)))

(defn rebuild-mirror!
  "Rebuilds the prov-activity mirror of `session` from `root`'s log:
   every activity not already mirrored (by `:activity-id`) is applied. Called
   on every reload. Returns the number of activities added."
  [root session]
  (if (and session (session/open? session))
    (let [have (into #{} (keep :activity-id) (session/activities session))
          missing (remove #(contains? have (str (:id %))) (read-activities root))]
      (doseq [act missing]
        (mirror-activity! session act))
      (count missing))
    0))

;; ---------------------------------------------------------------------------
;; The funnel

(defn- new-record
  "The record of an activity of `root` with `entries`, from the `opts` of a write."
  [root op entries opts]
  (cond-> {:id (str (java.util.UUID/randomUUID))
           :actor (git/resolve-author (:actor opts) (host/env-map) (str root) "kimun")
           :op op
           :at (now-iso)
           :entries entries}
    (:reason opts) (assoc :reason (str (:reason opts)))
    (:group opts) (assoc :group (str (:group opts)))
    (seq (:reverts opts)) (assoc :reverts (vec (map str (:reverts opts))))))

(defn- write-under-lock!
  "Snapshots `entries`, performs the write and commits its activity: what
   `record-write!` does while it holds the write lock. Returns
   `{:result r :activity record-or-nil}`."
  [root entries opts]
  (recover! root)
  (let [prepared (mapv (fn [e]
                         (let [r (resolve-entry root e opts)
                               {before-bytes :bytes before-link? :link?} (read-state (:abs r))]
                           (when (some? (:expected-hash e))
                             (let [actual (write-seen/file-hash (:abs r))]
                               (when-not (= (str (:expected-hash e)) (or actual write-seen/absent))
                                 (err/raise :authoring/conflict
                                            (str "file changed on disk since it was read: " (:path r))
                                            {:path (:path r) :expected (str (:expected-hash e))
                                             :actual actual}))))
                           (assoc r
                                  :content (when-not (:delete? e) (:content e))
                                  :delete? (boolean (:delete? e))
                                  :before-bytes before-bytes
                                  :before-link? before-link?
                                  :created-dirs (vec (sort (missing-ancestors (if (:external? r)
                                                                                 (:external-root r)
                                                                                 (str (real-root root)))
                                                                               (:abs r)))))))
                       entries)
        _ (when-let [twice (seq (for [[abs es] (group-by (comp str :abs) prepared)
                                      :when (next es)]
                                  abs))]
            (err/raise :write/duplicate-path
                       (str "one write names the same file twice: " (str/join ", " twice))
                       {:paths (vec twice)}))
        record (assoc (new-record root (keyword (or (:op opts) :write)) prepared opts)
                      :root (str (real-root root)))
        pending (pending-dir root)]
    (in-pending
     pending (:id record)
     (fn []
       (let [about-to! (begin! pending record)
             write-fn (:write-fn opts)
             result (try
                      (write-seen/watching-changes
                       about-to!
                       (fn []
                         (if write-fn
                           (write-fn prepared)
                           (do (doseq [{:keys [abs content delete?]} prepared]
                                 (about-to! abs (when-not delete? (->bytes content))))
                               (default-write! prepared)
                               {:ok true}))))
                      (catch Throwable t
                        ;; a conflict is raised before anything is written, and what is
                        ;; on disk then is what someone else wrote
                        (when-not (= :authoring/conflict (:type (ex-data t)))
                          (restore-snapshot! prepared))
                        (forget! pending (:id record))
                        (throw t)))
             _ (when-let [validate (:validate opts)]
                 (try (validate)
                      (catch Throwable t
                        (restore-snapshot! prepared)
                        (forget! pending (:id record))
                        (throw t))))
             with-after (mapv (fn [p]
                                (let [{:keys [bytes link?]} (when-not (:delete? p)
                                                              (read-state (:abs p)))]
                                  (assoc p :after-bytes bytes :after-link? link?)))
                              prepared)
             changed (vec (remove (fn [p]
                                    (same-version? (version-of (:before-bytes p) (:before-link? p))
                                                   (version-of (:after-bytes p) (:after-link? p))))
                                  with-after))
             activity (when (seq changed)
                        (commit-activity!
                         root
                         (-> record
                             (dissoc :root)
                             (assoc :entries (mapv (fn [p]
                                                     {:path (:path p)
                                                      :before (version-of (:before-bytes p) (:before-link? p))
                                                      :after (version-of (:after-bytes p) (:after-link? p))
                                                      :created-dirs (vec (:created-dirs p))
                                                      :before-bytes (:before-bytes p)
                                                      :after-bytes (:after-bytes p)})
                                                   changed)))))]
         (forget! pending (:id record))
         {:result result :activity activity})))))

(defn record-write!
  "The one funnel for every write: resolves and snapshots `entries`
   (`[{:path :content :delete? :expected-hash}]`, `:content` a string or
   bytes), performs the write, stores both versions and commits one activity,
   all of it under the write lock of `root`
   (`kimun.versioned-write.write/lock-path`, or `:lock-path`; `:timeout-ms`), so no other write of the funnel lands between
   the snapshot and the write or its undoing.

   `opts`: `:op` (e.g. `:write-file!`), `:actor`, `:reason`, `:group`,
   `:reverts`, `:external-roots`, `:session` (prov mirror + hooks),
   `:after-activity-fn`, `:db`/`:execute` (hook firing without a session),
   `:allow-protected?`, and:

   - `:write-fn` `(fn [prepared] result)`: performs the actual writes instead
     of the default atomic write (the SDK wraps its guarded authoring call so
     declarations/hooks/merge checks still run inside the funnel); the funnel
     snapshots before/after from disk around it and returns its result merged
     with `:activity`;
   - `:validate` `(fn [] _)`: runs after the write, before the activity is
     committed; when it raises, the before-state is restored, created dirs
     are removed and the error propagates (nothing is recorded).

   An entry whose content does not change is left out of the activity; when
   nothing changes no activity is committed (`:activity nil`). The answer is
   the write's result (or `{:ok true}`) plus `:activity`, the committed
   record. Outside paths not under a declared external root raise
   `:write/outside-roots` before anything is written."
  [root entries opts]
  (let [opts (or opts {})
        {:keys [result activity]}
        (write-seen/with-write-lock! (or (:lock-path opts) (write-seen/lock-path root))
          {:timeout-ms (:timeout-ms opts)}
          #(write-under-lock! root entries opts))]
    (when activity
      (fire-after-activity! activity opts)
      (when (:session opts)
        (mirror-activity! (:session opts) activity)))
    (assoc (or result {:ok true}) :activity activity)))

(defn delete-file!
  "Deletes `path` under `root` (or under a declared external root) through
   `record-write!`; deleting a missing file writes nothing and answers
   `:activity nil`. `opts` as in `record-write!`."
  [root path opts]
  (record-write! root [{:path path :delete? true}] (assoc opts :op :delete-file!)))

;; ---------------------------------------------------------------------------
;; Revert

(defn- lines-of [^bytes bs]
  (if bs
    (vec (str/split (String. bs "UTF-8") #"\n" -1))
    []))

(defn unified-diff
  "A unified diff (one hunk) of `expected` lines to `actual` lines, labelled
   `a/<path>`/`b/<path>`."
  [path expected-lines actual-lines]
  (let [n (count expected-lines)
        m (count actual-lines)
        ;; LCS lengths over suffixes
        lcs (reduce (fn [table i]
                      (reduce (fn [t j]
                                (assoc-in t [i j]
                                          (if (= (nth expected-lines i) (nth actual-lines j))
                                            (inc (get-in t [(inc i) (inc j)] 0))
                                            (max (get-in t [(inc i) j] 0) (get-in t [i (inc j)] 0)))))
                              table
                              (range (dec m) -1 -1)))
                    (vec (repeat (inc n) (vec (repeat (inc m) 0))))
                    (range (dec n) -1 -1))
        ops (loop [i 0 j 0 out []]
              (cond
                (and (< i n) (< j m) (= (nth expected-lines i) (nth actual-lines j)))
                (recur (inc i) (inc j) (conj out (str " " (nth expected-lines i))))

                (< j m)
                (if (or (= i n) (>= (get-in lcs [(inc i) j] 0) (get-in lcs [i (inc j)] 0)))
                  (recur i (inc j) (conj out (str "+" (nth actual-lines j))))
                  (recur (inc i) j (conj out (str "-" (nth expected-lines i)))))

                (< i n) (recur (inc i) j (conj out (str "-" (nth expected-lines i))))
                :else out))]
    (str/join "\n"
              (concat [(str "--- a/" path) (str "+++ b/" path)
                       (str "@@ -1," n " +1," m " @@")]
                      ops))))

(defn- resolve-targets
  "The activities `target` names (an id, a seq of ids, or `{:group g}`),
   oldest first; raises `:write/not-found` for an unknown id."
  [root target]
  (let [acts (read-activities root)]
    (cond
      (string? target) [(activity root target)]
      (keyword? target) [(activity root (name target))]
      (map? target)
      (let [g (:group target)]
        (when (nil? g)
          (err/raise :write/bad-target "revert! map target needs {:group g}" {:target (pr-str target)}))
        (vec (filter #(= (str g) (some-> (:group %) str)) acts)))

      (sequential? target)
      (mapv (fn [id] (or (first (filter #(= (str id) (str (:id %))) acts))
                         (err/raise :write/not-found (str "no activity `" id "`") {:id (str id)})))
            target)

      :else (err/raise :write/bad-target (str "revert! target must be an id, ids or {:group g}, got " (pr-str target)) {}))))

(defn revert!
  "Reverts the activity (ids), list of activities, or `{:group g}` named by
   `target`, LIFO. Validates every entry first — the current state must equal
   each `:after` (an `:after :absent` that now exists conflicts too, its diff
   against empty) — and on any mismatch raises `:write/conflict` with a
   unified diff per file, `:data {:conflicts [{:path :diff}]}`, writing
   nothing. Otherwise restores the `:before` content (or deletes) atomically
   under the save-documents lock, removes emptied `:created-dirs` deepest
   first, and records the revert itself as an activity with `:reverts`.
   Reverting an already-reverted activity writes nothing and answers
   `{:status :already-reverted :already-reverted [ids] :reverted []}`.
   Answer: `{:reverted [ids] :activity act}`."
  [root target opts]
  (let [opts (or opts {})
        acts (read-activities root)
        targets (resolve-targets root target)
        reverted (reverted-set acts)
        todo (vec (filter #(not (contains? reverted (:id %)) ) targets))
        skipped (vec (remove #(contains? (set (map :id todo)) (:id %)) targets))]
    (if (empty? todo)
      {:status :already-reverted
       :already-reverted (mapv :id targets)
       :reverted []}
      (let [ordered (reverse todo)
            ;; simulate per path through LIFO order
            sim (atom {})
            conflicts (atom [])
            plans (atom [])]
        (doseq [act ordered]
          (doseq [[idx e] (map-indexed vector (:entries act))]
            (let [r (resolve-entry root {:path (:path e)
                                         :delete? (some :link [(:before e) (:after e)])}
                                   opts)
                  abs (:abs r)
                  store-path (:path r)
                  cur (if (contains? @sim store-path)
                        (get @sim store-path)
                        (disk-version abs))
                  expected (:after e)]
              (when-not (same-version? expected cur)
                (let [exp-bytes (blob-bytes root act idx :after)
                      act-bytes (:bytes (read-state abs))]
                  (swap! conflicts conj
                         {:path store-path
                          :activity (:id act)
                          :diff (unified-diff store-path
                                              (lines-of exp-bytes)
                                              (lines-of act-bytes))})))
              (swap! sim assoc store-path (:before e))
              (swap! plans conj {:act act :idx idx :abs abs :path store-path :entry e}))))
        (when (seq @conflicts)
          (err/raise :write/conflict
                     (str "cannot revert: current state differs from the recorded :after of "
                          (count @conflicts) " file(s); nothing was written")
                     {:conflicts (vec @conflicts)}))
        ;; apply atomically under the save-documents lock
        (let [by-path (reduce (fn [m {:keys [abs path entry]}]
                                (assoc m path {:abs abs :entry entry}))
                              {}
                              ;; `plans` is LIFO; per path the last write wins,
                              ;; which is the oldest activity's :before
                              @plans)
              ids (mapv :id ordered)
              ;; before = the :after of the newest, after = the :before of the oldest
              record-entries
              (vec (for [path (distinct (map :path @plans))
                         :let [es (filterv #(= path (:path %)) @plans)
                               newest (first es)
                               oldest (last es)
                               after-bs (blob-bytes root (:act oldest) (:idx oldest) :before)
                               before-bs (blob-bytes root (:act newest) (:idx newest) :after)]]
                     {:path path
                      :abs (:abs newest)
                      :before (version-of before-bs (:link (:after (:entry newest))))
                      :after (version-of after-bs (:link (:before (:entry oldest))))
                      :created-dirs (vec (distinct (mapcat (comp :created-dirs :entry) es)))
                      :before-bytes before-bs
                      :after-bytes after-bs}))
              record (assoc (new-record root :revert record-entries (assoc opts :reverts ids))
                            :root (str (real-root root)))
              pending (pending-dir root)
              stored
              (write-seen/with-write-lock! (write-seen/lock-path root) {:timeout-ms (get opts :timeout-ms 10000)}
                (fn []
                  (in-pending
                   pending (:id record)
                   (fn []
                     (let [about-to! (begin! pending record)]
                       (doseq [{:keys [abs after-bytes]} record-entries]
                         (about-to! abs after-bytes))
                       (doseq [{:keys [abs after-bytes after]} record-entries]
                         (put! abs after-bytes (:link after)))
                       (doseq [d (sort-by count > (distinct (mapcat (comp :created-dirs :entry) (vals by-path))))]
                         (try
                           (when (and (fs/directory? d) (empty? (fs/list-dir d)))
                             (fs/delete d))
                           (catch Throwable _ nil)))
                       (let [stored (commit-activity! root (-> record
                                                              (dissoc :root)
                                                              (update :entries (fn [es] (mapv #(dissoc % :abs) es)))))]
                         (forget! pending (:id record))
                         stored))))))]
          (fire-after-activity! stored opts)
          (when (:session opts)
            (mirror-activity! (:session opts) stored))
          {:status :reverted
           :reverted ids
           :already-reverted (mapv :id skipped)
           :activity stored})))))

(defn mirrored-reload
  "`reload-fn` wrapped to rebuild the activity mirror of the session in
   `session-box` after it runs; nil without a `reload-fn`."
  [root session-box reload-fn]
  (when reload-fn
    (fn [& args]
      (let [r (apply reload-fn args)]
        (when @session-box
          (rebuild-mirror! root @session-box))
        r))))
