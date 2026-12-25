(ns kimun.watermark.core
  "Watermark of a project's sources over git blobs, comparison between two of
   them and the `prov:Activity` record of a mutation."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.canon :as canon]
            [kimun.kernel.interface.merkle :as merkle]
            [kimun.git.interface :as git]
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

(defn compute
  "Computes the current project watermark without opening clean git-tracked
   files: `{:schema-version :parser-version :head :decl-fp :files {path sha}}`.
   Clean tracked files keep their git blob SHA; dirty/staged/untracked files
   in `file-paths` use their working-tree byte SHA-256."
  [host root decl-sources file-paths]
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
                            (cond
                              (let [f (java.io.File. (str root) (str p))] (and (.isFile f) (not (.canRead f))))
                              (assoc m p "unreadable")
 (and (contains? clean-blobs p) (not (contains? dirty-paths p)))
                              (assoc m p (get clean-blobs p))

                              :else
                              (if-let [h (write-seen/file-hash (fs/path root p))]
                                (assoc m p (str "sha256:" h))
                                m)))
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
     :files files-map}))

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
