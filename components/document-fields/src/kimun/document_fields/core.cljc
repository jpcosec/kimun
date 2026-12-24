(ns kimun.document-fields.core
  "Document models for the faces (CLI `fields` and the direct `extract`/`render`/
   `validate` commands, HTTP routes and views): the projection linked to a project
   file, its fields read raw or through the projection's descriptor, rendering,
   validation, the text's heading blocks and its digest. One place for the flow
   find-linked-projection → extract → render/validate that each face repeated."
  (:require [kimun.host.interface :as ports]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.markdown.interface.blocks :as blocks]
            [kimun.template.interface :as template]
            [kimun.extractor.interface :as extractor]
            [kimun.typed-document.interface :as typed-document]
            [kimun.renderer.interface :as renderer]
            [kimun.session.interface.session :as session]
            [kimun.project-session.interface :as project-session]))

(defn normalize-path
  "`p` as a project-relative path with `/` and no leading `./`."
  [p]
  (authoring/normalize-rel-path p))

(defn session-db
  "The live db of `session`."
  [session]
  (:db (session/snapshot session)))

(defn linked-projection
  "The `def-projection` of `db` that reads the project file `rel` under `root`
   (the most specific class wins), or nil."
  [db root rel]
  (typed-document/find-projection-for-path db (project-session/repo-files root) rel))

(defn assign-files
  "`{projection-name [rel…]}`: the project files under `root` each of `projs` reads."
  [db root projs]
  (typed-document/assign-projection-files db (project-session/repo-files root) projs))

(defn raw-fields
  "The fields of `text` read with the template of projection `proj`, untyped."
  [proj text]
  (extractor/extract-raw (get-in proj [:spec :template]) text))

(defn descriptor
  "The model descriptor of projection `proj` in `db`."
  [db proj]
  (typed-document/projection-descriptor db proj))

(defn validate-descriptor!
  "Validates a model descriptor map `d`; raises when it is not one."
  [d]
  (template/validate! d))

(defn extract
  "The typed payload of `text` under model descriptor `d`."
  [d text]
  (extractor/extract d text))

(defn extract-raw
  "The untyped values (`{field value}`, string keys) that `template` captures from `text`."
  [template text]
  (extractor/extract-raw template text))

(defn rev-fields
  "The fields of model descriptor `d` that a revision must fill."
  [d]
  (template/rev-fields d))

(defn render
  "The Markdown of `payload` under model descriptor `d`."
  [d payload]
  (renderer/render d payload))

(defn validate
  "Validates `input` against model descriptor `d` in `mode`."
  [d input mode]
  (renderer/validate d input mode))

(defn headings
  "The heading blocks of Markdown `text`: `[{:title :level :lines [start end]}]`."
  [text]
  (vec (for [b (blocks/parse text)
             :when (= "heading" (:type b))]
         {:title (blocks/text-of b)
          :level (:level b)
          :lines [(:start b) (:end b)]})))

(defn digest
  "The content digest of `text` with the default host's hasher."
  [text]
  (ports/digest-str (ports/hasher ports/host) text))
