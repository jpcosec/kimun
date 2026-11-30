(ns kimun.lib.languages
  "The default registry of languages: the `kimun.kernel.trees.language` maps the
   kernel anchors, checks and re-anchors with when nobody says otherwise. The kernel
   never requires a language; whoever calls `kimun.kernel.anchoring.declared` passes
   `:languages default` (or a registry of its own). Order matters: the first language
   that accepts a path reads it, and Markdown comes first, as the reader of an inner
   locator on a path no language accepts."
  (:require [kimun.lib.markdown.anchors :as markdown]
            [kimun.lib.clojure.anchors :as clojure]))

(def default
  "Markdown and Clojure, in that order."
  [markdown/language clojure/language])
