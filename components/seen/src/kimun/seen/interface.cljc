(ns kimun.seen.interface
  "The pointer of what was last looked at, and what git says changed since."
  (:require [kimun.seen.core :as impl]))

(defn changed-data "Delegates to `kimun.seen.core/changed-data`; see the component interface." [& args] (apply impl/changed-data args))

(defn pointer "Delegates to `kimun.seen.core/pointer`; see the component interface." [& args] (apply impl/pointer args))

(defn safe-git-changed "Delegates to `kimun.seen.core/safe-git-changed`; see the component interface." [& args] (apply impl/safe-git-changed args))

(defn seen-dir "Delegates to `kimun.seen.core/seen-dir`; see the component interface." [& args] (apply impl/seen-dir args))

(defn set-pointer! "Delegates to `kimun.seen.core/set-pointer!`; see the component interface." [& args] (apply impl/set-pointer! args))

(defn sense "Delegates to `kimun.seen.core/sense`; see the component interface." [& args] (apply impl/sense args))
