(ns kimun.http.doctor-test
  "`GET /lint`, `GET /check` and `GET /doctor` over a project with an unresolved `[[link]]`:
   the link is a finding of the knowledge base, and the installation does not see it."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.support :refer [req with-server]]))

(deftest http-lint-and-check-include-broken-links-and-doctor-is-the-installation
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
            check-res (req :get (str base "/check"))
            only-res (req :get (str base "/check?only=expected"))
            doc-res (req :get (str base "/doctor"))]
        (is (= 200 (:status lint-res)))
        (is (some #(and (= "links/unresolved" (:kind %))
                        (= "missing-target" (:target %)))
                  problems)
            "GET /lint surfaces unresolved Markdown [[links]]")
        (is (= 422 (:status check-res)))
        (is (= "check/failed" (get-in check-res [:json :error :type])))
        (is (= "error" (get-in check-res [:json :error :data :verdict])))
        (is (some #(and (= "links/unresolved" (:code %)) (= "backing" (:part %)))
                  (get-in check-res [:json :error :data :findings])))
        (is (every? #(= "expected" (:severity %)) (get-in only-res [:json :error :data :findings])))
        (testing "doctor answers for the installation, whatever the project says"
          ;; the server of the test has no KIMUN_SEMANTIC_PYTHON in its environment: python is
          ;; missing there (`doctor/incomplete`, 7) unless this checkout has its own venv
          (is (contains? #{"complete" "incomplete"}
                         (or (get-in doc-res [:json :data :verdict]) (get-in doc-res [:json :error :data :verdict])))
              (pr-str (:json doc-res)))
          (is (not= "check/failed" (get-in doc-res [:json :error :type])))
          (is (= ["kimun" "pod" "python" "database" "resident" "project"]
                 (map :component (or (get-in doc-res [:json :data :components])
                                     (get-in doc-res [:json :error :data :components])))))
          (is (nil? (or (get-in doc-res [:json :data :summary]) (get-in doc-res [:json :error :data :summary])))))))))
