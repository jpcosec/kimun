(ns kimun.source-reading.project
  "The propositions a project holds (declared and read) and how firmly they stand on
   their anchors."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.declaration.interface :as declare]
            [kimun.git.interface :as git]
            [kimun.host.interface :as host]
            [kimun.include.interface :as include]
            [kimun.kernel.interface.ref :as ref]
            [kimun.languages.interface.languages :as languages]
            [kimun.proposition.interface :as props]
            [kimun.rdf.interface.turtle :as rdf]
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
                                                                  :declared-sources (include/source-info root)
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
              (let [git-changed (into #{}
                                      (mapcat (juxt :path :from))
                                      (remove nil? (git/changed-since root sha [".kimun"])))
                    ;; a `@name/…` anchor has no baseline in this repo's git: it is
                    ;; always compared, and reads as :unknown :file-not-at-since
                    changed (into (disj git-changed nil) (props/source-anchor-paths propositions))]
                (declared-anchors/states host/host propositions
                                         {:read-now read-now
                                          :languages languages/default
                                          :read-then #(git/show root sha %)
                                          :changed changed})))]
    (support/compared-rows propositions now cmp)))

(defn anchor-standing
  "The Sostén rows of `propositions` (resolved now, compared with the seen
   baseline, standing after re-anchoring) that `(certainty)` and
   `(consequences)` measure, for propositions a caller already holds (the
   tolerant session of `kimun check`)."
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

(def ^:private text-limit
  "The characters of the text of a support an answer carries."
  2000)

(defn- found?
  "True when the anchor row `row` places its part in the file as it was read."
  [row]
  (not= :missing (support/anchor-status (:status row))))

(defn told-supports
  "The anchor `rows` Sostén measures (`support-input`) as supports told down to the
   source: `{:of :file :part :lines :text :status :ref :proposition :declared-at}` each, in
   their order. The text and the lines of a part are the ones the RDF export gives
   (`kimun.rdf.turtle/resolved-anchors`), the lines counted from 1 with the last one
   included; a whole file is all its lines. `read` answers the text of a path: the file
   as it is now, or as it was when the rows were resolved against another time."
  [rows read]
  (let [texts (into {} (for [path (distinct (keep (comp :path :anchor) (filter found? rows)))
                             :let [t (read path)]
                             :when t]
                         [path t]))
        ;; the export places what resolves; a row found and changed against the commit
        ;; is placed too
        placed (rdf/resolved-anchors (map #(cond-> % (found? %) (assoc :status :resolved)) rows) texts)
        cut (fn [m text]
              (let [text (str/trim-newline text)]
                (if (< text-limit (count text))
                  (assoc m :text (subs text 0 text-limit) :text-cut true)
                  (assoc m :text text))))]
    (vec (for [{r :ref :keys [anchor kind other-ref proposition declared-at status pending] :as row} rows
               :when other-ref
               :let [whole (when (and (= :file kind) (found? row)) (get texts (:path anchor)))
                     {:keys [lines exact]} (get placed r)]]
           (cond-> (array-map :of other-ref :file (:path anchor) :part (vec (:locator anchor)))
             lines (assoc :lines [(inc (first lines)) (max (inc (first lines)) (second lines))])
             exact (cut exact)
             (seq whole) (-> (assoc :lines [1 (count (str/split-lines whole))]) (cut whole))
             true (assoc :status (support/anchor-status status))
             pending (assoc :pending true)
             true (assoc :ref r :proposition proposition)
             declared-at (assoc :declared-at declared-at))))))

(defn backing-at
  "What backed the node `node` among `propositions`, the ones a past publication held
   (`kimun.graph-store.interface/propositions-at`), told as `told-supports` tells it: one
   row per anchor a proposition joins to the node. `commit` is the one git was at then:
   the part, its lines and its text are those of each file at that commit, and without
   one (or outside a git repository) a row says only its file and its part, `:status
   :missing`. Nothing of the files as they are now is read."
  [root propositions node commit]
  (let [of (ref/render (ref/parse (str node)))
        anchor? #(and (map? %) (contains? % :anchor))
        joins? (fn [p] (or (and (anchor? (:a p)) (= of (ref/node-id (:b p))))
                           (and (anchor? (:b p)) (= of (ref/node-id (:a p))))))
        joiners (filterv joins? propositions)
        read (if commit
               (let [seen (atom {})]
                 (fn [path]
                   (if (contains? @seen path)
                     (get @seen path)
                     (let [t (try (git/show root commit path) (catch Exception _ nil))]
                       (swap! seen assoc path t)
                       t))))
               (constantly nil))
        rows (support/standing joiners
                               (declared-anchors/states host/host joiners {:read-now read :languages languages/default}))]
    (told-supports (filter #(= of (:other-ref %)) rows) read)))
