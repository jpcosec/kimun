(ns kimun.project-writer.interface.project-writer
  "Writes files of a project under its hooks and records each write as an activity."
  (:require [kimun.project-writer.declaration :as declaration]
            [kimun.project-writer.guarded :as guarded]))

(defn add-declaration!
  "Validates and appends one declaration form to a `kimun/*.clj` file, and adds it to the session."
  [& args]
  (apply declaration/add-declaration! args))

(defn default-decl-context
  "The `ns` name a declaration file gets from its relative path."
  [& args]
  (apply declaration/default-decl-context args))

(defn file-context
  "The context (`ns` name) of a declaration file from its text, or its default when it has none."
  [& args]
  (apply declaration/file-context args))

(defn after-activity-fn
  "The function that fires the `:after-activity` hooks of a session."
  [& args]
  (apply guarded/after-activity-fn args))

(defn funnel-opts
  "The options of an activity write: who, why, the session and its hooks."
  [& args]
  (apply guarded/funnel-opts args))

(defn guarded-save!
  "Saves one document with the `:before-write` hooks as its guard; the answer carries `:activity`."
  [& args]
  (apply guarded/guarded-save! args))

(defn guarded-save-many!
  "Saves several documents atomically, with every hook run before anything is written."
  [& args]
  (apply guarded/guarded-save-many! args))

(defn hook-opts
  "What a hook of a session needs to run: its executor, the host and the anchor fingerprint."
  [& args]
  (apply guarded/hook-opts args))

(defn invoke-reload!
  "Calls the reload function with the written paths, or without them when it takes none."
  [& args]
  (apply guarded/invoke-reload! args))

(defn context-file
  "The `kimun/*.clj` file of a context."
  [& args]
  (apply declaration/context-file args))

(defn target-context
  "The context of a declaration target under `kimun/`."
  [& args]
  (apply declaration/target-context args))

(defn declare-keeping!
  "Declares a proposal keeping what lives only in the session."
  [& args]
  (apply declaration/declare-keeping! args))
