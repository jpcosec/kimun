(ns desk.lifecycle
  "Test fixture: the lifecycle of desk/Task as an SCXML state machine whose
   states are the SKOS concepts of desk/TaskStatus (kimun/desk.clj), plus
   sample tasks. Read together with kimun/desk.clj."
  {:how :declared :by "kimun test fixture"}
  (:require [desk]
            [vocab.rdf :as rdf]
            [vocab.scxml :as scxml]))

;; <scxml initial="draft" datamodel="datalog">
(rdf/type desk/TaskLifecycle scxml/scxml)
(scxml/datamodel desk/TaskLifecycle "datalog")
(scxml/initial desk/TaskLifecycle desk/status-draft)
(scxml/state desk/TaskLifecycle desk/status-draft)
(scxml/state desk/TaskLifecycle desk/status-active)
(scxml/state desk/TaskLifecycle desk/status-ready-for-testing)
(scxml/final desk/TaskLifecycle desk/status-closed)

;; draft --start--> active, assigning current-node "work"
(scxml/transition desk/status-draft desk/t-start)
(scxml/event desk/t-start "start")
(scxml/target desk/t-start desk/status-active)
(scxml/assign desk/t-start desk/t-start-node)
(scxml/location desk/t-start-node desk/current-node)
(scxml/expr desk/t-start-node "work")

;; active --submit [has a validation item]--> ready_for_testing,
;; assigning current-node from the task type
(scxml/transition desk/status-active desk/t-submit)
(scxml/event desk/t-submit "submit")
(scxml/cond desk/t-submit "[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r \"desk/validation\"]]")
(scxml/target desk/t-submit desk/status-ready-for-testing)
(scxml/assign desk/t-submit desk/t-submit-node)
(scxml/location desk/t-submit-node desk/current-node)
(scxml/expr desk/t-submit-node "testing {desk/task-type}")

;; ready_for_testing --reject--> active: the inverse of submit
(scxml/transition desk/status-ready-for-testing desk/t-reject)
(scxml/event desk/t-reject "reject")
(scxml/target desk/t-reject desk/status-active)

;; ready_for_testing --close--> closed (final), assigning two tags
(scxml/transition desk/status-ready-for-testing desk/t-close)
(scxml/event desk/t-close "close")
(scxml/target desk/t-close desk/status-closed)
(scxml/assign desk/t-close desk/t-close-tags)
(scxml/location desk/t-close-tags desk/tags)
(scxml/expr desk/t-close-tags "closed")
(scxml/expr desk/t-close-tags "reviewed")

;; on_delete: a retraction closes a task that is not yet closed
(scxml/transition desk/status-draft desk/t-retract-draft)
(scxml/event desk/t-retract-draft "retract")
(scxml/target desk/t-retract-draft desk/status-closed)
(scxml/transition desk/status-active desk/t-retract-active)
(scxml/event desk/t-retract-active "retract")
(scxml/target desk/t-retract-active desk/status-closed)

;; Sample tasks
(desk/status desk/task-a desk/status-active)
(desk/task-type desk/task-a "task.code")
(desk/validation desk/task-a "bb test")

(desk/status desk/task-b desk/status-active)

(desk/status desk/task-c desk/status-closed)

(desk/status desk/task-d desk/status-draft)
