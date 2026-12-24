(ns kimun.workspace-io.interface.activity
  "Public interface of `workspace-io` sub-namespace `activity`: delegating wrappers
   over `kimun.workspace-io.activity`."
  (:refer-clojure :exclude [revert!])
  (:require [kimun.workspace-io.activity :as impl]))

(defn record-write! "Delegates to `kimun.workspace-io.activity/record-write!`." [& args] (apply impl/record-write! args))
(defn delete-file! "Delegates to `kimun.workspace-io.activity/delete-file!`." [& args] (apply impl/delete-file! args))
(defn revert! "Delegates to `kimun.workspace-io.activity/revert!`." [& args] (apply impl/revert! args))
(defn filter-activities "Delegates to `kimun.workspace-io.activity/filter-activities`." [& args] (apply impl/filter-activities args))
(defn activity "Delegates to `kimun.workspace-io.activity/activity`." [& args] (apply impl/activity args))
(defn read-activities "Delegates to `kimun.workspace-io.activity/read-activities`." [& args] (apply impl/read-activities args))
(defn blob-bytes "Delegates to `kimun.workspace-io.activity/blob-bytes`." [& args] (apply impl/blob-bytes args))
(defn resolve-entry "Delegates to `kimun.workspace-io.activity/resolve-entry`." [& args] (apply impl/resolve-entry args))
(defn outside-project? "Delegates to `kimun.workspace-io.activity/outside-project?`." [& args] (apply impl/outside-project? args))
(defn mirror-activity! "Delegates to `kimun.workspace-io.activity/mirror-activity!`." [& args] (apply impl/mirror-activity! args))
(defn rebuild-mirror! "Delegates to `kimun.workspace-io.activity/rebuild-mirror!`." [& args] (apply impl/rebuild-mirror! args))
(defn unified-diff "Delegates to `kimun.workspace-io.activity/unified-diff`." [& args] (apply impl/unified-diff args))
(defn include-external-roots "Delegates to `kimun.workspace-io.activity/include-external-roots`." [& args] (apply impl/include-external-roots args))

(defn mirrored-reload "Delegates to `kimun.workspace-io.activity/mirrored-reload`." [& args] (apply impl/mirrored-reload args))
