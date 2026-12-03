(ns kimun.lib.declare.reading-cache
  "Disk-backed compressed cache of `(reading ...)` results keyed by
   `[reader-signature path git-blob-sha]` (docs/v2/drafts/diseno-declaraciones.md §6
   & `task-cache-of-readings-by-git-blob-hash`).

   Only clean tracked files matching `HEAD` receive a git blob hash from
   `kimun.kernel.ports.git/blob-hashes`; dirty, staged, or untracked files are
   omitted and always re-read. Storeless projects (no existing `.kimun/`
   directory) remain strictly read-only unless `:write? true` is explicitly
   requested."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.kernel.base.canon :as canon]
            [kimun.kernel.ports.default :as default-host]
            [kimun.kernel.ports.git :as git])
  (:import [java.io BufferedInputStream BufferedOutputStream]
           [java.util.zip GZIPInputStream GZIPOutputStream]))

(def cache-version
  "Format version tag included in every persisted cache payload and reader key."
  "v1")

(defn- clean-path
  "Normalizes relative file path `p` by removing leading `./`."
  [p]
  (str/replace (str p) #"^(\./)+" ""))

(defn- decl-fingerprint
  "Canonical digest over all sorted declaration file contents `{path text}` so any
   change in any `kimun/**/*.clj` invalidates cached readings safely."
  [host decl-sources]
  (let [entries (->> (or decl-sources [])
                     (map (fn [{:keys [file text]}]
                            [(clean-path file) (str text)]))
                     (sort-by first)
                     vec)]
    (canon/digest host {:version cache-version :declarations entries})))

(defn reader-key
  "Deterministic canonical digest identifying reader `r` together with the active
   declaration-set fingerprint `decl-fp`."
  [host decl-fp r]
  (canon/digest host {:version cache-version
                      :decl-fp decl-fp
                      :pattern (:pattern r)
                      :at (:at r)
                      :context (:context r)}))

(defn load-entries
  "Reads cached `{[rkey path blob-sha] {:emitted [...]}}` entries from gzipped
   EDN `cache-file`, returning `{}` when missing, malformed, or version-mismatched."
  [cache-file]
  (when (fs/regular-file? cache-file)
    (try
      (with-open [in (-> (fs/file cache-file) io/input-stream BufferedInputStream. GZIPInputStream. io/reader java.io.PushbackReader.)]
        (let [data (edn/read {:eof nil} in)]
          (if (and (map? data)
                   (= cache-version (:version data))
                   (map? (:entries data)))
            (:entries data)
            {})))
      (catch Exception _
        {}))))

(defn save-entries!
  "Atomically persists `{:version cache-version :entries entries}` as gzipped EDN
   to `cache-file` using a temporary sibling file and move."
  [cache-file entries]
  (let [parent (fs/parent cache-file)]
    (fs/create-dirs parent)
    (let [tmp (fs/path parent (str (fs/file-name cache-file) ".tmp-" (System/nanoTime)))]
      (try
        (with-open [out (-> (fs/file tmp) io/output-stream BufferedOutputStream. GZIPOutputStream. (io/writer :encoding "UTF-8"))]
          (.write out (pr-str {:version cache-version :entries entries})))
        (try
          (fs/move tmp cache-file {:replace-existing true :atomic-move true})
          (catch Exception _
            (fs/move tmp cache-file {:replace-existing true})))
        (finally
          (when (fs/exists? tmp)
            (fs/delete-if-exists tmp)))))))

(defn open-cache
  "Opens a git-blob-hash reading cache session for `root` and `decl-sources`
   (`[{:file rel :text str} ...]`). Returns `{:cache-opt m-or-nil :flush! fn :stats fn}`:
   - `:cache-opt` is suitable to pass directly as `:cache` to `reading/run`, or nil
     when disabled (`KIMUN_NO_READING_CACHE=1` or no clean git blob hashes);
   - `:flush!` persists newly recorded entries to `<root>/.kimun/reading-cache/v1.edn.gz`
     only when `(fs/directory? (fs/path root \".kimun\"))` already exists (or `:write? true`)
     and new misses were recorded.
   Options: `:host` (default `default-host/host`), `:blob-hashes`, `:cache-file`,
   `:write?`, `:env`."
  ([root decl-sources] (open-cache root decl-sources {}))
  ([root decl-sources {:keys [host blob-hashes cache-file write? env] :or {host default-host/host}}]
   (let [disabled? (= "1" (or (get env "KIMUN_NO_READING_CACHE")
                              (System/getenv "KIMUN_NO_READING_CACHE")))
         hashes (when-not disabled?
                  (if (some? blob-hashes)
                    blob-hashes
                    (git/blob-hashes root [".kimun"])))]
     (if (or disabled? (empty? hashes))
       {:cache-opt nil
        :flush! (constantly false)
        :stats (constantly {:hits 0 :misses 0 :entries 0 :persisted? false})}
       (let [store-dir (fs/path root ".kimun")
             can-write? (boolean (or write? (fs/directory? store-dir)))
             target (or cache-file (fs/path store-dir "reading-cache" (str cache-version ".edn.gz")))
             initial (or (load-entries target) {})
             decl-fp (decl-fingerprint host decl-sources)
             state (atom {:entries initial :dirty? false :hits 0 :misses 0 :persisted? false})]
         {:cache-opt
          {:blob-hashes hashes
           :reader-key (partial reader-key host decl-fp)
           :get (fn [k]
                  (let [v (get (:entries @state) k)]
                    (when v
                      (swap! state update :hits inc))
                    v))
           :put! (fn [k entry]
                   (swap! state (fn [s]
                                  (-> s
                                      (assoc-in [:entries k] entry)
                                      (assoc :dirty? true)
                                      (update :misses inc)))))}
          :flush! (fn []
                    (let [s @state]
                      (if (and can-write? (:dirty? s))
                        (do
                          (save-entries! target (:entries s))
                          (swap! state assoc :dirty? false :persisted? true)
                          true)
                        false)))
          :stats (fn []
                   (let [{:keys [hits misses entries persisted?]} @state]
                     {:hits hits :misses misses :entries (count entries) :persisted? persisted? :can-write? can-write?}))})))))
