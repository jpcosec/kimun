(ns kimun.ops.workspace-test
  "`kimun.ops.workspace/stat-signature` over the previous signature: reusing trees
   and leaf hashes gives exactly the signature computed from scratch."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.ops.workspace :as ws]
            [kimun.test-util :as ktu]))

(deftest a-signature-over-the-previous-one-equals-a-fresh-one
  (let [tmp (ktu/temp-dir "kimun-sig-")
        put! (fn [rel text]
               (let [f (fs/path tmp rel)]
                 (fs/create-dirs (fs/parent f))
                 (spit (str f) text)))]
    (try
      (doseq [i (range 40)] (put! (str "docs/d" (mod i 4) "/n" i ".md") (str "note " i)))
      (put! "kimun/model.clj" "(ns model)")
      (let [s1 (ws/stat-signature tmp)]
        (testing "nothing changed: the same trees"
          (let [s2 (ws/stat-signature tmp s1)]
            (is (= s1 s2))
            (is (identical? (:file-tree s1) (:file-tree s2)))))
        (testing "an edit, a new file and a deleted one"
          (Thread/sleep 5)
          (put! "docs/d1/n5.md" "note 5, edited and longer")
          (put! "docs/d9/new.md" "new")
          (fs/delete (fs/path tmp "docs/d2/n6.md"))
          (put! "kimun/model.clj" "(ns model) ;; edited")
          (let [incremental (ws/stat-signature tmp s1)
                fresh (ws/stat-signature tmp)]
            (is (= fresh incremental))
            (is (not= (get-in s1 [:file-tree :root]) (get-in fresh [:file-tree :root])))
            (is (not= (get-in s1 [:decl-tree :root]) (get-in fresh [:decl-tree :root]))))))
      (finally (fs/delete-tree tmp)))))
