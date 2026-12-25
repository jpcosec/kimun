(ns kimun.watermark.core-test
  (:require [clojure.test :refer [deftest is]]
            [kimun.host.interface :as host]
            [kimun.watermark.interface :as watermark]
            [kimun.watermark.core :as core]))

(def ^:private wm
  {:schema-version core/schema-version :parser-version "p" :decl-fp "d"
   :files {"a" "1" "b" "2"}})

(deftest schema-version-keeps-stored-watermarks-valid-test
  (is (= "3" core/schema-version)))

(deftest diff-modes-test
  (is (= :noop (:mode (watermark/diff wm wm))))
  (is (= :rebuild (:mode (watermark/diff nil wm))))
  (is (= :rebuild (:mode (watermark/diff wm (assoc wm :decl-fp "e")))))
  (is (= {:mode :incremental-files :changed-files #{"a"} :deleted-files #{"b"}}
         (watermark/diff wm (assoc wm :files {"a" "9"})))))

(deftest prov-activity-is-content-addressed-test
  (let [m {:at "2026-01-01T00:00:00Z" :retract-sources ["b" "a"]}
        act (watermark/prov-activity host/host m)]
    (is (= "kimun" (:actor act)))
    (is (= ["a" "b"] (:retract-sources act)))
    (is (= act (watermark/prov-activity host/host m)))))
