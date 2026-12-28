(ns kimun.shacl.facts
  "The facts of a term with their operational value under the project's shapes."
  (:require [clojure.string :as str]
            [kimun.project-session.interface :as project-session]
            [kimun.proposition.interface :as props]))

(defn- facts-form
  "The form that answers `term-facts`."
  [a value-opts]
  (list 'let ['rows (list :results (list 'about a {:exact true}))]
                       (list 'vec
                             (list 'for ['r 'rows
                                         :when (list '= :a (list :side 'r))
                                         :let ['p (list :proposition 'r)]]
                                   (list 'merge
                                         (list 'select-keys 'p [:id :r :b])
                                         (list 'try (list 'select-keys (list 'operational-value (list :id 'p) value-opts) [:value :shapes :results :because :not-in-force])
                                               (list 'catch 'Exception '_ {:value :unavailable})))))))

(defn term-facts
  "For each proposition whose subject is term `a` in the project at `cwd`: `{:id :r :b}` plus
   its operational value (`:value :shapes :results`, `:value :unavailable` without the semantic
   adapter) under the options `value-opts` (`:context`)."
  [sdk cwd a value-opts]
  (first (project-session/eval-ro sdk cwd (facts-form a value-opts))))

(defn- node-text [n]
  (cond (and (map? n) (contains? n :term)) (str (:term n))
        (and (map? n) (contains? n :proposition)) (str "prop:" (subs (str (:proposition n)) 0 (min 12 (count (str (:proposition n))))))
        (and (map? n) (contains? n :literal)) (pr-str (:literal n))
        :else (pr-str n)))

(defn- report
  "The answer of `check NAME` as text, for when some statement was left out for not being
   in force or a date was asked: one row per fact with its value, and what was left out."
  [a context facts left]
  (str/join
   "\n"
   (concat
    [(str "kimun check " a (when context (str " --context " context)) " — the facts about one term under the rules"
          (when context (str " of " context)) ", judged with the facts of every context together, except the ones not in force")
     ""
     (str (count facts) (if (= 1 (count facts)) " fact:" " facts:"))]
    (for [{:keys [id r b value shapes results because]} facts]
      (str "  " (subs (str id) 0 (min 12 (count (str id)))) "  (" r " " a " " (node-text b) ")  "
           (case value
             :not-in-force (str "not in force, so not judged — " because)
             :true (str "holds under " (str/join ", " shapes))
             :false (str "breaks " (str/join ", " shapes) ": " (str/join "; " (distinct (keep :message results))))
             :unknown "unknown: no rule in force covers it"
             :unavailable "not judged: the rule engine is not available (`kimun doctor`)"
             (str value))))
    [""]
    (props/left-out-lines left))))

(defn term-judged
  "`term-facts` of `a` under `value-opts` (`:context`, and `:as-of`, the date asked) with
   what was left out for not being in force on that date: `{:facts [..] :not-in-force left
   :report text}`. `:not-in-force` (`kimun.proposition.validity/left-out`, each row told)
   and `:report` are there only when a statement was left out or a date was asked: an
   answer never loses one in silence, and with no validity written it is the one of
   `term-facts`. A fact that is not in force has `:value :not-in-force`, with `:because`."
  [sdk cwd a value-opts]
  (let [value-opts (into {} (remove (comp nil? val)) value-opts)
        ;; what was left out first: a date that cannot be answered fails before anything is judged
        [left facts] (project-session/eval-ro sdk cwd
                                              (list 'let ['l (list 'not-in-force (select-keys value-opts [:as-of]))]
                                                    (list 'when (list 'or (list :as-of 'l) (list 'pos? (list :count 'l)) (list 'seq (list :unread 'l))) 'l))
                                              (facts-form a value-opts))]
    (cond-> {:facts facts}
      left (assoc :not-in-force left :report (report a (:context value-opts) facts left)))))
