(ns desk.sections (:require [desk.base :refer [has-section ref-id basename vals-of term]]))

(defn read-sections [doc]
  (let [f (:front doc)
        id (if (and f (string? (get f "id")) (not (clojure.string/blank? (get f "id"))))
             (term (get f "id"))
             (symbol (basename (:path doc))))]
    (doseq [s (:sections doc)]
      (when-not (clojure.string/blank? (:title s))
        (has-section id (clojure.string/join " > " (:path s)))))))

(reading (files "desk/**/*.md") read-sections)
(reading (files "runs/subagents/**/run.md") read-sections)
(reading (files "deskops/data/views/*.md") read-sections)
(reading (files "views/*.md") read-sections)
(reading (files "sldb/relation_types/*.md") read-sections)
