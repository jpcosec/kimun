(ns kimun.source-reading.project
  "The propositions a project holds (declared and read) and how firmly they stand on
   their anchors."
  (:require [babashka.fs :as fs]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.declaration.interface :as declare]
            [kimun.git.interface :as git]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.source-reading.interface.cache :as reading-cache]
            [kimun.source-reading.interface.reading :as reading]
            [kimun.support.interface.support :as support]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn read-all-propositions
  "Evaluates project declarations and optional `(reading ...)` assertions for
   `anchors`, `preview`, and `generate!`, reusing optional `:eval-cache` and
   `:reading-mem-cache` atoms when provided."
  ([root] (read-all-propositions root {}))
  ([root cache-opts]
   (let [sources (sdk-files/project-sources root)]
     (if (empty? sources)
       {:results [] :propositions [] :recipes [] :reading-errors [] :paths (sdk-files/repo-file-list root)}
       (let [eval-opts {:eval-cache (or (:eval-cache cache-opts) declare/eval-cache*)}
             results (declare/read-project host/host sources eval-opts)
             declared (vec (mapcat :propositions results))
             rs (declare/readers results)
             recs (declare/recipes results)
             all-ps (sdk-files/repo-file-list root)]
         (if (empty? rs)
           {:results results :propositions declared :recipes recs :reading-errors [] :paths all-ps}
           (let [gen-paths (into #{} (map :path) recs)
                 rcache (reading-cache/open-cache root sources
                                                  (cond-> {}
                                                    (:reading-mem-cache cache-opts) (assoc :mem-cache (:reading-mem-cache cache-opts))))
                 {:keys [emitted errors]} (reading/run rs all-ps {:read-now (sdk-files/project-reader root)
                                                                  :exclude gen-paths
                                                                  :cache (:cache-opt rcache)})]
             ((:flush! rcache))
             {:results results
              :propositions (reading/combine declared emitted)
              :recipes recs
              :reading-errors errors
              :paths (vec (remove gen-paths all-ps))})))))))

(defn- seen-baseline
  "The commit Sostén compares the anchors with, the same one `declare anchors` uses
   without `--since`: the pointer of `stores seen` (`<root>/.kimun/seen.edn` of a
   store; a damaged one is `git/bad-pointer`, never ignored), else HEAD; nil when
   `root` is not a git repository or has no commits (then nothing is compared)."
  [root]
  (let [store-dir (str (fs/path root ".kimun"))]
    (or (git/read-pointer store-dir root)
        (try (git/repo-head root)
             (catch clojure.lang.ExceptionInfo e
               (if (#{:git/not-a-repository :git/no-commits} (:type (ex-data e))) nil (throw e)))))))

(defn support-rows
  "The anchor rows of `propositions` as Sostén measures them (`support/compared-rows`):
   resolved now and compared with `seen-baseline`."
  [root read-now propositions]
  (let [now (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default})
        sha (seen-baseline root)
        cmp (when sha
              (declared-anchors/states host/host propositions
                                       {:read-now read-now
                                        :languages languages/default
                                        :read-then #(git/show root sha %)
                                        :changed (-> (into #{} (mapcat (juxt :path :from))
                                                           (remove nil? (git/changed-since root sha [".kimun"])))
                                                     (disj nil))}))]
    (support/compared-rows propositions now cmp)))

(defn anchor-standing
  "The Sostén rows of `propositions` (resolved now, compared with the seen
   baseline, standing after re-anchoring) that `(certainty)` and
   `(consequences)` measure, for propositions a caller already holds (the
   tolerant session of `kimun doctor`)."
  [root propositions]
  (support/standing propositions (support-rows root (sdk-files/project-reader root) propositions)))

(defn mark-replaced
  "A row whose proposition another one of `propositions` :replaces (reanchor!) says so."
  [propositions rows]
  (let [gone (support/replaced-ids propositions)]
    (mapv #(cond-> % (contains? gone (:proposition %)) (assoc :replaced true)) rows)))

(defn support-input
  "`[propositions rows]` as Sostén reads them: the declarations as written (with
   :reason/:replaces) and the anchors as they are now; nothing is kept between calls."
  [root cache-opts]
  (let [ps (:propositions (read-all-propositions root cache-opts))]
    [ps (support/standing ps (support-rows root (sdk-files/project-reader root) ps))]))
