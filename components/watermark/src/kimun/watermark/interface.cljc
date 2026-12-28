(ns kimun.watermark.interface
  "Public interface of the `watermark` component: which sources of a project
   changed, and the PROV record of a mutation."
  (:require [kimun.watermark.core :as core]))

(defn compute
  "Watermark of `root` for `decl-sources` (`{:file :text}`) and `file-paths`:
   `{:schema-version :parser-version :head :decl-fp :decl-merkle-root
   :merkle-root :files-tree :files {path sha}}`. `known`, the `:files` of the
   watermark kept until now, keeps the entry of every file that still has the
   content it says, so only what changed differs from it."
  ([host root decl-sources file-paths]
   (core/compute host root decl-sources file-paths))
  ([host root decl-sources file-paths known]
   (core/compute host root decl-sources file-paths known)))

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

(defn observe
  "`wm` with the entries of `paths` as the files under `root` are now, without those of
   `gone`, and with the commit HEAD is at now: what a sync takes before reading them."
  [host root wm paths gone]
  (core/observe host root wm paths gone))

(defn as-read
  "`wm` saying, for every path of `read` (`{path text}`), the text that was read."
  [host wm read]
  (core/as-read host wm read))
