(ns kimun.document-fields.linked
  "One field of a document that a declared projection links: read it, write it."
  (:require [babashka.fs :as fs]
            [kimun.kernel.interface.err :as err]
            [kimun.document-fields.core :as models]
            [kimun.project-session.interface :as project-session]
            [kimun.workspace.interface :as ws]))

(defn read-field
  "`{:projection :value}` of field `field` of document `rel` in the project at `cwd`, read with
   the projection that links it; `docs/missing` or `fields/missing` when there is none."
  [sdk cwd rel field]
  (let [root (project-session/project-root (or cwd "."))]
    (project-session/with-project-session
     (str root)
     {:memory true :read-only true :sdk sdk}
     (fn [{:keys [session]}]
       (let [db (models/session-db session)
             proj (or (models/linked-projection db root rel)
                      (err/raise :docs/missing (str "no projection linked to document `" rel "`") {:path rel}))
             abs (fs/path root rel)
             _ (when-not (fs/regular-file? abs)
                 (err/raise :docs/missing (str "document file not found: " rel) {:path rel}))
             raw (models/raw-fields proj (slurp (str abs)))]
         (when-not (contains? raw field)
           (err/raise :fields/missing
                      (str "field `" field "` not present on `" rel "` under projection `" (:name proj) "`")
                      {:path rel :field field :projection (:name proj)}))
         {:projection (:name proj) :value (get raw field)})))))

(defn write-field!
  "Writes `value` (typed as the token `raw`) to field `field` of document `rel` with
   the SDK `(write-projection! ...)`; returns what it answers."
  [sdk cwd rel field value raw]
  (let [root (project-session/project-root (or cwd "."))]
    (project-session/with-project-session
     (str root)
     {:memory true :sdk sdk}
     (fn [{:keys [session]}]
       (:value (ws/eval-in-session session (list 'write-projection! rel (list 'quote {field value}) {:raw {field raw}})))))))
