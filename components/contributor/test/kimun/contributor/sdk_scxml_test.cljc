(ns kimun.contributor.sdk-scxml-test
  "The `scxml-*` functions of the contributions group: a Datalog cond is answered
   also when the caller passes its own options."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [kimun.contributor.interface.sdk :as contributor]
            [kimun.session.interface.session :as session]))

(deftest a-cond-that-queries-holds-with-the-callers-options
  (let [s (session/open {:sources [{:file "kimun/lifecycle.clj"
                                    :text (slurp (io/resource "kimun/scxml/item_lifecycle.clj"))}]})]
    (try
      (let [fns ((:fns contributor/group) {:root "." :session-box (atom s)})
            transition (get fns 'scxml-transition)]
        (doseq [opts [nil {} {:shape-results (fn [] [])}]]
          (let [r (transition "lifecycle/ItemLifecycle" "lifecycle/item-a" "submit" opts)]
            (is (= [true "lifecycle/t-submit"] ((juxt :allowed? :transition) r)) (pr-str r)))))
      (finally (session/close! s)))))
