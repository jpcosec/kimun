(ns work.flow
  "The flow of a piece of work as knowledge: a Task, who runs it and who tests it (roles), where it stands
   (phases) and how it closes. It closes only on evidence: the shape says it of any graph, also of one
   written by hand, and the machine does not step while a shape is broken. Reuses `dcterms` (title, description: what has
   to hold), `prov` (the task generates its evidence, the evidence is attributed to who produced it, says
   pass or fail in `prov/value` and stops counting once `prov/wasInvalidatedBy`) and `rdfs/comment` (why
   it was dropped). The shapes say what a Task owes in the phase it is in; no Datalog, so the machine
   moves on Babashka too."
  {:iri "urn:kimun:pkg:work:flow:" :vocab vocab.prov :how :declared :by "kimun"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.skos :as skos]
            [vocab.sh :as sh]
            [vocab.scxml :as scxml]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]))

(relation phase "Where task A stands (a concept of work.flow/Phase); it changes through work.flow/TaskLifecycle." {:kind :object})
(relation executor "Task A is done by agent B: its executor role." {:kind :object})
(relation tester "Task A is checked by agent B: its tester role, never the executor." {:kind :object})
(rdfs/subPropertyOf work.flow/executor prov/wasAssociatedWith)
(rdfs/subPropertyOf work.flow/tester prov/wasAssociatedWith)

(rdf/type work.flow/Task rdfs/Class)
(rdfs/subClassOf work.flow/Task prov/Activity)
(rdf/type work.flow/Evidence rdfs/Class)
(rdfs/subClassOf work.flow/Evidence prov/Entity)

(rdf/type work.flow/Phase skos/ConceptScheme)
(rdf/type work.flow/open skos/Concept)
(skos/inScheme work.flow/open work.flow/Phase)
(rdf/type work.flow/doing skos/Concept)
(skos/inScheme work.flow/doing work.flow/Phase)
(rdf/type work.flow/testing skos/Concept)
(skos/inScheme work.flow/testing work.flow/Phase)
(rdf/type work.flow/closed skos/Concept)
(skos/inScheme work.flow/closed work.flow/Phase)
(rdf/type work.flow/dropped skos/Concept)
(skos/inScheme work.flow/dropped work.flow/Phase)

(sh/NodeShape work.flow/TaskShape
  {sh/targetClass work.flow/Task
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1
                 sh/message "F1: a Task has exactly one title"}
                {sh/path dcterms/description sh/minCount 1
                 sh/message "F2: a Task says what has to hold for it to be done"}
                {sh/path work.flow/phase sh/minCount 1 sh/maxCount 1
                 sh/in [work.flow/open work.flow/doing work.flow/testing work.flow/closed work.flow/dropped]
                 sh/message "F3: a Task stands in one phase of work.flow/Phase"}
                {sh/path work.flow/executor sh/maxCount 1 sh/disjoint work.flow/tester
                 sh/message "F4: a Task has at most one executor, and it is not its tester"}
                {sh/path work.flow/tester sh/maxCount 1
                 sh/message "F4: a Task has at most one tester"}]})

(sh/NodeShape work.flow/ExecutorShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/dropped]}]}
          {sh/property [{sh/path work.flow/executor sh/minCount 1}]}]
   sh/message "F7: a Task names its executor before it starts"})

(sh/NodeShape work.flow/TesterShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/open work.flow/dropped]}]}
          {sh/property [{sh/path work.flow/tester sh/minCount 1}]}]
   sh/message "F8: a Task names its tester before it is submitted"})

(sh/NodeShape work.flow/RetestShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/open work.flow/testing work.flow/closed work.flow/dropped]}]}
          {sh/property [{sh/path prov/generated
                         sh/node {sh/property [{sh/path prov/wasInvalidatedBy sh/minCount 1}]}}]}]
   sh/message "F9: in doing, every evidence already generated is invalidated (prov/wasInvalidatedBy) before submitting again"})

