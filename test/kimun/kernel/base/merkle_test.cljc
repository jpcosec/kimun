(ns kimun.kernel.base.merkle-test
  "Tests for Ring 0 hierarchical Merkle tree construction, O(1) root equality,
   branch pruning, and leaf delta detection."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.kernel.base.merkle :as merkle]
            [kimun.kernel.ports.default :as host]))

(deftest build-and-diff-merkle-trees
  (let [files-a {"README.md" [100 10]
                 "desk/atoms/atom-1.md" [200 20]
                 "desk/tasks/task-1.md" [300 30]
                 "desk/reviews/r1.md" [400 40]}
        t-a1 (merkle/build-tree host/host files-a)
        t-a2 (merkle/build-tree host/host {"./desk/reviews/r1.md" [400 40]
                                           "desk\\tasks\\task-1.md" [300 30]
                                           "README.md" [100 10]
                                           "desk/atoms/atom-1.md" [200 20]})]
    (testing "tree hashes are deterministic regardless of map insertion order or slashes"
      (is (string? (:root t-a1)))
      (is (= (:root t-a1) (:root t-a2)))
      (is (= {:changed? false
              :changed-branches #{}
              :changed-leaves #{}
              :deleted-leaves #{}}
             (merkle/diff-trees t-a1 t-a2))))

    (testing "single leaf edit only dirties its ancestor branch chain"
      (let [files-b (assoc files-a "desk/tasks/task-1.md" [301 35])
            t-b (merkle/build-tree host/host files-b)
            d (merkle/diff-trees t-a1 t-b)]
        (is (true? (:changed? d)))
        (is (= #{"" "desk" "desk/tasks"} (:changed-branches d)))
        (is (= #{"desk/tasks/task-1.md"} (:changed-leaves d)))
        (is (= #{} (:deleted-leaves d)))
        (is (= (get-in t-a1 [:branches "desk/atoms"])
               (get-in t-b [:branches "desk/atoms"])))
        (is (= (get-in t-a1 [:branches "desk/reviews"])
               (get-in t-b [:branches "desk/reviews"])))))

    (testing "leaf deletion reports :deleted-leaves strictly on affected branch"
      (let [files-c (dissoc files-a "desk/atoms/atom-1.md")
            t-c (merkle/build-tree host/host files-c)
            d (merkle/diff-trees t-a1 t-c)]
        (is (true? (:changed? d)))
        (is (= #{"desk/atoms/atom-1.md"} (:deleted-leaves d)))
        (is (= #{} (:changed-leaves d)))))))
