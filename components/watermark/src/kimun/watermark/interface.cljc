(ns kimun.watermark.interface
  "Public interface of the `watermark` component: which sources of a project
   changed, and the PROV record of a mutation."
  (:require [kimun.watermark.core :as core]))

(def schema-version
  "Schema + extractor version included in every watermark."
  core/schema-version)

(defn compute
  "Watermark of `root` for `decl-sources` (`{:file :text}`) and `file-paths`:
   `{:schema-version :parser-version :head :decl-fp :decl-merkle-root
   :merkle-root :files-tree :files {path sha}}`."
  [host root decl-sources file-paths]
  (core/compute host root decl-sources file-paths))

(defn diff
  "Compares `old-wm` with `new-wm`: `{:mode :noop|:incremental-files|:rebuild
   :changed-files #{...} :deleted-files #{...}}`."
  [old-wm new-wm]
  (core/diff old-wm new-wm))

(defn prov-activity
  "Normalized `prov:Activity` record, with its content `:id`, for `{:actor :at
   :retract-sources :asserted-ids :used-hashes}`."
  [host activity]
  (core/prov-activity host activity))
