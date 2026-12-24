(ns kimun.http.detector-test
  "`/detector/status`, `/detector/tick` and `stores heartbeat` over the resident detector."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.service.in-process :as main]
            [kimun.http.support :refer [req with-server]]))

(deftest http-detector-routes-and-heartbeat-work-with-resident-detector
  (with-server
    (fn [proj]
      (fs/create-dirs (fs/path proj "kimun"))
      (spit (str (fs/path proj "doc.md")) "# Title\n\n## Body\n\nhi\n")
      (spit (str (fs/path proj "kimun" "rules.clj"))
            "(ns s.rules)\n(relation supports \"s\")\n(supports claim (at \"doc.md\" [\"Title\" \"Body\"] {:type :paragraph :n 1}))\n"))
    (fn [base proj]
      (let [st (req :get (str base "/detector/status"))
            _ (is (= 200 (:status st)))
            _ (is (true? (get-in st [:json :ok])))
            t1 (req :post (str base "/detector/tick") {})
            _ (is (= 200 (:status t1)))
            _ (is (= "noop" (get-in t1 [:json :data :mode])))
            _ (spit (str (fs/path proj "doc.md")) "# Title\n\n## Body\n\nupdated\n")
            t2 (req :post (str base "/detector/tick")
                    {:rules [{:name "r-edit" :mutation "doc-edited" :action "reindex"}]})
            _ (is (= 200 (:status t2)))
            _ (is (= "incremental-files" (get-in t2 [:json :data :mode])))
            _ (is (= 1 (count (get-in t2 [:json :data :actions]))))]
        (let [lines-out (with-out-str
                          (main/run ["stores" "heartbeat" "--interval" "0.1" "--beats" "2"]
                                    {"USER" "tester"} proj))
              parsed (mapv #(json/parse-string % true) (remove str/blank? (str/split-lines lines-out)))]
          (is (= ["started" "beat" "beat" "stopped"] (mapv :event parsed)))
          (is (= 1 (get-in (nth parsed 1) [:detector :ticks])))
          (is (= 2 (get-in (nth parsed 2) [:detector :ticks])))
          (is (= "noop" (get-in (nth parsed 2) [:detector :mode]))))))))
