(ns kimun.runtime.interface.stores
  "Public interface of the `runtime` component sub-namespace `stores`: delegating wrappers over `kimun.runtime.stores` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.runtime.stores :as impl]))

(defn changed-data "Delegates to `kimun.runtime.stores/changed-data`; see the component interface." [& args] (apply impl/changed-data args))

(defn eval-ro "Delegates to `kimun.runtime.stores/eval-ro`; see the component interface." [& args] (apply impl/eval-ro args))
(defn eval-rw "Delegates to `kimun.runtime.stores/eval-rw`; see the component interface." [& args] (apply impl/eval-rw args))

(defn pointer "Delegates to `kimun.runtime.stores/pointer`; see the component interface." [& args] (apply impl/pointer args))

(defn safe-git-changed "Delegates to `kimun.runtime.stores/safe-git-changed`; see the component interface." [& args] (apply impl/safe-git-changed args))

(defn seen-dir "Delegates to `kimun.runtime.stores/seen-dir`; see the component interface." [& args] (apply impl/seen-dir args))

(defn set-pointer! "Delegates to `kimun.runtime.stores/set-pointer!`; see the component interface." [& args] (apply impl/set-pointer! args))

(defn write-project-file! "Delegates to `kimun.runtime.stores/write-project-file!`; see the component interface." [& args] (apply impl/write-project-file! args))
