(ns kimun.detector.health-lent-test
  "The health verdict reads the session the service keeps open, it does not open the project again."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.detector.health :as health]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.source-reading.interface.sdk :as support-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private sdk (sdk-compose/compose [support-sdk/group] {}))

(deftest health-uses-the-lent-session
  (let [root (str (ktu/temp-dir "kimun-health-lent-"))
        lent (atom 0)]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "docs"))
      (spit (str (fs/path root "docs" "a.md")) "# A\n")
      (spit (str (fs/path root "kimun" "a.clj"))
            "(ns a \"x\")\n(relation rests-on \"d\")\n(rests-on x (at \"docs/a.md\"))\n(rests-on y (at \"docs/gone.md\"))\n")
      (let [alone (health/health sdk root)
            info (project-session/open-project-session root {:memory true :read-only true :sdk sdk})]
        (is (= ["needs-human" ["at:docs/gone.md"]] ((juxt :verdict :missing) alone)))
        (is (= alone (project-session/with-lender
                       (fn [_root _opts f] (swap! lent inc) (f info))
                       #(health/health sdk root))))
        (is (= 1 @lent)))
      (finally (fs/delete-tree root)))))
