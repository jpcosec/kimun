(ns kimun.include.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.include.config :as config]
            [kimun.include.core :as impl]
            [kimun.include.hook :as hook]))

(defn drift "Delegates to `kimun.include.core/drift`; see the component interface." [& args] (apply impl/drift args))

(defn findings-summary "Delegates to `kimun.include.core/findings-summary`; see the component interface." [& args] (apply impl/findings-summary args))

(defn generated-files "Delegates to `kimun.include.core/generated-files`; see the component interface." [& args] (apply impl/generated-files args))

(defn generated-globs "Delegates to `kimun.include.core/generated-globs`; see the component interface." [& args] (apply impl/generated-globs args))

(defn exclude-globs "Delegates to `kimun.include.core/exclude-globs`; see the component interface." [& args] (apply impl/exclude-globs args))

(def ignore-file "Delegates to `kimun.include.core/ignore-file`; see the component interface." impl/ignore-file)

(defn self-closing-ignore-dir? "Delegates to `kimun.include.core/self-closing-ignore-dir?`; see the component interface." [& args] (apply impl/self-closing-ignore-dir? args))

(defn named-by-ignore-rule "Delegates to `kimun.include.core/named-by-ignore-rule`; see the component interface." [& args] (apply impl/named-by-ignore-rule args))

(defn unreadable-ignored "Delegates to `kimun.include.core/unreadable-ignored`; see the component interface." [& args] (apply impl/unreadable-ignored args))

(defn visible-files "Delegates to `kimun.include.core/visible-files`; see the component interface." [& args] (apply impl/visible-files args))

(def include-file "Delegates to `kimun.include.core/include-file`; see the component interface." impl/include-file)

(defn repo-root "Delegates to `kimun.include.core/repo-root`; see the component interface." [& args] (apply impl/repo-root args))

(defn compile-glob "Delegates to `kimun.include.config/compile-glob`; see the component interface." [& args] (apply config/compile-glob args))

(defn diff "Delegates to `kimun.include.config/diff`; see the component interface." [& args] (apply config/diff args))

(defn normalize-path "Delegates to `kimun.include.config/normalize-path`; see the component interface." [& args] (apply config/normalize-path args))

(defn source-info "Delegates to `kimun.include.core/source-info`; see the component interface." [& args] (apply impl/source-info args))

(defn source-decls "Delegates to `kimun.include.core/source-decls`; see the component interface." [& args] (apply impl/source-decls args))

(defn source-prefixed? "Delegates to `kimun.include.core/source-prefixed?`; see the component interface." [& args] (apply impl/source-prefixed? args))

(defn source-named? "Delegates to `kimun.include.core/source-named?`; see the component interface." [& args] (apply impl/source-named? args))

(defn resolve-source-file "Delegates to `kimun.include.core/resolve-source-file`; see the component interface." [& args] (apply impl/resolve-source-file args))

(defn file-of "Delegates to `kimun.include.core/file-of`; see the component interface." [& args] (apply impl/file-of args))

(defn source-tree "Delegates to `kimun.include.core/source-tree`; see the component interface." [& args] (apply impl/source-tree args))

(defn source-files "Delegates to `kimun.include.core/source-files`; see the component interface." [& args] (apply impl/source-files args))

(defn read-source-file "Delegates to `kimun.include.core/read-source-file`; see the component interface." [& args] (apply impl/read-source-file args))

(defn parse "Delegates to `kimun.include.config/parse`; see the component interface." [& args] (apply config/parse args))

(defn plan "Delegates to `kimun.include.config/plan`; see the component interface." [& args] (apply config/plan args))

(defn install-hook! "Delegates to `kimun.include.hook/install-hook!`; see the component interface." [& args] (apply hook/install-hook! args))

(defn uninstall-hook! "Delegates to `kimun.include.hook/uninstall-hook!`; see the component interface." [& args] (apply hook/uninstall-hook! args))

(defn update-gitignore! "Delegates to `kimun.include.hook/update-gitignore!`; see the component interface." [& args] (apply hook/update-gitignore! args))
