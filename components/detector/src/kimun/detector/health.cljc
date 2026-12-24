(ns kimun.detector.health
  "The health verdict of a project's anchors."
  (:require [kimun.project-session.interface :as project-session]))

(defn health
  "`{:verdict :status :moved :loose :missing}` of the project at `cwd`: `needs-human` when any
   anchor fails to resolve, `degraded` when any supported node is `:moved` or `:loose`, else `ok`."
  [sdk cwd]
  (let [root (project-session/project-root (or cwd "."))
        [cert ancs] (project-session/eval-ro sdk root '(certainty) '(anchors))
        moved (vec (sort (for [[k st] cert :when (= :moved st)] k)))
        loose (vec (sort (for [[k st] cert :when (= :loose st)] k)))
        missing (vec (distinct (sort (for [row ancs
                                           :when (not (contains? #{:resolved :anchored} (:status row)))]
                                       (:ref row)))))
        verdict (cond
                  (seq missing) "needs-human"
                  (or (seq moved) (seq loose)) "degraded"
                  :else "ok")]
    {:verdict verdict
     :status verdict
     :moved moved
     :loose loose
     :missing missing}))
