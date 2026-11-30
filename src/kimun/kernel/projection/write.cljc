(ns kimun.kernel.projection.write
  "Ring 3 writing over the version that was seen (docs/v2/principios.md,
   \"Editar\"): the generic part of saving a file someone read earlier. A write
   carries the `:expected-hash` of what was read (`content-hash`) and, when the
   file moved on, the `:base` text that was read: the edit is then merged by
   lines over the current file (`kimun.kernel.projection.merge/merge3`), a clash is an
   `:authoring/conflict` with the `:conflicts`, and nothing is written on a
   conflict. It knows nothing about declarations: a caller that must check what
   it is going to write does it in the `:before-write` callback of `save!`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.ports.hash :as hash]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.projection.merge :as merge]))

(defn content-hash
  "Lower-case hex SHA-256 of the exact `bytes`, the value a later write passes
   back as `:expected-hash`."
  [bytes]
  (hash/sha256-hex bytes))

(defn file-hash
  "`content-hash` of the exact bytes of `abs-path`, or nil when no regular file
   exists there."
  [abs-path]
  (when (fs/regular-file? abs-path)
    (content-hash (fs/read-all-bytes abs-path))))

(defn write-atomic!
  "Atomically writes UTF-8 `text` to `abs-path` creating parent directories."
  [abs-path text]
  (fs/create-dirs (fs/parent abs-path))
  (let [tmp (fs/path (fs/parent abs-path) (str "." (fs/file-name abs-path) ".tmp-" (System/nanoTime)))]
    (try
      (spit (str tmp) text)
      (try
        (fs/move tmp abs-path {:replace-existing true :atomic-move true})
        (catch Exception _
          (fs/move tmp abs-path {:replace-existing true})))
      (finally
        (fs/delete-if-exists tmp)))))

(defn check-expected-hash!
  "Raises `:authoring/conflict` with `{:path :expected :actual}` when
   `expected-hash` is given and differs from the current hash of `abs-path`
   (nil when the file does not exist). Without `expected-hash` it does nothing."
  [abs-path rel expected-hash]
  (when (some? expected-hash)
    (let [actual (file-hash abs-path)]
      (when-not (= (str expected-hash) actual)
        (err/raise :authoring/conflict
                   (str "file changed on disk since it was read: " rel)
                   {:path rel :expected (str expected-hash) :actual actual})))))

(defn over-seen-version
  "The text to write for `text`, edited over the version `base` that was seen,
   as `{:text t :merged? bool}`. Without `expected-hash`, or when the file still
   has that hash, `text` as is. When it changed and `base` is a string, the
   three-way merge of `base`, `text` and the file as it is now: changes
   elsewhere are kept (`:merged? true`); a clash raises `:authoring/conflict`
   with `{:path :expected :actual :conflicts}` and writes nothing. Without
   `base`, or with the file gone, `:authoring/conflict` with
   `{:path :expected :actual}`."
  [abs rel expected-hash base text]
  (let [raw (when (and (some? expected-hash) (fs/regular-file? abs)) (fs/read-all-bytes abs))
        actual (when raw (content-hash raw))]
    (cond
      (or (nil? expected-hash) (= (str expected-hash) actual))
      {:text text :merged? false}

      (or (not (string? base)) (nil? raw))
      (check-expected-hash! abs rel expected-hash)

      :else
      (let [{:keys [merged conflicts]} (merge/merge3 base text (String. ^bytes raw "UTF-8"))]
        (when (seq conflicts)
          (err/raise :authoring/conflict
                     (str "file changed on disk on the same lines since it was read: " rel)
                     {:path rel :expected (str expected-hash) :actual actual :conflicts conflicts}))
        {:text merged :merged? true}))))

(defn save!
  "Writes `text` to `abs` (project-relative `rel`, for messages) over the version
   seen: `over-seen-version` with `expected-hash` and `base`, then
   `before-write` (when given) is called with the final text and whether it is a
   merge, and may raise to stop the write; then the file is written atomically.
   Returns `{:text :merged? :bytes :line-count}` of what was written."
  [abs rel text {:keys [expected-hash base before-write]}]
  (let [{final-text :text merged? :merged?} (over-seen-version abs rel expected-hash base text)]
    (when before-write (before-write final-text merged?))
    (write-atomic! abs final-text)
    {:text final-text
     :merged? merged?
     :bytes (alength (.getBytes ^String final-text "UTF-8"))
     :line-count (if (empty? final-text) 0 (count (str/split-lines final-text)))}))
