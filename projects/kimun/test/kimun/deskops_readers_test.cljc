(ns kimun.deskops-readers-test
  "The readers of the deskops desk (`scripts/deskops_readers/`, used by
   `scripts/deskops_compare.py` for E1) over a throwaway desk with one file of each case the
   E1 comparison against sldb exposed (now run on a synthetic desk: runs/subagents/2026-12-07-e1-sintetico): the
   classes sldb tracks that the readers did not read (RunDoc, ViewDoc, RelationTypeDoc,
   AtomAdrDoc, CrossroadDoc), the edge a RelationDoc declares, the Board's pills, rituals and
   tags, a task's `references` and `inherits_from`, a review's `subject` apart from its
   `subject_ref`, a frontmatter with a blank line inside a quoted scalar, and the sections."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def ^:private readers-dir (fs/path "scripts" "deskops_readers"))

(defn- put! [p rel text]
  (fs/create-dirs (fs/parent (fs/path p rel)))
  (spit (str (fs/path p rel)) text))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))))

(def ^:private files
  {"desk/lifecycle/execution-task_activates.md"
   "---\nsource_id: RitualDoc:ritual-execution\ntarget_id: RitualDoc:ritual-testing\nrelation_type: task_activates\ncondition: ''\n---\n# Task activates\n\n## Notes\n\nx\n"
   "desk/lifecycle/type-task_activates.md"
   "---\nname: task_activates\ndirection: directed\ncardinality: many_to_many\naxis: HOW\nsource_types:\n- RitualDoc\ntarget_types:\n- RitualDoc\n---\n# Task activates\n"
   "desk/lifecycle/rule-activation-task-code.md"
   "---\nsubject: model <= TaskCodeDoc\nseverity: error\nmoment: on_transition\n---\n# Rule\n"
   "desk/supersessions/supersedes-atom-b-atom-a.md"
   "---\nsource_id: AtomAdrDoc:atom-b\ntarget_id: AtomAdrDoc:atom-a\nrelation_type: supersedes\n---\n# atom-b supersedes atom-a\n"
   "sldb/relation_types/contains.md"
   "---\nname: contains\ndirection: directed\ncardinality: one_to_many\naxis: WHERE\n---\n# Contains\n"
   "desk/atoms/atom-b.md"
   "---\nid: atom-b\natom_type: atom.adr\nsupersedes: []\npartial_supersedes:\n- atom-a\ntags:\n- system:deskops\n---\n# B\n\n## Context\n\nc\n"
   "desk/atoms/atom-a.md"
   "---\nid: atom-a\ntitle: A\n---\n# A\n"
   "desk/atoms/crossroad-knowledge.md"
   "---\nid: crossroad-knowledge\npath: knowledge\ntitle: Knowledge\n---\n# Knowledge\n"
   "desk/tasks/Board.md"
   "---\nid: board-001\nscope: desk\ntasks:\n- desk/tasks/task-1.md\npills:\n- pill-001\nrituals:\n- ritual-execution\ntags:\n- topic:routing\n---\n# Board\n"
   "desk/tasks/task-1.md"
   "---\nid: task-1\ncurrent_node: RitualDoc:ritual-execution\ninherits_from:\n- task-0\nreferences:\n- desk/drawer/plans/p/diagnostico.md\n- InboxNoteDoc:20261019-note\n---\n# Task 1\n\n## Goal\n\ng\n"
   "desk/reviews/task-1/preflight-1.md"
   "---\nid: review-task-1-preflight-1\nkind: preflight\nsubject: doc:TaskCodeDoc:task-1@sha256:0123abcd\nsubject_ref: ''\nverdict: accepted\nreason: 'first line\n\n  after a blank line'\n---\n# Review\n"
   "desk/reviews/plan/node-1.md"
   "---\nid: review-plan-node-1\nkind: node\nsubject: ''\nsubject_ref: desk/drawer/plans/p/dag.yaml#node:N1\nverdict: pending\n---\n# Review\n"
   "runs/subagents/exec-1/run.md"
   "---\n# run-xxx\nid: run-exec-1\n# Task identifier this run executed against\ntask_id: task-1\nrole_id: role-deskops-executor\nkind: claude\noutcome: success\ntags:\n- runtime:scion\n---\n# Run\n"
   "deskops/data/views/board.md"
   "---\nid: board\nnotation: ''\n---\n# Board view\n"})

