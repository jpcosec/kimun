(ns kimun.lib.languages
  "The default registry of languages: the `kimun.kernel.trees.language` maps the
   kernel anchors, checks and re-anchors with when nobody says otherwise. The kernel
   never requires a language; whoever calls `kimun.kernel.anchoring.declared` passes
   `:languages default` (or a registry of its own). Markdown is the reader of an
   inner locator on a path no language accepts, or one the accepting language does
   not place: it carries `:reads-unaccepted true`, and the order of the registry
   does not change any answer."
  (:require [kimun.lib.markdown.anchors :as markdown]
            [kimun.lib.clojure.anchors :as clojure]))

(def default
  "Markdown (`:reads-unaccepted`) and Clojure."
  [(assoc markdown/language :reads-unaccepted true) clojure/language])
