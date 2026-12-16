(ns kimun.ops.interface.sdk.corpus
  "Public interface of the `ops` component sub-namespace `sdk.corpus`: delegating wrappers over `kimun.ops.sdk.corpus` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.ops.sdk.corpus :as impl]))

(defn lint-links-project "Delegates to `kimun.ops.sdk.corpus/lint-links-project`; see the component interface." [& args] (apply impl/lint-links-project args))

(defn search-terms-in-db "Delegates to `kimun.ops.sdk.corpus/search-terms-in-db`: (search-terms-in-db db query {:k n :class c}) -> [{:id :title :score :tags :ranker}]; `db` is a graph db value, e.g. `(:db (kimun.session.interface.session/snapshot s))`." [& args] (apply impl/search-terms-in-db args))

(defn search-eval-in-db "Delegates to `kimun.ops.sdk.corpus/search-eval-in-db`: (search-eval-in-db db questions {:k :class :depth}) -> {:k :aggregate :questions :out-of-coverage}." [& args] (apply impl/search-eval-in-db args))

(defn search-terms "Delegates to `kimun.ops.sdk.corpus/search-terms-in-session`: (search-terms session query {:k n :class c}) -> [{:id :title :score :tags :ranker}] over the session's live db." [& args] (apply impl/search-terms-in-session args))

(defn resolve-symbol-in-db "Delegates to `kimun.ops.sdk.corpus/resolve-symbol-in-db`: the evaluator's symbol resolution (resolved | ambiguous | missing), never choosing among candidates." [& args] (apply impl/resolve-symbol-in-db args))
