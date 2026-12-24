(ns kimun.search.project
  "Search questions asked of a project: each opens a read-only session of it."
  (:require [clj-yaml.core :as yaml]
            [kimun.project-session.interface :as project-session]))

(defn resolve-terms
  "Resolves `symbols` in one read-only session: `{:terms :resolutions}`, or `{:unresolved r}`
   with the first resolution that is not `:resolved` (ambiguous or missing)."
  [sdk cwd symbols]
  (let [rs (apply project-session/eval-ro sdk cwd (map #(list 'resolve-symbol %) symbols))
        bad (first (remove #(= :resolved (:status %)) rs))]
    (if bad
      {:unresolved bad}
      {:terms (mapv :term rs) :resolutions rs})))

(defn search-project
  "The hits of `(search-terms query o)` in the project at `cwd`."
  [sdk cwd query o]
  (let [sexpr (if (seq o) (list 'search-terms query o) (list 'search-terms query))
        [hits] (project-session/eval-ro sdk cwd sexpr)]
    (vec hits)))

(defn eval-questions
  "Reads the YAML question set at `path` (`questions: [{id, question, expected_atom_ids,
   expected_tags}]`) and answers `(search-eval questions o)` in the project at `cwd`."
  [sdk cwd path o]
  (let [data (yaml/parse-string (slurp path) :keywords false)
        ;; plain maps/vectors: the YAML parser's ordered maps do not survive as an S-expression
        questions (mapv (fn [q] (into {} (map (fn [[k v]] [(str k) (if (sequential? v) (vec v) v)])) q))
                        (get data "questions"))
        [res] (project-session/eval-ro sdk cwd (list 'search-eval questions o))]
    res))
