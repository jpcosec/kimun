(ns kimun.shacl.facts
  "The facts of a term with their operational value under the project's shapes."
  (:require [kimun.project-session.interface :as project-session]))

(defn term-facts
  "For each proposition whose subject is term `a` in the project at `cwd`: `{:id :r :b}` plus
   its operational value (`:value :shapes :results`, `:value :unavailable` without the semantic
   adapter) under the options `value-opts` (`:context`)."
  [sdk cwd a value-opts]
  (let [[facts] (project-session/eval-ro sdk
                 cwd
                 (list 'let ['rows (list :results (list 'about a {:exact true}))]
                       (list 'vec
                             (list 'for ['r 'rows
                                         :when (list '= :a (list :side 'r))
                                         :let ['p (list :proposition 'r)]]
                                   (list 'merge
                                         (list 'select-keys 'p [:id :r :b])
                                         (list 'try (list 'select-keys (list 'operational-value (list :id 'p) value-opts) [:value :shapes :results])
                                               (list 'catch 'Exception '_ {:value :unavailable})))))))]
    facts))
