(ns kimun.document-fields.overview
  "What a project's declared models and the documents they read hold, as data: the
   models, the documents with their fields and version, one document with its
   sections, and a document with the projection that reads it."
  (:require [babashka.fs :as fs]
            [kimun.document-fields.core :as core]
            [kimun.versioned-write.interface.write :as write-seen]))

(defn declared-models
  "`{:models :unavailable}` of `db`, by name: each model as `{:name :fields :base
   :containment :references :semantics :template}`, and `{:name :reason}` for
   each projection that does not compile."
  [db]
  (let [views (for [p (sort-by :name (vals (:projections db)))]
                (try
                  (let [d (core/descriptor db p)]
                    {:ok {:name (:name p)
                          :fields (:fields d)
                          :base (or (:base d) [])
                          :containment (or (:containment d) {})
                          :references (or (:references d) [])
                          :semantics (vec (get d :semantics []))
                          :template (:template d)}})
                  (catch #?(:clj Exception :cljs :default) e
                    {:unavailable {:name (:name p) :reason (ex-message e)}})))]
    {:models (vec (keep :ok views))
     :unavailable (vec (keep :unavailable views))}))

(defn model-template
  "`{:template t}` of the model named `model` in `db`, or nil when there is none."
  [db model]
  (when-let [proj (get-in db [:projections model])]
    {:template (:template (core/descriptor db proj))}))

(defn documents
  "`{:documents :unavailable}` of the project at `root`, by path: each file a
   projection of `db` reads as `{:path :model :payload :version}` (`:version` the
   hash a write compares, `kimun.versioned-write.write/content-hash`), and
   `{:path :model :reason}` for each one that cannot be read."
  [db root]
  (let [by-name (into {} (map (juxt :name identity)) (vals (:projections db)))
        assigned (core/assign-files db root (vals by-name))
        pairs (sort-by :path
                       (for [[proj-name paths] assigned
                             :let [proj (get by-name proj-name)]
                             :when proj
                             p paths]
                         {:path p :projection proj}))
        views (for [{:keys [path projection]} pairs]
                (try
                  (let [bytes (fs/read-all-bytes (fs/path root path))]
                    {:ok {:path path
                          :model (:name projection)
                          :payload (core/raw-fields projection (String. ^bytes bytes "UTF-8"))
                          :version (write-seen/content-hash bytes)}})
                  (catch #?(:clj Exception :cljs :default) e
                    {:unavailable {:path path :model (:name projection) :reason (ex-message e)}})))]
    {:documents (vec (keep :ok views))
     :unavailable (vec (keep :unavailable views))}))

(defn linked-document
  "The document `rel` of the project at `root`: `{:file? :projection :text}`,
   `:projection` the one of `db` that reads it (or nil) and `:text` read only
   when there are both."
  [db root rel]
  (let [abs (fs/path root rel)
        proj (core/linked-projection db root rel)
        file? (fs/regular-file? abs)]
    {:file? file?
     :projection proj
     :text (when (and file? proj) (slurp (str abs)))}))

(defn outline
  "`{:name :model :payload :headings}` of the document `rel` of the project at
   `root`, `:model` and `:payload` nil without a projection; nil when there is no
   such file."
  [db root rel]
  (let [abs (fs/path root rel)]
    (when (fs/regular-file? abs)
      (let [text (slurp (str abs))
            proj (core/linked-projection db root rel)]
        {:name rel
         :model (:name proj)
         :payload (when proj (core/raw-fields proj text))
         :headings (core/headings text)}))))
