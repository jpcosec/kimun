(ns kimun.pkg.interface.create
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.pkg.create :as impl]))

(defn check-packages "Delegates to `kimun.pkg.create/check-packages`; see the component interface." [& args] (apply impl/check-packages args))

(defn create-package! "Delegates to `kimun.pkg.create/create-package!`; see the component interface." [& args] (apply impl/create-package! args))

(defn init-plugin-repo! "Delegates to `kimun.pkg.create/init-plugin-repo!`; see the component interface." [& args] (apply impl/init-plugin-repo! args))

(defn parse-ring "Delegates to `kimun.pkg.create/parse-ring`; see the component interface." [& args] (apply impl/parse-ring args))
