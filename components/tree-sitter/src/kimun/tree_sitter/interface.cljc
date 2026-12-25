(ns kimun.tree-sitter.interface
  "Parsing source with the tree-sitter pod, and finding or installing that pod."
  (:require [kimun.tree-sitter.core :as impl]))

(defn available? "Delegates to `kimun.tree-sitter.core/available?`; see the component interface." [& args] (apply impl/available? args))

(defn block-span "Delegates to `kimun.tree-sitter.core/block-span`; see the component interface." [& args] (apply impl/block-span args))

(defn blocks "Delegates to `kimun.tree-sitter.core/blocks`; see the component interface." [& args] (apply impl/blocks args))

(defn cache-pod-path "Delegates to `kimun.tree-sitter.core/cache-pod-path`; see the component interface." [& args] (apply impl/cache-pod-path args))

(defn parse-block "Delegates to `kimun.tree-sitter.core/parse-block`; see the component interface." [& args] (apply impl/parse-block args))

(defn install-pod! "Delegates to `kimun.tree-sitter.core/install-pod!`; see the component interface." [& args] (apply impl/install-pod! args))

(defn missing-pod-message "Delegates to `kimun.tree-sitter.core/missing-pod-message`; see the component interface." [& args] (apply impl/missing-pod-message args))

(defn parse-lang "Delegates to `kimun.tree-sitter.core/parse-lang`; see the component interface." [& args] (apply impl/parse-lang args))

(def parser-version "Delegates to `kimun.tree-sitter.core/parser-version`; see the component interface." impl/parser-version)

(defn resolved-pod "Delegates to `kimun.tree-sitter.core/resolved-pod`; see the component interface." [& args] (apply impl/resolved-pod args))

(defn source-lines "Delegates to `kimun.tree-sitter.core/source-lines`; see the component interface." [& args] (apply impl/source-lines args))

(defn unavailable-data "Delegates to `kimun.tree-sitter.core/unavailable-data`; see the component interface." [& args] (apply impl/unavailable-data args))

(defn version "Delegates to `kimun.tree-sitter.core/version`; see the component interface." [& args] (apply impl/version args))

(defn with-final-newline "Delegates to `kimun.tree-sitter.core/with-final-newline`; see the component interface." [& args] (apply impl/with-final-newline args))

(defn make-parser "Delegates to `kimun.tree-sitter.core/make-parser`; see the component interface." [& args] (apply impl/make-parser args))
