(ns kimun.errors.errors-exit-test
  "The exit code of every error type (`kimun.face.errors/exit-for`, docs/v2/06 §1).

   The table is a contract a consumer reads: a wrapper or a script decides whether to retry
   from `:exit`, so a store that cannot be opened must not look like an unexpected failure."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.errors.errors :as errors]))

(deftest the-documented-codes
  (is (= 0 (errors/exit-for nil)))
  (is (= 1 (errors/exit-for :declare/missing)))
  (is (= 2 (errors/exit-for :declare/ambiguous)))
  (is (= 3 (errors/exit-for :declare/invalid)))
  (is (= 4 (errors/exit-for :store/busy)))
  (is (= 5 (errors/exit-for :store/corrupt)))
  (is (= 6 (errors/exit-for :cli/usage)))
  (is (= 7 (errors/exit-for :plan/rejected {:check :capability})))
  (is (= 3 (errors/exit-for :plan/rejected)))
  (is (= 70 (errors/exit-for :something/else))))

(deftest the-families-a-users-input-breaks-are-rejections
  ;; Audited 2026-12-14: 79 raised types landed in 70 (unexpected) because their family had no
  ;; entry in `exit-by-namespace`. 06 §1: 3 is a rejection of the input, 7 a capability the
  ;; operation lacks, 4 a conflict, 5 a failure of the machinery, 70 nothing the caller can fix.
  (testing "input rejection is 3"
    (doseq [t [:action/rejected :action/bad-request :amend/bad-proposition :canon/invalid-value
               :datalog/invalid-query :datalog/unknown-rule :db/invalid-name :db/invalid-relation
               :pkg/bad-input :pkg/invalid-ring :propagate/no-reason :reason/bad-profile
               :repl/invalid-form :sparql/query-error :support/bad-anchor :trees/bad-language
               :vocab/roundtrip-mismatch :vocab/bad-args]]
      (is (= 3 (errors/exit-for t)) (str t))))
  (testing "a capability or a missing dependency is 7"
    (doseq [t [:sparql/read-only :engine/unsupported
               :pkg/engine-not-synced :authoring/locked-sources-required :rdf/no-grammar]]
      (is (= 7 (errors/exit-for t)) (str t))))
  (testing "a conflict or a name that is not there is 4 and 1"
    (doseq [t [:pkg/exists :resident/already-running :write/duplicate-path :write/lock-timeout
               :database/locked :database/conflict]]
      (is (= 4 (errors/exit-for t)) (str t)))
    (is (= 1 (errors/exit-for :scxml/unknown-machine)))
    ;; a publication nobody has by that name is missing; one several have, ambiguous
    (is (= 1 (errors/exit-for :publication/unknown)))
    (is (= 2 (errors/exit-for :publication/ambiguous)))
    ;; the start of the id of several statements is ambiguous; too short a start is rejected
    (is (= 2 (errors/exit-for :proposition/ambiguous)))
    (is (= 3 (errors/exit-for :proposition/short-id)))
    ;; a session in memory keeps no publications: what it lacks is the database
    (is (= 7 (errors/exit-for :publication/no-database))))
  (testing "the machinery failing is 5, and the deliberate internal ones stay 70"
    
    (is (= 5 (errors/exit-for :store/corrupt)))
    ;; the graph was accepted; it is the database that cannot hold one of its forms
    (is (= 5 (errors/exit-for :graph-store/not-storable)))
    ;; nor is it the graph when the database cannot write a publication over the last one
    (is (= 5 (errors/exit-for :database/needs-whole)))
    (doseq [t [:action/failed :cli/unexpected :database/closed :detector/closed]]
      (is (= 70 (errors/exit-for t)) (str t))))
  (testing "the retired namespaces are gone from the table"
    (doseq [t [:query/x :edges/x :store/x :find/x :sections/x :links/x :index/x :route/x]]
      (is (= 70 (errors/exit-for t)) (str t)))))

(def ^:private deliberate-70
  "Types the sources raise on purpose with 70: nothing the caller can fix."
  ;; :query/unknown-proposition (operational-value on an unknown id): the query
  ;; family stays retired from the table by design, so it lands in 70 on purpose
  ;; :resident/interrupted: a sent command got no answer and may have run; :resident/failed:
  ;; the service ended with a code of its own
  ;; :sdk/duplicate-name: two groups a base offers clash, a mistake in kimun's own code
  #{:action/failed :cli/unexpected :database/closed :detector/closed :query/unknown-proposition
    :resident/failed :resident/interrupted :sdk/duplicate-name})

(defn- raised-types
  "Every namespaced error keyword the sources name as a failure, read from the sources."
  []
  (let [pattern #"(?:fail|raise|failure|err/raise|err/fail|env/failure)\s+(:[a-z-]+/[a-z-]+)"
        files (->> (concat (file-seq (java.io.File. "components"))
                           (file-seq (java.io.File. "bases")))
                   (filter #(and (.isFile %)
                                 (re-find #"/src/" (.getPath %))
                                 (re-find #"\.clj[cs]?$" (.getName %))))) ]
    (->> files
         (mapcat (fn [f] (map second (re-seq pattern (slurp f)))))
         (map #(keyword (subs % 1)))
         distinct
         sort)))

(deftest no-raised-error-type-falls-into-unexpected
  ;; The gate for the 2026-12-14 audit (`runs/subagents/2026-12-14-exit-audit/`): 79 raised types
  ;; landed in 70 because their family had no entry in `exit-by-namespace`. A family added later
  ;; without a code fails here, not in a consumer's script.
  (testing "every type the sources raise has a deliberate exit, or is one of `deliberate-70`"
    (let [unexpected (->> (raised-types)
                          (remove deliberate-70)
                          (filter #(= 70 (errors/exit-for %))))]
      (is (seq (raised-types)) "the scan must find types, or it is looking at the wrong root")
      (is (= [] unexpected) (str "types that fall to 70: " (pr-str unexpected)))))
  (testing "the deliberate 70s are still 70"
    (doseq [t deliberate-70]
      (is (= 70 (errors/exit-for t)) (str t)))))
