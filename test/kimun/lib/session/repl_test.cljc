(ns kimun.lib.session.repl-test
  "Unit tests for the pure Ring 0 S-expression interpreter `kimun.lib.session.repl`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.graph.interface.db :as db]
            [kimun.lib.session.repl :as repl]))

(def h host/host)

(deftest eval-form-transactions-and-queries
  (let [{db1 :db} (repl/eval-forms h (db/empty-db)
                                   '[(def-relation isa "A is of class B.")
                                     (def-relation anchors "A anchors B.")
                                     (def-type UI.view {:kind :markdown :sections ["Layout"]})
                                     (def-plugin docs {:doc "Docs plugin"})
                                     (def-command docs check {:doc "Check docs"})
                                     (def-command docs/status {:doc "Status docs"})
                                     (assert-prop isa dash UI.view.dashboard)
                                     (assert-prop anchors dash (at "docs/ui.md" ["Layout"]))
                                     (type-of (files "docs/*.md") Doc)
                                     (assert-prop isa (assert-prop isa card UI.view) Reviewed)]
                                   {:context "app" :at {:file "app.clj" :line 10}})]
    (is (= {:relations 2 :propositions 5 :types 1 :type-bindings 1 :plugins 1 :commands 2}
           (:value (repl/eval-form h db1 '(summary)))))
    (is (= 1 (count (:value (repl/eval-form h db1 '(q {:r "app/anchors"}))))))
    (is (= 3 (count (:results (:value (repl/eval-form h db1 '(about UI.view)))))))
    (let [card-prop (first (:value (repl/eval-form h db1 '(q {:r "app/isa" :a card}))))
          about-p (:value (repl/eval-form h db1 (list 'about {:proposition (:id card-prop)})))]
      (is (= card-prop (:proposition-record about-p)))
      (is (= 1 (count (:results about-p)))))
    (is (= [:files] (mapv :via (:results (:value (repl/eval-form h db1 '(about-path "docs/spec.md")))))))
    (is (= 1 (count (:value (repl/eval-form h db1 '(typed {:type Doc}))))))
    (is (= 1 (count (:value (repl/eval-form h db1 '(typed {:kind :files}))))))
    (is (contains? (:value (repl/eval-form h db1 '(relations))) "app/isa"))
    (is (contains? (:value (repl/eval-form h db1 '(types))) "UI.view"))
    (is (contains? (:value (repl/eval-form h db1 '(plugins))) "docs"))
    (is (= #{"docs/check" "docs/status"} (set (keys (:value (repl/eval-form h db1 '(commands docs)))))))
    (is (some #(= "(def-relation r doc)" (:form %))
              (:value (repl/eval-form h db1 '(help)))))
    (is (some #(= "UI" (:term %)) (:value (repl/eval-form h db1 '(terms)))))))

(deftest do-threads-db-and-returns-last-value
  (let [res (repl/eval-form h (db/empty-db)
                            '(do
                               (def-relation depends-on "A depends on B")
                               (assert-prop depends-on svc.api db.core)
                               (assert-prop depends-on svc.api db.cache)
                               (q {:r "depends-on" :a svc.api})))]
    (is (= 2 (count (:value res))))
    (is (= 2 (:propositions (db/summary (:db res)))))
    (testing "Datalog q, d-q, d-pull, and d-schema in pure Ring 0 REPL"
      (is (= #{["svc.api" "db.core"] ["svc.api" "db.cache"]}
             (:value (repl/eval-form h (:db res)
                                     '(q [:find ?a ?b
                                          :where
                                          [?p :prop/r "depends-on"]
                                          [?p :prop/a ?ae]
                                          [?ae :term/name ?a]
                                          [?p :prop/b ?be]
                                          [?be :term/name ?b]])))))
      (is (= ["db.cache" "db.core"]
             (vec (sort (:value (repl/eval-form h (:db res)
                                                '(d-q [:find [?t ...]
                                                       :where
                                                       [?p :prop/b ?be]
                                                       [?be :term/name ?t]])))))))
      (is (= "svc.api"
             (:term/name (:value (repl/eval-form h (:db res) '(d-pull [:term/name] [:entity/id "term:svc.api"]))))))
      (is (= :db.type/ref (get-in (:value (repl/eval-form h (:db res) '(d-schema))) [:prop/a :db/valueType]))))))

(deftest error-handling-in-repl
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"unknown kernel REPL form"
                        (repl/eval-form h (db/empty-db) '(bogus-op 1 2))))
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"expected 3 argument"
                        (repl/eval-form h (db/empty-db) '(assert-prop isa only-a))))
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"head must be a symbol"
                        (repl/eval-form h (db/empty-db) '(1 2 3)))))
