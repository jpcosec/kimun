(ns lifecycle
  "Test fixture: the lifecycle of a generic node of class lifecycle/Item as an
   SCXML state machine bound to its nodes with SHACL (`sh/targetClass`,
   `sh/path`), whose states are the SKOS concepts of lifecycle/ItemState, plus
   sample items."
  {:how :declared :by "kimun test fixture"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.sh :as sh]
            [vocab.skos :as skos]
            [vocab.scxml :as scxml]))

(relation state "Lifecycle state of item A (SKOS concept B in lifecycle/ItemState)." {:kind :object})
(relation stage "Current stage of item A." {:kind :datatype})
(relation kind "Kind of item A." {:kind :datatype})
(relation check "Check item declared on item A." {:kind :datatype})
(relation tags "Tags of item A." {:kind :datatype})

(rdf/type lifecycle/Item rdfs/Class)
(rdf/type lifecycle/Part rdfs/Class)
(rdfs/subClassOf lifecycle/Part lifecycle/Item)

(rdf/type lifecycle/ItemState skos/ConceptScheme)
(rdf/type lifecycle/draft skos/Concept)
(skos/inScheme lifecycle/draft lifecycle/ItemState)
(rdf/type lifecycle/active skos/Concept)
(skos/inScheme lifecycle/active lifecycle/ItemState)
(rdf/type lifecycle/review skos/Concept)
(skos/inScheme lifecycle/review lifecycle/ItemState)
(rdf/type lifecycle/closed skos/Concept)
(skos/inScheme lifecycle/closed lifecycle/ItemState)

;; <scxml initial="draft" datamodel="datalog">, bound to every lifecycle/Item
;; and holding its state in lifecycle/state
(rdf/type lifecycle/ItemLifecycle scxml/scxml)
(sh/targetClass lifecycle/ItemLifecycle lifecycle/Item)
(sh/path lifecycle/ItemLifecycle lifecycle/state)
(scxml/datamodel lifecycle/ItemLifecycle "datalog")
(scxml/initial lifecycle/ItemLifecycle lifecycle/draft)
(scxml/state lifecycle/ItemLifecycle lifecycle/draft)
(scxml/state lifecycle/ItemLifecycle lifecycle/active)
(scxml/state lifecycle/ItemLifecycle lifecycle/review)
(scxml/final lifecycle/ItemLifecycle lifecycle/closed)

;; draft --start--> active, assigning stage "work"
(scxml/transition lifecycle/draft lifecycle/t-start)
(scxml/event lifecycle/t-start "start")
(scxml/target lifecycle/t-start lifecycle/active)
(scxml/assign lifecycle/t-start lifecycle/t-start-stage)
(scxml/location lifecycle/t-start-stage lifecycle/stage)
(scxml/expr lifecycle/t-start-stage "work")

;; active --submit [has a check]--> review, assigning stage from the kind
(scxml/transition lifecycle/active lifecycle/t-submit)
(scxml/event lifecycle/t-submit "submit")
(scxml/cond lifecycle/t-submit "[:find ?p :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r \"lifecycle/check\"]]")
(scxml/target lifecycle/t-submit lifecycle/review)
(scxml/assign lifecycle/t-submit lifecycle/t-submit-stage)
(scxml/location lifecycle/t-submit-stage lifecycle/stage)
(scxml/expr lifecycle/t-submit-stage "review {lifecycle/kind}")

;; review --reject--> active: the inverse of submit
(scxml/transition lifecycle/review lifecycle/t-reject)
(scxml/event lifecycle/t-reject "reject")
(scxml/target lifecycle/t-reject lifecycle/active)

;; review --close--> closed (final), assigning two tags
(scxml/transition lifecycle/review lifecycle/t-close)
(scxml/event lifecycle/t-close "close")
(scxml/target lifecycle/t-close lifecycle/closed)
(scxml/assign lifecycle/t-close lifecycle/t-close-tags)
(scxml/location lifecycle/t-close-tags lifecycle/tags)
(scxml/expr lifecycle/t-close-tags "closed")
(scxml/expr lifecycle/t-close-tags "reviewed")

;; on_delete: a retraction closes an item that is not yet closed
(scxml/transition lifecycle/draft lifecycle/t-retract-draft)
(scxml/event lifecycle/t-retract-draft "retract")
(scxml/target lifecycle/t-retract-draft lifecycle/closed)
(scxml/transition lifecycle/active lifecycle/t-retract-active)
(scxml/event lifecycle/t-retract-active "retract")
(scxml/target lifecycle/t-retract-active lifecycle/closed)

;; Sample items: a, b and c are Items, d is a Part (a subclass of Item), and
;; stranger has a state but no class the machine targets.
(rdf/type lifecycle/item-a lifecycle/Item)
(lifecycle/state lifecycle/item-a lifecycle/active)
(lifecycle/stage lifecycle/item-a "work")
(lifecycle/kind lifecycle/item-a "code")
(lifecycle/check lifecycle/item-a "bb test")

(rdf/type lifecycle/item-b lifecycle/Item)
(lifecycle/state lifecycle/item-b lifecycle/active)

(rdf/type lifecycle/item-c lifecycle/Item)
(lifecycle/state lifecycle/item-c lifecycle/closed)

(rdf/type lifecycle/item-d lifecycle/Part)
(lifecycle/state lifecycle/item-d lifecycle/draft)

(lifecycle/state lifecycle/stranger lifecycle/draft)
