(ns kimun.http.doctor-test
  "`GET /lint` and `GET /doctor` over a project with an unresolved `[[link]]`."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.http.support :refer [req with-server]]))

(deftest http-lint-includes-broken-links-and-doctor-route-responds
  (with-server
    (fn [proj]
      (fs/create-dirs (fs/path proj "kimun"))
      (fs/create-dirs (fs/path proj "docs"))
      (spit (str (fs/path proj "kimun" "rules.clj"))
            "(ns s.web)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\" [\"Title\"] {:type :paragraph :n 1}))\n")
      (spit (str (fs/path proj "docs" "a.md")) "# Title\n\nSee [[missing-target]].\n"))
    (fn [base _proj]
      (let [lint-res (req :get (str base "/lint"))
            problems (get-in lint-res [:json :data :problems])
            doc-res (req :get (str base "/doctor"))]
        (is (= 200 (:status lint-res)))
        (is (some #(and (= "links/unresolved" (:kind %))
                        (= "missing-target" (:target %)))
                  problems)
            "GET /lint surfaces unresolved Markdown [[links]]")
        (is (= 422 (:status doc-res)))
        (is (= "error" (get-in doc-res [:json :error :data :verdict])))))))
