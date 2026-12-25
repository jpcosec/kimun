(ns kimun.project-root.interface
  "The root of the project of a working directory, the same for every one who asks."
  (:require [kimun.project-root.core :as impl]))

(defn project-root "Delegates to `kimun.project-root.core/project-root`; see the component interface." [& args] (apply impl/project-root args))

(defn declarations-dir "Delegates to `kimun.project-root.core/declarations-dir`; see the component interface." [& args] (apply impl/declarations-dir args))
