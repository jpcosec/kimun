(ns kimun.project-writer.projections
  "Writing documents from their projections: the text of one document from its
   fields, and a batch of them saved as a single write."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.graph.interface.db :as db]
            [kimun.project-files.interface.project-files :as sdk-files]
            [kimun.project-writer.guarded :as guarded]
            [kimun.versioned-write.interface.write :as write-seen]
            [kimun.session.interface.session :as session]
            [kimun.typed-document.interface :as typed-document]))

(defn- str-key [k]
  (if (keyword? k) (name k) (str k)))

(defn compile-projection
  "The text `(write-projection! rel-path fields opts)` writes, without writing:
   `{:path :projection :text}`: `(:base opts)` or the file with `fields` (and
   `(:remove opts)`) edited in place; a document that does not exist is rendered
   from `fields`. The projection is that of the path or `(:projection opts)`.
   `(:raw opts)` gives more fields as VALUE tokens (`{field token}`), read by the
   type of each field; their text must be stored unaltered, and `:values` answers
   what the text holds in them."
  [db root read-now rel-path fields opts]
  (let [norm (authoring/normalize-rel-path rel-path)
        proj (if-let [pn (:projection opts)]
               (let [pn-str (str pn)]
                 (or (some #(when (= pn-str (:name %)) %) (db/projections db))
                     (err/raise :projection/unknown
                                (str "no projection named `" pn-str "`")
                                {:projection pn-str})))
               (or (typed-document/find-projection-for-path db norm)
                   (err/raise :projection/unknown
                              (str "no projection matches path `" norm "`")
                              {:path norm})))
        _ (when (and (= false (get-in proj [:spec :edit-policy :allow-direct?]))
                     (not (:force? opts)))
            (err/raise :projection/policy-denied
                       (str "direct write denied by `:edit-policy` on projection `" (:name proj) "` (pass {:force? true} to override)")
                       {:projection (:name proj) :path norm :edit-policy (get-in proj [:spec :edit-policy])}))
        _ (when-not (map? fields)
            (err/raise :projection/bad-value
                       "write-projection! fields must be a map"
                       {:path norm :fields (pr-str fields)}))
        raws (:raw opts)
        patch (cond-> (into {} (map (fn [[k v]] [(str-key k) v])) fields)
                raws (merge (typed-document/read-tokens db (:name proj) raws)))
        remove-keys (map str-key (or (:remove opts) []))
        base-src (if (string? (:base opts)) (:base opts) (read-now norm))]
    (let [existing? (and (string? base-src) (not (str/blank? base-src)))
          ;; an existing document is edited by the spans of the fields; a new one is rendered
          text (if existing?
                 (typed-document/patch-document db (:name proj) base-src patch
                                                {:remove remove-keys :exact (keys raws)})
                 (typed-document/render db (:name proj)
                                        (reduce-kv (fn [m k v] (if (nil? v) m (assoc m k v))) {} patch)))
          values (when raws (typed-document/field-values db (:name proj) text (keys raws)))]
      (when-not existing?
        (doseq [k (keys raws)
                :let [v (get patch k)]
                :when (and (string? v) (not= v (str (get values k))))]
          (err/raise :projection/field-unlocated
                     (str "field `" k "` cannot hold this text unaltered; nothing was written")
                     {:field k})))
      (cond-> {:path norm :projection (:name proj) :text text}
        raws (assoc :values values)))))

(defn- naming
  "`(f)`, with the document `id` in the message and the data of what it raises."
  [id f]
  (try (f)
       (catch clojure.lang.ExceptionInfo e
         (let [id (or id (:path (ex-data e)))
               msg (ex-message e)]
           (throw (if id
                    (ex-info (if (str/includes? msg id) msg (str id ": " msg))
                             (assoc (ex-data e) :id id)
                             e)
                    e))))))

(defn unchanged
  "The result of a write that leaves the document as it is."
  [path projection text]
  {:path path :projection projection :written false :merged false
   :content-hash (write-seen/content-hash (.getBytes ^String text "UTF-8"))})

(defn save-projections!
  "Writes the documents of `entries` (`[{:path :fields :expected-hash}]`) as one
   write, or none of them: each is compiled from its fields over the file as it
   is, and `:expected-hash`, when given, must be the hash of that file, all
   under the write lock. Hooks, the activity and `reload-fn` are those of
   `guarded-save-many!`. What it raises names the document as `:id`. Returns one
   result per entry, as `write-projection!`."
  [session reload-fn root entries]
  (write-seen/with-write-lock!
   (write-seen/lock-path root)
   {}
   (fn []
     (doseq [{:keys [path expected-hash]} entries]
       (naming path #(write-seen/check-expected-hash! (fs/path root (authoring/normalize-rel-path path))
                                                      path expected-hash)))
     (let [db (:db (session/snapshot session))
           read-now (sdk-files/project-reader root)
           compiled (mapv (fn [{:keys [path fields] :as entry}]
                            (naming path #(merge entry (compile-projection db root read-now path fields {}))))
                          entries)
           changed (filterv #(not= (:text %) (read-now (:path %))) compiled)
           res (when (seq changed)
                 (naming nil #(guarded/guarded-save-many!
                               session reload-fn root
                               (mapv (fn [{:keys [path text expected-hash]}]
                                       {:path path :content text :expected-hash expected-hash})
                                     changed)
                               {:op :write-projection!})))
           saved (zipmap (map :path changed) (:files res))]
       (mapv (fn [{:keys [path projection text]}]
               (if-let [{:keys [merged?] :as file} (get saved path)]
                 (-> file
                     (select-keys [:path :kind :bytes :line-count])
                     (assoc :merged merged?
                            :written true
                            :projection projection
                            :content-hash (:after-hash file)
                            :activity (:activity res)))
                 (unchanged path projection text)))
             compiled)))))
