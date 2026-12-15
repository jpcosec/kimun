(ns kimun.ports.interface.treesitter
  "Public interface of the `ports` component sub-namespace `treesitter`: delegating wrappers over `kimun.ports.treesitter` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.ports.treesitter :as impl]))

(defn available? "Delegates to `kimun.ports.treesitter/available?`; see the component interface." [& args] (apply impl/available? args))

(defn block-span "Delegates to `kimun.ports.treesitter/block-span`; see the component interface." [& args] (apply impl/block-span args))

(defn blocks "Delegates to `kimun.ports.treesitter/blocks`; see the component interface." [& args] (apply impl/blocks args))

(defn parse-block "Delegates to `kimun.ports.treesitter/parse-block`; see the component interface." [& args] (apply impl/parse-block args))

(defn parse-lang "Delegates to `kimun.ports.treesitter/parse-lang`; see the component interface." [& args] (apply impl/parse-lang args))

(def parser-version "Delegates to `kimun.ports.treesitter/parser-version`; see the component interface." impl/parser-version)

(defn pod-file "Delegates to `kimun.ports.treesitter/pod-file`; see the component interface." [& args] (apply impl/pod-file args))

(defn source-lines "Delegates to `kimun.ports.treesitter/source-lines`; see the component interface." [& args] (apply impl/source-lines args))

(defn version "Delegates to `kimun.ports.treesitter/version`; see the component interface." [& args] (apply impl/version args))

(defn with-final-newline "Delegates to `kimun.ports.treesitter/with-final-newline`; see the component interface." [& args] (apply impl/with-final-newline args))
