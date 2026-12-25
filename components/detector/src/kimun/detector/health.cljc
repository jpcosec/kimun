(ns kimun.detector.health
  "The health verdict of a project's anchors."
  (:require [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]))

(defn health
  "`{:verdict :status :moved :loose :missing :unreadable}` of the project at `cwd`:
   `needs-human` when any anchor fails to resolve, `degraded` when any supported node is
   `:moved` or `:loose` or any document could not be read, else `ok`. `:unreadable` is
   how many documents could not be read."
  [sdk cwd]
  (let [root (project-session/project-root (or cwd "."))
        [cert ancs unreadable]
        (project-session/with-project-session
         (str root)
         {:memory true :read-only true :sdk sdk}
         (fn [{:keys [session]}]
           (let [value #(:value (session/eval! session %))]
             [(value '(certainty))
              (value '(anchors))
              ;; a finding about one field still read the rest of the document
              (count (into #{} (map :path)
                           (concat (:reading-rows (session/remembered session))
                                   (remove :field (project-session/projection-problems session)))))])))
        moved (vec (sort (for [[k st] cert :when (= :moved st)] k)))
        loose (vec (sort (for [[k st] cert :when (= :loose st)] k)))
        missing (vec (distinct (sort (for [row ancs
                                           :when (not (contains? #{:resolved :anchored} (:status row)))]
                                       (:ref row)))))
        verdict (cond
                  (seq missing) "needs-human"
                  (or (seq moved) (seq loose) (pos? unreadable)) "degraded"
                  :else "ok")]
    {:verdict verdict
     :status verdict
     :moved moved
     :loose loose
     :missing missing
     :unreadable unreadable}))
