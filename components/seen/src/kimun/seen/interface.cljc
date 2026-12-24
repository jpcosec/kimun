(ns kimun.seen.interface
  "Public interface of the `runtime` component sub-namespace `stores`: delegating wrappers over `kimun.seen.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.seen.core :as impl]))

(defn changed-data "Delegates to `kimun.seen.core/changed-data`; see the component interface." [& args] (apply impl/changed-data args))

(defn eval-ro "Delegates to `kimun.seen.core/eval-ro`; see the component interface." [& args] (apply impl/eval-ro args))
(defn eval-rw "Delegates to `kimun.seen.core/eval-rw`; see the component interface." [& args] (apply impl/eval-rw args))

(defn pointer "Delegates to `kimun.seen.core/pointer`; see the component interface." [& args] (apply impl/pointer args))

(defn safe-git-changed "Delegates to `kimun.seen.core/safe-git-changed`; see the component interface." [& args] (apply impl/safe-git-changed args))

(defn seen-dir "Delegates to `kimun.seen.core/seen-dir`; see the component interface." [& args] (apply impl/seen-dir args))

(defn set-pointer! "Delegates to `kimun.seen.core/set-pointer!`; see the component interface." [& args] (apply impl/set-pointer! args))

(defn write-project-file! "Delegates to `kimun.seen.core/write-project-file!`; see the component interface." [& args] (apply impl/write-project-file! args))
