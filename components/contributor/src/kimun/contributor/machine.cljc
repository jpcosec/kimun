(ns kimun.contributor.machine
  "Where a term stands in the project's SCXML machines, and taking a transition of it."
  (:require [kimun.project-session.interface :as project-session]))

(defn term-state
  "`{:machine :state :events}` of term `a` in the machine where it has a real state, with the
   events that state accepts; nil when it has none."
  [sdk cwd a]
  (let [;; the machine where A has a real state ({:state s}); not-target, none,
        ;; ambiguous or unbound answers are no state (the session exposes only
        ;; the two-argument scxml-current-state)
        [machines] (project-session/eval-ro sdk cwd '(scxml-machines))
        ms (vec (map :id machines))
        states (when (seq ms)
                 (apply project-session/eval-ro sdk cwd (map #(list 'scxml-current-state % a) ms)))
        hit (first (keep (fn [[mid s]] (when (and (map? s) (:state s)) {:machine mid :state (:state s)}))
                         (map vector ms states)))]
    (when hit
      (let [m (first (filter #(= (:machine hit) (:id %)) machines))]
        (assoc hit :events (vec (distinct (mapcat :event (filter #(= (:state hit) (:source %)) (:transitions m))))))))))

(defn advance!
  "Takes the transition `event` of term `a` from `state` (what `term-state` answered): evaluates
   it with `scxml-transition` (which writes nothing) and applies each of its mutations with
   `assert!` (persisted declaration, through the activity log, so `kimun history revert` undoes
   it), each new value replacing the standing one (`:replaces`, append-only). Returns
   `{:transition t}` when it is not allowed, else `{:transition t :written n}`."
  [sdk cwd a state event]
  (let [[t] (project-session/eval-ro sdk cwd (list 'scxml-transition (:machine state) a event))]
    (if-not (:allowed? t)
      {:transition t}
      (let [forms (vec (for [m (:mutations t)
                             [v rid] (map vector (:values m) (concat (:replaces m) (repeat nil)))]
                         (list 'assert! (:property m) {:term (:node m)} v
                               (cond-> {:reason (str "kimun next --advance: " event " (" (:from t) " -> " (:target t) ")")}
                                 rid (assoc :replaces rid)))))
            res (apply project-session/eval-rw sdk cwd forms)]
        {:transition t :written (count res)}))))
