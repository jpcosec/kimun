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

(defn ignored-skip-set
  "The paths a stat walk of `root` must not enter because git ignores them and no
   `:generated` glob marks them: the project's own and each declared `:sources` folder's
   (under its `@name/…` name). Computed with git; `stat-signature` keeps it in its
   `:ignored`, so the walk that compares signatures needs no git."
  [root]
  (core/ignored-skip-set root))

(defn stat-signature
  "Stats of everything a session of `root` may read, walked without git: `{:stats {rel
   [mtime size ctime]} :ignored #{…}}`. `extra-files` (`{:rel :abs}`) are stat'ed besides
   the tree (the `pkg.edn` and `.clj` entry of each lock package, inside or outside
   `root`); `ignored` is the skip set of `ignored-skip-set` to walk with. Equal
   signatures mean nothing the session may read changed on disk."
  ([root] (core/stat-signature root))
  ([root extra-files] (core/stat-signature root extra-files))
  ([root extra-files ignored] (core/stat-signature root extra-files ignored)))

(defn observe
  "`wm` with the entries of `paths` as the files under `root` are now, without those of
   `gone`, and with the commit HEAD is at now: what a sync takes before reading them."
  [host root wm paths gone]
  (core/observe host root wm paths gone))

(defn as-read
  "`wm` saying, for every path of `read` (`{path text}`), the text that was read."
  [host wm read]
  (core/as-read host wm read))