;; The one rule core SHACL cannot say: the pass is of whoever is the tester TODAY.
(sh/NodeShape work.flow/PassShape
  {sh/targetClass work.flow/Task
   sh/sparql {sh/select "SELECT $this WHERE { $this <urn:kimun:pkg:work:flow:phase> ?phase . FILTER (?phase IN (<urn:kimun:pkg:work:flow:testing>, <urn:kimun:pkg:work:flow:closed>)) FILTER NOT EXISTS { $this <http://www.w3.org/ns/prov#generated> ?e . $this <urn:kimun:pkg:work:flow:tester> ?who . ?e <http://www.w3.org/ns/prov#value> \"pass\" . ?e <http://www.w3.org/ns/prov#wasAttributedTo> ?who . FILTER NOT EXISTS { ?e <http://www.w3.org/ns/prov#wasInvalidatedBy> ?by } } }"}
   sh/message "F5: in testing and closed, a Task owes a passing evidence, not invalidated, of its tester"})

(sh/NodeShape work.flow/NoFailShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/open work.flow/doing work.flow/dropped]}]}
          {sh/property [{sh/path prov/generated
                         sh/node {sh/or [{sh/property [{sh/path prov/wasInvalidatedBy sh/minCount 1}]}
                                         {sh/property [{sh/path prov/value sh/hasValue "pass"}]}]}}]}]
   sh/message "F10: in testing and closed, no failing evidence is still valid: reject the Task"})

(sh/NodeShape work.flow/DroppedShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/open work.flow/doing work.flow/testing work.flow/closed]}]}
          {sh/property [{sh/path rdfs/comment sh/minCount 1}]}]
   sh/message "F11: a dropped Task says why (rdfs/comment)"})

(sh/NodeShape work.flow/EvidenceShape
  {sh/targetClass work.flow/Evidence
   sh/property [{sh/path dcterms/description sh/minCount 1
                 sh/message "F6: Evidence says what was run and what it answered"}
                {sh/path prov/wasAttributedTo sh/minCount 1 sh/maxCount 1
                 sh/message "F6: Evidence is attributed to who produced it"}
                {sh/path prov/value sh/minCount 1 sh/maxCount 1 sh/in ["pass" "fail"]
                 sh/message "F6: Evidence says pass or fail"}]})

;; open --start--> doing --submit--> testing --close--> closed; testing --reject--> doing; drop from any.
;; `conforms`: the step is taken while the task owes nothing in the phase it is in (the shapes above), so
;; rejecting and dropping ask for nothing, and what a dropped task owes is said by the phase it reaches.
(rdf/type work.flow/TaskLifecycle scxml/scxml)
(sh/targetClass work.flow/TaskLifecycle work.flow/Task)
(sh/path work.flow/TaskLifecycle work.flow/phase)
(scxml/initial work.flow/TaskLifecycle work.flow/open)
(scxml/state work.flow/TaskLifecycle work.flow/open)
(scxml/state work.flow/TaskLifecycle work.flow/doing)
(scxml/state work.flow/TaskLifecycle work.flow/testing)
(scxml/final work.flow/TaskLifecycle work.flow/closed)
(scxml/final work.flow/TaskLifecycle work.flow/dropped)

(scxml/transition work.flow/open work.flow/t-start)
(scxml/event work.flow/t-start "start")
(scxml/cond work.flow/t-start "conforms")
(scxml/target work.flow/t-start work.flow/doing)

(scxml/transition work.flow/doing work.flow/t-submit)
(scxml/event work.flow/t-submit "submit")
(scxml/cond work.flow/t-submit "conforms")
(scxml/target work.flow/t-submit work.flow/testing)

(scxml/transition work.flow/testing work.flow/t-reject)
(scxml/event work.flow/t-reject "reject")
(scxml/target work.flow/t-reject work.flow/doing)

(scxml/transition work.flow/testing work.flow/t-close)
(scxml/event work.flow/t-close "close")
(scxml/cond work.flow/t-close "conforms")
(scxml/target work.flow/t-close work.flow/closed)

(scxml/transition work.flow/open work.flow/t-drop-open)
(scxml/event work.flow/t-drop-open "drop")
(scxml/target work.flow/t-drop-open work.flow/dropped)
(scxml/transition work.flow/doing work.flow/t-drop-doing)
(scxml/event work.flow/t-drop-doing "drop")
(scxml/target work.flow/t-drop-doing work.flow/dropped)
(scxml/transition work.flow/testing work.flow/t-drop-testing)
(scxml/event work.flow/t-drop-testing "drop")
(scxml/target work.flow/t-drop-testing work.flow/dropped)
