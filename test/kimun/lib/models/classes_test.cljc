(ns kimun.lib.models.classes-test
  "Unit tests for `kimun.lib.models.classes`: orthogonal mixins, compact vs
   expanded instances, default omission, and reverse subgraph matching."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.lib.models.classes :as classes]))

(def sample-registry
  {"Document"
   {:name "Document"
    :fijas [["desk.base/isa" {:term "Artifact"}]]
    :slots [{:key :format :rel "desk.base/has-format" :default "markdown"}]}

   "WorkItem"
   {:name "WorkItem"
    :extends ["Document"]
    :fijas [["desk.base/tagged" "work.item"]]
    :slots [{:key :status :rel "desk.base/has-status" :default {:term "todo"} :required? true}]}

   "Task"
   {:name "Task"
    :extends ["WorkItem"]
    :fijas [["desk.base/isa" {:term "WorkItem"}]]
    :slots [{:key :depends-on :rel "desk.base/depends-on" :multi? true}]}

   "Zettel"
   {:name "Zettel"
    :fijas [["cogn/isa" {:term "ZettelNote"}]]
    :slots [{:key :links-to :rel "cogn/links-to" :multi? true}]}})

(deftest compose-and-orthogonal-compression-test
  (let [composed (classes/compose-class sample-registry "Task")]
    (is (= ["Document" "WorkItem" "Task"] (:lineage composed)))
    (is (= [["desk.base/isa" {:term "Artifact"}]
            ["desk.base/tagged" "work.item"]
            ["desk.base/isa" {:term "WorkItem"}]]
           (:fijas composed))))

  (testing "compact-instance omits inherited :fijas and defaults across orthogonal mixins"
    (let [id {:term "task-42"}
          vals {:status {:term "todo"} ;; matches default -> omitted!
                :format "markdown"     ;; matches inherited default -> omitted!
                :depends-on [{:term "task-41"}]
                :links-to [{:term "note-1"}]}
          compact (classes/compact-instance sample-registry ["Task" "Zettel"] id vals)
          expanded (classes/expand-instance sample-registry ["Task" "Zettel"] id vals)]
      (is (= [["isa" id {:term "Task"}]
              ["isa" id {:term "Zettel"}]
              ["desk.base/depends-on" id {:term "task-41"}]
              ["cogn/links-to" id {:term "note-1"}]]
             compact))
      (is (> (count expanded) (count compact)))
      (is (some #{["desk.base/has-status" id {:term "todo"}]} expanded))
      (is (some #{["desk.base/isa" id {:term "Artifact"}]} expanded))
      (is (some #{["cogn/isa" id {:term "ZettelNote"}]} expanded)))))

(deftest reverse-match-discovers-patterns-and-hydrates-defaults-test
  (let [t1 {:term "t1"}
        t2 {:term "t2"}
        ;; t1 satisfies Task :fijas even WITHOUT explicit ("isa" t1 Task)
        triples [["desk.base/isa" t1 {:term "Artifact"}]
                 ["desk.base/tagged" t1 "work.item"]
                 ["desk.base/isa" t1 {:term "WorkItem"}]
                 ["desk.base/depends-on" t1 {:term "t0"}]
                 ;; t2 lacks WorkItem tag so does not match Task
                 ["desk.base/isa" t2 {:term "Artifact"}]]
        matches (classes/match-class sample-registry "Task" triples)]
    (is (= 1 (count matches)))
    (is (= t1 (:id (first matches))))
    (is (= {:format "markdown"
            :status {:term "todo"}
            :depends-on [{:term "t0"}]}
           (:values (first matches))))
    (is (= [] (:missing (first matches))))
    (is (= [] (classes/match-class sample-registry "Task" triples {:require-isa? true})))))

(deftest project-subgraph-to-markdown-deterministic-test
  (let [id {:term "task-42"}
        md1 (classes/project-subgraph->markdown sample-registry ["Task" "Zettel"] id
              {:links-to [{:term "note-2"} {:term "note-1"}]
               :depends-on [{:term "task-41"}]})
        md2 (classes/project-subgraph->markdown sample-registry ["Task" "Zettel"] id
              {:depends-on [{:term "task-41"}]
               :links-to [{:term "note-1"} {:term "note-2"}]})
        md-no-fijas (classes/project-subgraph->markdown sample-registry "Task" id {}
                      {:title "Task 42 Custom" :include-fijas? false})]
    (is (= md1 md2))
    (is (clojure.string/includes? md1 "# task-42"))
    (is (clojure.string/includes? md1 "- **Classes:** Task, Zettel"))
    (is (clojure.string/includes? md1 "- **Lineage:** Document -> WorkItem -> Task -> Zettel"))
    (is (clojure.string/includes? md1 "- **status:** todo"))
    (is (clojure.string/includes? md1 "- **links-to:** note-1, note-2"))
    (is (clojure.string/includes? md1 "## Fixed Relations"))
    (is (clojure.string/includes? md-no-fijas "# Task 42 Custom"))
    (is (not (clojure.string/includes? md-no-fijas "## Fixed Relations")))))
