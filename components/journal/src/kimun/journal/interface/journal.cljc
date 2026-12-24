(ns kimun.journal.interface.journal
  "Records every write of a project, lists those activities and reverts them."
  (:refer-clojure :exclude [revert!])
  (:require [kimun.journal.core :as impl]))

(defn record-write! "Delegates to `kimun.journal.core/record-write!`." [& args] (apply impl/record-write! args))
(defn delete-file! "Delegates to `kimun.journal.core/delete-file!`." [& args] (apply impl/delete-file! args))
(defn revert! "Delegates to `kimun.journal.core/revert!`." [& args] (apply impl/revert! args))
(defn filter-activities "Delegates to `kimun.journal.core/filter-activities`." [& args] (apply impl/filter-activities args))
(defn activity "Delegates to `kimun.journal.core/activity`." [& args] (apply impl/activity args))
(defn resolve-entry "Delegates to `kimun.journal.core/resolve-entry`." [& args] (apply impl/resolve-entry args))
(defn outside-project? "Delegates to `kimun.journal.core/outside-project?`." [& args] (apply impl/outside-project? args))
(defn rebuild-mirror! "Delegates to `kimun.journal.core/rebuild-mirror!`." [& args] (apply impl/rebuild-mirror! args))
(defn mirrored-reload "Delegates to `kimun.journal.core/mirrored-reload`." [& args] (apply impl/mirrored-reload args))
