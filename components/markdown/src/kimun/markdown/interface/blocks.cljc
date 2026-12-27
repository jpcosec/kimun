(ns kimun.markdown.interface.blocks
  "Public interface of the `markdown` component sub-namespace `blocks`: delegating wrappers over `kimun.markdown.blocks` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.markdown.blocks :as impl]))

(defn heading-level "Delegates to `kimun.markdown.blocks/heading-level`; see the component interface." [& args] (apply impl/heading-level args))

(defn section-end "Delegates to `kimun.markdown.blocks/section-end`; see the component interface." [& args] (apply impl/section-end args))

(defn leaf-text "Delegates to `kimun.markdown.blocks/leaf-text`; see the component interface." [& args] (apply impl/leaf-text args))

(defn parse "Delegates to `kimun.markdown.blocks/parse`; see the component interface." [& args] (apply impl/parse args))

(defn rows "Delegates to `kimun.markdown.blocks/rows`; see the component interface." [& args] (apply impl/rows args))

(defn text-of "Delegates to `kimun.markdown.blocks/text-of`; see the component interface." [& args] (apply impl/text-of args))