(defn- project []
  (let [p (fs/real-path (ktu/temp-dir "kimun-deskops-readers-"))]
    (fs/create-dirs (fs/path p "kimun"))
    (doseq [f (fs/glob readers-dir "*.clj")]
      (fs/copy f (fs/path p "kimun" (fs/file-name f)) {:replace-existing true}))
    (doseq [[rel text] files] (put! p rel text))
    (git! p "init" "-q") (git! p "config" "user.email" "t@e") (git! p "config" "user.name" "t")
    (git! p "add" "-A") (git! p "commit" "-qm" "base")
    p))

(defn- side [x] (if (map? x) (or (:term x) (:value x)) x))

(defn- triples [e]
  (set (for [p (get-in e [:data :read-propositions])]
         [(side (:a p)) (subs (:r p) (inc (.indexOf ^String (:r p) "/"))) (side (:b p))])))

(deftest deskops-readers-cover-what-sldb-indexes
  (let [p (project)
        e (:envelope (main/run ["declare" "read"] {"USER" "tester"} (str p)))
        t (triples e)
        has? (fn [& xs] (contains? t (vec xs)))]
    (is (:ok e) (pr-str (:error e)))
    (is (= [] (get-in e [:data :reading-errors])))
    (testing "a RelationDoc is the edge it declares, R named by its relation type"
      (is (has? "ritual-execution" "task-activates" "ritual-testing"))
      (is (has? "atom-b" "supersedes" "atom-a"))
      (is (has? "execution-task_activates" "isa" "LifecycleRelation")))
    (testing "a RelationTypeDoc is a relation type, not a rule; a RuleDoc stays a rule"
      (is (has? "task_activates" "isa" "RelationType"))
      (is (has? "contains" "isa" "RelationType"))
      (is (not (has? "type-task_activates" "isa" "LifecycleRule")))
      (is (has? "rule-activation-task-code" "isa" "LifecycleRule")))
    (testing "the atom file says its class: decision, crossroad or atom"
      (is (has? "atom-b" "isa" "AtomAdr"))
      (is (has? "atom-b" "adr-partially-supersedes" "atom-a"))
      (is (has? "crossroad-knowledge" "isa" "Crossroad"))
      (is (has? "atom-a" "isa" "Atom")))
    (testing "the Board lists tasks, pills and rituals, and carries its tags"
      (is (has? "board-001" "has-tasks" "task-1"))
      (is (has? "board-001" "has-pills" "pill-001"))
      (is (has? "board-001" "has-rituals" "ritual-execution"))
      (is (has? "board-001" "tagged" "topic:routing")))
    (testing "a task's references go as written; inherits_from as a reference"
      (is (has? "task-1" "cites" "desk/drawer/plans/p/diagnostico.md"))
      (is (has? "task-1" "cites" "InboxNoteDoc:20261019-note"))
      (is (has? "task-1" "inherits-from" "task-0"))
      (is (has? "task-1" "at-node" "ritual-execution")))
    (testing "a review's subject is a document; its subject_ref is a plan node, apart"
      (is (has? "review-task-1-preflight-1" "has-subject" "task-1"))
      (is (has? "review-plan-node-1" "has-subject-ref" "desk/drawer/plans/p/dag.yaml#node:N1"))
      (is (empty? (filter #(and (= "review-plan-node-1" (first %)) (= "has-subject" (second %))) t))))
    (testing "a frontmatter with a blank line inside a quoted scalar is read without a fallback"
      (is (has? "review-task-1-preflight-1" "isa" "Review"))
      (is (has? "review-task-1-preflight-1" "has-verdict" "accepted")))
    (testing "runs and views are read"
      (is (has? "run-exec-1" "isa" "Run"))
      (is (has? "run-exec-1" "run-of-task" "task-1"))
      (is (has? "run-exec-1" "run-by-role" "role-deskops-executor"))
      (is (has? "run-exec-1" "tagged" "runtime:scion"))
      (is (has? "board" "isa" "View")))
    (testing "every heading is a section, with the titles of its ancestors"
      (is (has? "atom-b" "has-section" "B > Context"))
      (is (has? "task-1" "has-section" "Task 1 > Goal"))
      (is (has? "execution-task_activates" "has-section" "Task activates > Notes")))))
