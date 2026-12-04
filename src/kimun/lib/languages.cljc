(ns kimun.lib.languages
  "The default registry of languages: the `kimun.kernel.trees.language` maps the
   kernel anchors, checks and re-anchors with when nobody says otherwise. The kernel
   never requires a language; whoever calls `kimun.kernel.anchoring.declared` passes
   `:languages default` (or a registry of its own). Markdown is the reader of an
   inner locator on a path no language accepts, or one the accepting language does
   not place: it carries `:reads-unaccepted true`, and the order of the registry
   does not change any answer. The code languages (Python, JavaScript, TypeScript,
   TSX, SQL) are the maps of the one generic tree-sitter adapter
   `kimun.lib.code.anchors`, one per table of `kimun.lib.code.grammars`."
  (:require [kimun.lib.markdown.anchors :as markdown]
            [kimun.lib.clojure.anchors :as clojure]
            [kimun.lib.code.anchors :as code]))

(def default
  "Markdown (`:reads-unaccepted`), Clojure, and the code languages of
   `kimun.lib.code.anchors/languages`."
  (into [(assoc markdown/language :reads-unaccepted true) clojure/language] code/languages))
