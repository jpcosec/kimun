(ns kimun.package-scaffold.interface.package-scaffold
  "Public interface of the `package-scaffold` component: per-ring package skeletons, generated
   in memory or written into a project, and plugin repository creation."
  (:require [kimun.package-scaffold.create :as create]
            [kimun.package-scaffold.scaffold :as scaffold]))

(defn scaffold-files "Delegates to `kimun.package-scaffold.scaffold/scaffold-files`; see the component interface." [& args] (apply scaffold/scaffold-files args))

(defn scaffold-plugin-repo "Delegates to `kimun.package-scaffold.scaffold/scaffold-plugin-repo`; see the component interface." [& args] (apply scaffold/scaffold-plugin-repo args))

(defn check-packages "Delegates to `kimun.package-scaffold.create/check-packages`; see the component interface." [& args] (apply create/check-packages args))

(defn create-package! "Delegates to `kimun.package-scaffold.create/create-package!`; see the component interface." [& args] (apply create/create-package! args))

(defn init-plugin-repo! "Delegates to `kimun.package-scaffold.create/init-plugin-repo!`; see the component interface." [& args] (apply create/init-plugin-repo! args))

(defn parse-ring "Delegates to `kimun.package-scaffold.create/parse-ring`; see the component interface." [& args] (apply create/parse-ring args))
