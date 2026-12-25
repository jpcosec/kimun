(ns kimun.clojure.interface
  "Public interface of the `clojure` component: structural anchors of Clojure
   source (`.clj`/`.cljc`) as evidence. The implementation lives in
   `kimun.clojure.anchors`; callers require only this namespace."
  (:require [kimun.clojure.anchors :as impl]))

(defn elements
  "The top-level elements of Clojure `text` (see `kimun.clojure.anchors/elements`)."
  ([host text] (impl/elements host text))
  ([host text cst] (impl/elements host text cst)))

(defn matching-elements
  "The elements of `elems` selected by `selector-map`."
  [elems selector-map]
  (impl/matching-elements elems selector-map))

(defn code-outline
  "The namespace and top-level definition outline of Clojure `text`."
  ([text] (impl/code-outline text))
  ([text cst] (impl/code-outline text cst)))

(def language
  "Clojure (`.clj`, `.cljc`) as a `kimun.language-contract.interface` map."
  impl/language)
