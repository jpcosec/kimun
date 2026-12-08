(ns kimun.lib.models.edit-test
  "Unit tests for `kimun.lib.models.edit`: section marker generation, field
   addition/removal, template replacement, and undeclared field checks."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.lib.models.edit :as edit]))

(def ^:private base-descriptor
  {:model/name "TaskDoc"
   :fields [{:name "id" :type :string :required true}
            {:name "status" :type :string :required true}]
   :template "# ⸢rev•id⸥\n\nStatus: ⸢rev•status⸥\n"})

(deftest section-for-field-formats-markers
  (is (= "## Summary\n\n⸢rev•summary⸥" (edit/section-for-field "summary" :string false)))
  (is (= "## Tags\n\n- ⸢optrev,list•tags⸥" (edit/section-for-field "tags" [:list :string] true)))
  (is (= "## Meta\n\n⸢optrev,dict•meta⸥" (edit/section-for-field "meta" :yaml true)))
  (is (= "## Rows\n\n⸢rev,table•rows⸥" (edit/section-for-field "rows" [:list [:map]] false))))

(deftest add-remove-and-check-template-test
  (testing "add-field appends field + heading/marker and rejects duplicates"
    (let [d1 (edit/add-field base-descriptor {:name "notes" :type :string :required false})]
      (is (= 3 (count (:fields d1))))
      (is (str/includes? (:template d1) "## Notes\n\n⸢optrev•notes⸥"))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"already has a field"
                            (edit/add-field d1 {:name "notes" :type :string})))))

  (testing "remove-field strips declaration, heading, and marker, and rejects missing"
    (let [d1 (edit/add-field base-descriptor {:name "notes" :type :string :required false})
          d2 (edit/remove-field d1 "notes")]
      (is (= 2 (count (:fields d2))))
      (is (not (str/includes? (:template d2) "notes")))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"has no field"
                            (edit/remove-field d2 "notes")))))

  (testing "rev-fields, undeclared-fields, set-template, and check-template!"
    (is (= ["id" "status"] (edit/rev-fields base-descriptor)))
    (is (= [] (edit/undeclared-fields base-descriptor)))
    (is (= base-descriptor (edit/check-template! base-descriptor)))
    (let [bad (edit/set-template base-descriptor "# ⸢rev•id⸥\n⸢optrev•ghost⸥\n")]
      (is (= ["ghost"] (edit/undeclared-fields bad)))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"undeclared field"
                            (edit/check-template! bad))))))
