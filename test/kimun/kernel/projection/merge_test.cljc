(ns kimun.kernel.projection.merge-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.projection.merge :as merge]))

(defn- text [& lines] (str (str/join "\n" lines) "\n"))

(deftest changes-on-different-lines-merge
  (let [base (text "# T" "" "uno" "" "dos" "" "tres")
        ours (text "# T" "" "uno editado" "" "dos" "" "tres")
        theirs (text "# T" "" "uno" "" "dos" "" "tres de fuera" "" "cuatro")]
    (is (= {:merged (text "# T" "" "uno editado" "" "dos" "" "tres de fuera" "" "cuatro")}
           (merge/merge3 base ours theirs))))
  (testing "a deletion on one side and an insertion elsewhere on the other"
    (is (= {:merged (text "a" "c" "d" "e")}
           (merge/merge3 (text "a" "b" "c" "d") (text "a" "c" "d") (text "a" "b" "c" "d" "e"))))))

(deftest same-range-clashes
  (let [base (text "a" "b" "c")
        r (merge/merge3 base (text "a" "B ours" "c") (text "a" "B theirs" "c"))]
    (is (= {:conflicts [{:base-from 1 :base-to 2 :ours ["B ours"] :theirs ["B theirs"]}]} r)))
  (testing "two different insertions at the same base point clash"
    (is (= [{:base-from 1 :base-to 1 :ours ["x"] :theirs ["y"]}]
           (:conflicts (merge/merge3 (text "a" "b") (text "a" "x" "b") (text "a" "y" "b"))))))
  (testing "an overlap spanning several hunks of one side reports their union"
    (is (= [{:base-from 1 :base-to 4 :ours ["B" "c" "D"] :theirs ["X"]}]
           (:conflicts (merge/merge3 (text "a" "b" "c" "d" "e")
                                     (text "a" "B" "c" "D" "e")
                                     (text "a" "X" "e")))))))

(deftest identical-change-applies-once
  (is (= {:merged (text "a" "nuevo" "b")}
         (merge/merge3 (text "a" "b") (text "a" "nuevo" "b") (text "a" "nuevo" "b"))))
  (is (= {:merged (text "a" "B" "c" "z")}
         (merge/merge3 (text "a" "b" "c") (text "a" "B" "c") (text "a" "B" "c" "z")))))

(deftest empty-files
  (is (= {:merged ""} (merge/merge3 "" "" "")))
  (is (= {:merged "ours\n"} (merge/merge3 "" "ours\n" "")))
  (is (= {:merged "theirs\n"} (merge/merge3 nil "" "theirs\n")))
  (is (= [{:base-from 0 :base-to 0 :ours ["ours"] :theirs ["theirs"]}]
         (:conflicts (merge/merge3 "" "ours\n" "theirs\n"))))
  (testing "one side empties the file, the other changes nothing"
    (is (= {:merged ""} (merge/merge3 (text "a" "b") "" (text "a" "b"))))))

(deftest hunks-roundtrip
  (let [base ["a" "b" "c" "d" "e" "f"]
        other ["x" "b" "c" "y" "z" "f" "g"]
        hs (merge/hunks base other)]
    (is (= [{:from 0 :to 1 :lines ["x"]} {:from 3 :to 5 :lines ["y" "z"]} {:from 6 :to 6 :lines ["g"]}] hs))))
