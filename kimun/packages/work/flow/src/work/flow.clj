(ns work.flow
  "The flow of a piece of work as knowledge: a Task, who runs it and who tests it (roles), where it stands
   (phases) and how it closes. It closes only on evidence: the machine asks for it before the step and the
   shape says it of any graph, also of one written by hand. Reuses `dcterms` (title, description: what has
   to hold), `prov` (the task generates its evidence, the evidence is attributed to who produced it, and
   says pass or fail in `prov/value`) and `rdfs/comment` (why it was dropped)."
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

(sh/NodeShape work.flow/ClosedTaskShape
  {sh/targetClass work.flow/Task
   sh/or [{sh/property [{sh/path work.flow/phase sh/in [work.flow/open work.flow/doing work.flow/testing work.flow/dropped]}]}
          {sh/property [{sh/path prov/generated
                         sh/qualifiedValueShape {sh/property [{sh/path prov/value sh/hasValue "pass"}]}
                         sh/qualifiedMinCount 1}]}]
   sh/message "F5: a closed Task has generated evidence that passes"})

(sh/NodeShape work.flow/EvidenceShape
  {sh/targetClass work.flow/Evidence
   sh/property [{sh/path dcterms/description sh/minCount 1
                 sh/message "F6: Evidence says what was run and what it answered"}
                {sh/path prov/wasAttributedTo sh/minCount 1 sh/maxCount 1
                 sh/message "F6: Evidence is attributed to who produced it"}
                {sh/path prov/value sh/minCount 1 sh/maxCount 1 sh/in ["pass" "fail"]
                 sh/message "F6: Evidence says pass or fail"}]})

;; open --start--> doing --submit--> testing --close--> closed; testing --reject--> doing; drop from any
(rdf/type work.flow/TaskLifecycle scxml/scxml)
(sh/targetClass work.flow/TaskLifecycle work.flow/Task)
(sh/path work.flow/TaskLifecycle work.flow/phase)
(scxml/datamodel work.flow/TaskLifecycle "datalog")
(scxml/initial work.flow/TaskLifecycle work.flow/open)
(scxml/state work.flow/TaskLifecycle work.flow/open)
(scxml/state work.flow/TaskLifecycle work.flow/doing)
(scxml/state work.flow/TaskLifecycle work.flow/testing)
(scxml/final work.flow/TaskLifecycle work.flow/closed)
(scxml/final work.flow/TaskLifecycle work.flow/dropped)

(scxml/transition work.flow/open work.flow/t-start)
(scxml/event work.flow/t-start "start")
(scxml/cond work.flow/t-start "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r \"work.flow/executor\"] [?d :prop/a ?t] [?d :prop/r \"vocab.dcterms/description\"]]")
(scxml/target work.flow/t-start work.flow/doing)

(scxml/transition work.flow/doing work.flow/t-submit)
(scxml/event work.flow/t-submit "submit")
(scxml/cond work.flow/t-submit "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?p :prop/a ?t] [?p :prop/r \"work.flow/executor\"] [?p :prop/b ?x] [?s :prop/a ?t] [?s :prop/r \"work.flow/tester\"] [?s :prop/b ?y] [(not= ?x ?y)]]")
(scxml/target work.flow/t-submit work.flow/testing)

(scxml/transition work.flow/testing work.flow/t-reject)
(scxml/event work.flow/t-reject "reject")
(scxml/cond work.flow/t-reject "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?g :prop/a ?t] [?g :prop/r \"vocab.prov/generated\"] [?g :prop/b ?e] [?who :prop/a ?t] [?who :prop/r \"work.flow/tester\"] [?who :prop/b ?x] [?w :prop/a ?e] [?w :prop/r \"vocab.prov/wasAttributedTo\"] [?w :prop/b ?x] [?v :prop/a ?e] [?v :prop/r \"vocab.prov/value\"] [?v :prop/b ?lit] [?lit :entity/label \"fail\"]]")
(scxml/target work.flow/t-reject work.flow/doing)

(scxml/transition work.flow/testing work.flow/t-close)
(scxml/event work.flow/t-close "close")
(scxml/cond work.flow/t-close "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?g :prop/a ?t] [?g :prop/r \"vocab.prov/generated\"] [?g :prop/b ?e] [?who :prop/a ?t] [?who :prop/r \"work.flow/tester\"] [?who :prop/b ?x] [?w :prop/a ?e] [?w :prop/r \"vocab.prov/wasAttributedTo\"] [?w :prop/b ?x] [?v :prop/a ?e] [?v :prop/r \"vocab.prov/value\"] [?v :prop/b ?lit] [?lit :entity/label \"pass\"]]")
(scxml/target work.flow/t-close work.flow/closed)

(scxml/transition work.flow/open work.flow/t-drop-open)
(scxml/event work.flow/t-drop-open "drop")
(scxml/cond work.flow/t-drop-open "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?c :prop/a ?t] [?c :prop/r \"vocab.rdfs/comment\"]]")
(scxml/target work.flow/t-drop-open work.flow/dropped)
(scxml/transition work.flow/doing work.flow/t-drop-doing)
(scxml/event work.flow/t-drop-doing "drop")
(scxml/cond work.flow/t-drop-doing "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?c :prop/a ?t] [?c :prop/r \"vocab.rdfs/comment\"]]")
(scxml/target work.flow/t-drop-doing work.flow/dropped)
(scxml/transition work.flow/testing work.flow/t-drop-testing)
(scxml/event work.flow/t-drop-testing "drop")
(scxml/cond work.flow/t-drop-testing "[:find ?t :in $ ?subject :where [?t :term/name ?subject] [?c :prop/a ?t] [?c :prop/r \"vocab.rdfs/comment\"]]")
(scxml/target work.flow/t-drop-testing work.flow/dropped)
