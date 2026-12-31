(ns wiki.core
  "A wiki as knowledge: each thing is said in one place and the rest cites it. A Context is the game of
   language; a Concept lives in one Context and has one home (an anchor); a Page (Decision, Rule,
   Question, Guide) uses concepts; a Claim is a relation between two arguments, stated somewhere; Evidence
   supports or refutes it. A Claim may also say the world it talks about (wiki.core/scope), deny its
   relation (wiki.core/denied) and say what it is limited to (wiki.core/limitedTo); a prohibition (\"must
   not\") is not a Claim: it is a Rule. The shapes report what is ill formed (they do not block a write)
   and the views answer what is owed. Reuses `skos` (labels, definition, inScheme), `rdf/subject`,
   `rdf/predicate` and `rdf/object` for the parts of a Claim, `rdfs/domain` and `rdfs/range` for the
   signature of a relation, `dcterms` and `prov`."
  {:iri "urn:kimun:pkg:wiki:core:" :vocab vocab.prov :how :declared :by "kimun"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.skos :as skos]
            [vocab.sh :as sh]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]))

(relation context "Page or Claim A belongs to Context B (a Concept says it with skos/inScheme)." {:kind :object})
(relation definedIn "Concept A has its only home at anchor B." {:kind :object})
(relation statedIn "Claim A is stated at anchor B." {:kind :object})
(relation uses "Page A uses Concept B." {:kind :object})
(relation about "Evidence A is about Claim B." {:kind :object})
(relation status "Where page A stands: a concept of wiki.core/PageStatus, or of wiki.core/QuestionStatus for a Question." {:kind :object})
(relation enforcedBy "Rule A is guaranteed by B (a concept of wiki.core/Enforcement)." {:kind :object})
(relation verifiedBy "Rule A is verified by the test at anchor B." {:kind :object})
(relation decider "Question A is decided by B." {:kind :object})
(relation closedBy "Question A was closed by Decision B." {:kind :object})
(relation notApplicable "The field (relation) B does not apply to page A." {:kind :object})
(relation scope "Claim A talks about the world of Scope B, a concept of wiki.core/Scope (actual, prototype, target, proposed; the scheme is open: a project adds its own). At most one per Claim (W12)." {:kind :object})
(relation denied "Claim A denies that its relation holds (true). At most one per Claim (W12). A prohibition (\"must not\") is not a Claim: it is a wiki.core/Rule." {:kind :property})
(relation limitedTo "Claim A holds only for B (\"some controllers\", \"if not confirmed on time\"). At most one per Claim (W12)." {:kind :property})

(rdf/type wiki.core/Context rdfs/Class)
(rdfs/subClassOf wiki.core/Context skos/ConceptScheme)
(rdf/type wiki.core/Concept rdfs/Class)
(rdfs/subClassOf wiki.core/Concept skos/Concept)
(rdf/type wiki.core/Page rdfs/Class)
(rdfs/subClassOf wiki.core/Page prov/Entity)
(rdf/type wiki.core/Decision rdfs/Class)
(rdfs/subClassOf wiki.core/Decision wiki.core/Page)
(rdf/type wiki.core/Rule rdfs/Class)
(rdfs/subClassOf wiki.core/Rule wiki.core/Page)
(rdf/type wiki.core/Question rdfs/Class)
(rdfs/subClassOf wiki.core/Question wiki.core/Page)
(rdf/type wiki.core/Guide rdfs/Class)
(rdfs/subClassOf wiki.core/Guide wiki.core/Page)
(rdf/type wiki.core/Claim rdfs/Class)
(rdfs/subClassOf wiki.core/Claim prov/Entity)
(rdf/type wiki.core/Evidence rdfs/Class)
(rdfs/subClassOf wiki.core/Evidence prov/Entity)

(rdf/type wiki.core/PageStatus skos/ConceptScheme)
(rdf/type wiki.core/proposed skos/Concept)
(skos/inScheme wiki.core/proposed wiki.core/PageStatus)
(rdf/type wiki.core/current skos/Concept)
(skos/inScheme wiki.core/current wiki.core/PageStatus)
(rdf/type wiki.core/replaced skos/Concept)
(skos/inScheme wiki.core/replaced wiki.core/PageStatus)
(rdf/type wiki.core/QuestionStatus skos/ConceptScheme)
(rdf/type wiki.core/open skos/Concept)
(skos/inScheme wiki.core/open wiki.core/QuestionStatus)
(rdf/type wiki.core/closed skos/Concept)
(skos/inScheme wiki.core/closed wiki.core/QuestionStatus)
(rdf/type wiki.core/Enforcement skos/ConceptScheme)
(rdf/type wiki.core/test skos/Concept)
(skos/inScheme wiki.core/test wiki.core/Enforcement)
(rdf/type wiki.core/lint skos/Concept)
(skos/inScheme wiki.core/lint wiki.core/Enforcement)
(rdf/type wiki.core/review skos/Concept)
(skos/inScheme wiki.core/review wiki.core/Enforcement)
(rdf/type wiki.core/nothing skos/Concept)
(skos/inScheme wiki.core/nothing wiki.core/Enforcement)

;; the scope of a Claim is an open scheme: a project adds its own concepts to wiki.core/Scope
(rdf/type wiki.core/Scope skos/ConceptScheme)
(rdf/type wiki.core/actual skos/Concept)
(skos/inScheme wiki.core/actual wiki.core/Scope)
(rdf/type wiki.core/prototype skos/Concept)
(skos/inScheme wiki.core/prototype wiki.core/Scope)
(rdf/type wiki.core/target skos/Concept)
(skos/inScheme wiki.core/target wiki.core/Scope)
(rdf/type wiki.core/proposed skos/Concept)
(skos/inScheme wiki.core/proposed wiki.core/Scope)

(sh/NodeShape wiki.core/ConceptShape
  {sh/targetClass wiki.core/Concept
   sh/property [{sh/path skos/prefLabel sh/minCount 1 sh/maxCount 1
                 sh/message "W1: a Concept has exactly one prefLabel"}
                {sh/path skos/inScheme sh/minCount 1 sh/maxCount 1
                 sh/message "W1: a Concept is in exactly one Context"}
                {sh/path skos/definition sh/minCount 1 sh/maxCount 1
                 sh/message "W1: a Concept has exactly one definition"}
                {sh/path wiki.core/definedIn sh/minCount 1 sh/maxCount 1
                 sh/message "W1: a Concept has exactly one home (wiki.core/definedIn)"}]})

(sh/NodeShape wiki.core/LabelShape
  {sh/targetClass wiki.core/Concept
   sh/sparql {sh/select "SELECT DISTINCT $this WHERE { $this <http://www.w3.org/2004/02/skos/core#inScheme> ?c ; ?p ?label . ?other a <urn:kimun:pkg:wiki:core:Concept> ; <http://www.w3.org/2004/02/skos/core#inScheme> ?c ; ?q ?label . FILTER (?other != $this) FILTER (?p IN (<http://www.w3.org/2004/02/skos/core#prefLabel>, <http://www.w3.org/2004/02/skos/core#altLabel>)) FILTER (?q IN (<http://www.w3.org/2004/02/skos/core#prefLabel>, <http://www.w3.org/2004/02/skos/core#altLabel>)) }"}
   sh/message "W2: two Concepts of a Context do not share a prefLabel or altLabel"})

(sh/NodeShape wiki.core/PageShape
  {sh/targetClass wiki.core/Page
   sh/and [{sh/or [{sh/property [{sh/path dcterms/title sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue dcterms/title}]}]}
           {sh/or [{sh/property [{sh/path wiki.core/status sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/status}]}]}
           {sh/or [{sh/property [{sh/path wiki.core/context sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/context}]}]}]
   sh/message "W3: a Page has a title, a status and a context"})
(sh/NodeShape wiki.core/PageSingleShape
  {sh/targetClass wiki.core/Page
   sh/property [{sh/path dcterms/title sh/maxCount 1
                 sh/message "W3: a Page has one title"}
                {sh/path wiki.core/status sh/maxCount 1
                 sh/message "W3: a Page has one status"}
                {sh/path wiki.core/context sh/maxCount 1
                 sh/message "W3: a Page has one context"}]})

;; a Question stands open or closed; every other page proposed, current or replaced
(sh/NodeShape wiki.core/StatusShape
  {sh/targetClass wiki.core/Page
   sh/or [{sh/class wiki.core/Question
           sh/property [{sh/path wiki.core/status sh/in [wiki.core/open wiki.core/closed]}]}
          {sh/not {sh/class wiki.core/Question}
           sh/property [{sh/path wiki.core/status sh/in [wiki.core/proposed wiki.core/current wiki.core/replaced]}]}]
   sh/message "W3: a Page stands proposed, current or replaced, a Question open or closed"})

(sh/NodeShape wiki.core/ClaimShape
  {sh/targetClass wiki.core/Claim
   sh/property [{sh/path rdf/subject sh/minCount 1 sh/maxCount 1
                 sh/message "W4: a Claim has exactly one subject (rdf/subject)"}
                {sh/path rdf/predicate sh/minCount 1 sh/maxCount 1
                 sh/message "W4: a Claim has exactly one relation (rdf/predicate)"}
                {sh/path rdf/object sh/minCount 1 sh/maxCount 1
                 sh/message "W4: a Claim has exactly one object (rdf/object)"}
                {sh/path wiki.core/context sh/minCount 1 sh/maxCount 1
                 sh/message "W4: a Claim has exactly one context"}
                {sh/path wiki.core/statedIn sh/minCount 1
                 sh/message "W4: a Claim says where it is stated (wiki.core/statedIn)"}]})

;; the optional parts of a Claim, at most one each
(sh/NodeShape wiki.core/ClaimSingleShape
  {sh/targetClass wiki.core/Claim
   sh/property [{sh/path wiki.core/scope sh/maxCount 1
                 sh/message "W12: a Claim has at most one scope (wiki.core/scope)"}
                {sh/path wiki.core/denied sh/maxCount 1
                 sh/message "W12: a Claim is denied at most once (wiki.core/denied)"}
                {sh/path wiki.core/limitedTo sh/maxCount 1
                 sh/message "W12: a Claim has at most one limitedTo (wiki.core/limitedTo)"}]})

;; domain and range of the relation, when it says them, and the context of the concepts used
(sh/NodeShape wiki.core/SignatureShape
  {sh/targetClass wiki.core/Claim
   sh/sparql {sh/select "SELECT DISTINCT $this WHERE { { $this <http://www.w3.org/1999/02/22-rdf-syntax-ns#predicate> ?r ; <http://www.w3.org/1999/02/22-rdf-syntax-ns#subject> ?x . ?r <http://www.w3.org/2000/01/rdf-schema#domain> ?class } UNION { $this <http://www.w3.org/1999/02/22-rdf-syntax-ns#predicate> ?r ; <http://www.w3.org/1999/02/22-rdf-syntax-ns#object> ?x . ?r <http://www.w3.org/2000/01/rdf-schema#range> ?class } FILTER (?class != <http://www.w3.org/2000/01/rdf-schema#Resource>) FILTER (!(isLiteral(?x) && (datatype(?x) = ?class || ?class = <http://www.w3.org/2000/01/rdf-schema#Literal>))) FILTER NOT EXISTS { ?x a ?type . ?type <http://www.w3.org/2000/01/rdf-schema#subClassOf>* ?class } }"}
   sh/message "W5: the subject and object of a Claim fit the domain and range of its relation"})

(sh/NodeShape wiki.core/ScopeShape
  {sh/targetClass wiki.core/Claim
   sh/sparql {sh/select "SELECT DISTINCT $this WHERE { $this <urn:kimun:pkg:wiki:core:context> ?c ; ?part ?x . FILTER (?part IN (<http://www.w3.org/1999/02/22-rdf-syntax-ns#subject>, <http://www.w3.org/1999/02/22-rdf-syntax-ns#object>)) ?x a <urn:kimun:pkg:wiki:core:Concept> . FILTER NOT EXISTS { ?x <http://www.w3.org/2004/02/skos/core#inScheme> ?c } }"}
   sh/message "W5: the concepts of a Claim are of its context"})

(sh/NodeShape wiki.core/EvidenceShape
  {sh/targetClass wiki.core/Evidence
   sh/property [{sh/path wiki.core/about sh/minCount 1 sh/maxCount 1 sh/class wiki.core/Claim
                 sh/message "W6: Evidence is about exactly one Claim"}
                {sh/path dcterms/description sh/minCount 1
                 sh/message "W6: Evidence says what was seen"}
                {sh/path prov/wasAttributedTo sh/minCount 1 sh/maxCount 1
                 sh/message "W6: Evidence is attributed to who saw it"}
                {sh/path dcterms/source sh/minCount 1
                 sh/message "W6: Evidence has a source"}
                {sh/path prov/value sh/minCount 1 sh/maxCount 1 sh/in ["supports" "refutes"]
                 sh/message "W6: Evidence says supports or refutes"}]})

(sh/NodeShape wiki.core/DecisionShape
  {sh/targetClass wiki.core/Decision
   sh/and [{sh/or [{sh/property [{sh/path prov/wasAttributedTo sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue prov/wasAttributedTo}]}]}
           {sh/or [{sh/property [{sh/path dcterms/date sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue dcterms/date}]}]}
           {sh/or [{sh/property [{sh/path dcterms/source sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue dcterms/source}]}]}]
   sh/message "W7: a Decision says who, when and with which source"})

(sh/NodeShape wiki.core/RuleShape
  {sh/targetClass wiki.core/Rule
   sh/and [{sh/or [{sh/property [{sh/path wiki.core/enforcedBy sh/minCount 1 sh/maxCount 1 sh/in [wiki.core/test wiki.core/lint wiki.core/review wiki.core/nothing]}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/enforcedBy}]}]}]
   sh/message "W8: a Rule says what enforces it (test, lint, review or nothing)"})
(sh/NodeShape wiki.core/RuleTestShape
  {sh/targetClass wiki.core/Rule
   sh/or [{sh/not {sh/property [{sh/path wiki.core/enforcedBy sh/hasValue wiki.core/test}]}}
          {sh/property [{sh/path wiki.core/verifiedBy sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/verifiedBy}]}]
   sh/message "W8: a Rule enforced by test says which (wiki.core/verifiedBy)"})

(sh/NodeShape wiki.core/QuestionShape
  {sh/targetClass wiki.core/Question
   sh/and [{sh/or [{sh/property [{sh/path wiki.core/decider sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/decider}]}]}]
   sh/message "W9: a Question names its decider"})
(sh/NodeShape wiki.core/ClosedShape
  {sh/targetClass wiki.core/Question
   sh/property [{sh/path wiki.core/closedBy sh/class wiki.core/Decision
                 sh/message "W9: a Question is closed by a Decision"}]
   sh/or [{sh/not {sh/property [{sh/path wiki.core/status sh/hasValue wiki.core/closed}]}}
          {sh/property [{sh/path wiki.core/closedBy sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue wiki.core/closedBy}]}]
   sh/message "W9: a closed Question names the Decision that closed it (wiki.core/closedBy)"})

(sh/NodeShape wiki.core/ReplacedShape
  {sh/targetClass wiki.core/Page
   sh/or [{sh/not {sh/or [{sh/property [{sh/path wiki.core/status sh/hasValue wiki.core/replaced}]}
                          {sh/property [{sh/path dcterms/isReplacedBy sh/minCount 1}]}]}}
          {sh/and [{sh/or [{sh/property [{sh/path dcterms/isReplacedBy sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue dcterms/isReplacedBy}]}]}
                   {sh/or [{sh/property [{sh/path rdfs/comment sh/minCount 1}]}
                  {sh/property [{sh/path wiki.core/notApplicable sh/hasValue rdfs/comment}]}]}]}]
   sh/message "W10: what is replaced says by what (dcterms/isReplacedBy) and why (rdfs/comment)"})

(sh/NodeShape wiki.core/NotApplicableShape
  {sh/targetClass wiki.core/Page
   sh/sparql {sh/select "SELECT DISTINCT $this WHERE { $this <urn:kimun:pkg:wiki:core:notApplicable> ?field . $this ?field ?value }"}
   sh/message "W11: a field is not filled and marked notApplicable at once"})

;; The queries of the package: declared views (`(view-data "wiki-missing")`), the answer in `:rows`. View
;; names are global to a project, so they carry the `wiki-` prefix. Ids are
;; node references ("term:b/c1"); a class is read from the node's own rdf:type, not from its subclasses.

(def-view wiki-missing "Rows [thing field]: what the shape of its class asks and the thing does not have, except what a page marks notApplicable."
  {:query '[:find ?x ?field
           :where
           [?t :prop/r "vocab.rdf/type"] [?t :prop/a-id ?x] [?t :prop/b-id ?class]
           [?rel :rel/name ?field]
           (or-join [?x ?class ?field]
             (and [(= ?class "term:wiki.core/Concept")] [(contains? #{"vocab.skos/prefLabel" "vocab.skos/inScheme" "vocab.skos/definition" "wiki.core/definedIn"} ?field)])
             (and [(= ?class "term:wiki.core/Claim")] [(contains? #{"vocab.rdf/subject" "vocab.rdf/predicate" "vocab.rdf/object" "wiki.core/context" "wiki.core/statedIn"} ?field)])
             (and [(= ?class "term:wiki.core/Evidence")] [(contains? #{"wiki.core/about" "vocab.dcterms/description" "vocab.prov/wasAttributedTo" "vocab.dcterms/source" "vocab.prov/value"} ?field)])
             (and [(contains? #{"term:wiki.core/Page" "term:wiki.core/Decision" "term:wiki.core/Rule" "term:wiki.core/Question" "term:wiki.core/Guide"} ?class)] [(contains? #{"vocab.dcterms/title" "wiki.core/status" "wiki.core/context"} ?field)])
             (and [(= ?class "term:wiki.core/Decision")] [(contains? #{"vocab.prov/wasAttributedTo" "vocab.dcterms/date" "vocab.dcterms/source"} ?field)])
             (and [(= ?class "term:wiki.core/Rule")] [(contains? #{"wiki.core/enforcedBy"} ?field)])
             (and [(= ?class "term:wiki.core/Question")] [(contains? #{"wiki.core/decider"} ?field)])
             (and [(= ?class "term:wiki.core/Rule")] [?c :prop/a-id ?x] [?c :prop/r "wiki.core/enforcedBy"] [?c :prop/b-id "term:wiki.core/test"] [(contains? #{"wiki.core/verifiedBy"} ?field)])
             (and [(= ?class "term:wiki.core/Question")] [?c :prop/a-id ?x] [?c :prop/r "wiki.core/status"] [?c :prop/b-id "term:wiki.core/closed"] [(contains? #{"wiki.core/closedBy"} ?field)])
             (and [(contains? #{"term:wiki.core/Page" "term:wiki.core/Decision" "term:wiki.core/Rule" "term:wiki.core/Question" "term:wiki.core/Guide"} ?class)]
                  (or-join [?x]
                    (and [?c :prop/a-id ?x] [?c :prop/r "wiki.core/status"] [?c :prop/b-id "term:wiki.core/replaced"])
                    (and [?c :prop/a-id ?x] [?c :prop/r "vocab.dcterms/isReplacedBy"])) [(contains? #{"vocab.dcterms/isReplacedBy" "vocab.rdfs/comment"} ?field)]))
           ;; a `(files …)` pattern says the class of its files: it is no page itself
           (not [(clojure.string/starts-with? ?x "files:")])
           (not-join [?x ?field] [?p :prop/a-id ?x] [?p :prop/r ?field])
           (not-join [?x ?class ?field]
             [(contains? #{"term:wiki.core/Page" "term:wiki.core/Decision" "term:wiki.core/Rule" "term:wiki.core/Question" "term:wiki.core/Guide"} ?class)]
             [(str "term:" ?field) ?marked]
             [?n :prop/a-id ?x] [?n :prop/r "wiki.core/notApplicable"] [?n :prop/b-id ?marked])]})

(def-view wiki-unsupported "Rows [claim]: the claims no standing evidence supports (never a truth value)."
  {:query '[:find ?claim
           :where [?t :prop/r "vocab.rdf/type"] [?t :prop/a-id ?claim] [?t :prop/b-id "term:wiki.core/Claim"]
           (not [(clojure.string/starts-with? ?claim "files:")])
           (not-join [?claim]
             [?ae :prop/r "wiki.core/about"] [?ae :prop/b-id ?claim] [?ae :prop/a-id ?e]
                  [?ve :prop/a-id ?e] [?ve :prop/r "vocab.prov/value"] [?ve :prop/b-id "lit:\"supports\""]
                  (not-join [?e] [?i :prop/a-id ?e] [?i :prop/r "vocab.prov/wasInvalidatedBy"]))]})

(def-view wiki-conflicts "Rows [claim]: the claims with standing evidence both for and against."
  {:query '[:find ?claim
           :where [?t :prop/r "vocab.rdf/type"] [?t :prop/a-id ?claim] [?t :prop/b-id "term:wiki.core/Claim"]
           [?ae :prop/r "wiki.core/about"] [?ae :prop/b-id ?claim] [?ae :prop/a-id ?e]
                  [?ve :prop/a-id ?e] [?ve :prop/r "vocab.prov/value"] [?ve :prop/b-id "lit:\"supports\""]
                  (not-join [?e] [?i :prop/a-id ?e] [?i :prop/r "vocab.prov/wasInvalidatedBy"])
           [?af :prop/r "wiki.core/about"] [?af :prop/b-id ?claim] [?af :prop/a-id ?f]
                  [?vf :prop/a-id ?f] [?vf :prop/r "vocab.prov/value"] [?vf :prop/b-id "lit:\"refutes\""]
                  (not-join [?f] [?i :prop/a-id ?f] [?i :prop/r "vocab.prov/wasInvalidatedBy"])]})

;; What `wiki-clashes` and `wiki-scope-mixes` share: the two views differ only in the scope. Each
;; optional part of a Claim is read into a value of its own ("unstated" when missing) and the values are
;; compared. The order of the clauses is what makes it fast: always first the one that names what is
;; already bound (the Claim, the subject), also inside an `or-join`, which is answered once per pair.
(defn- optional-part
  "The clause that binds `value` to what `claim` says with `relation`, or to \"unstated\"."
  [claim relation value]
  (list 'or-join [claim value]
        (list 'and ['?o :prop/a-id claim] ['?o :prop/r relation] ['?o :prop/b-id value])
        (list 'and
              ['?t :prop/a-id claim] ['?t :prop/r "vocab.rdf/type"] ['?t :prop/b-id "term:wiki.core/Claim"]
              (list 'not ['?n :prop/a-id claim] ['?n :prop/r relation])
              [(list 'str "unstated") value])))

(defn- denied-part
  "The clause that binds `value` to \"denied\" when `claim` says it with the value true, or to \"affirmed\"."
  [claim value]
  (let [denied (fn [p] [[p :prop/a-id claim] [p :prop/r "wiki.core/denied"] [p :prop/b-id "lit:true"]])]
    (list 'or-join [claim value]
          (concat ['and] (denied '?o) [[(list 'str "denied") value]])
          (list 'and
                ['?t :prop/a-id claim] ['?t :prop/r "vocab.rdf/type"] ['?t :prop/b-id "term:wiki.core/Claim"]
                (cons 'not (denied '?n))
                [(list 'str "affirmed") value]))))

(def ^:private clashing-pair-clauses
  "The `:where` clauses of any clashing pair of Claims, whatever its scope: `?x` and `?y` are Claims
   over the same subject and relation, in the same context, with the same limitedTo (or both
   without one), and they clash — either the relation is owl/FunctionalProperty, the objects differ
   and neither Claim is denied, or the object is the same and exactly one is denied. A `denied`
   counts only when its value is true. The join starts at the shared subject and relation, and
   `?scx` and `?scy` are left bound to the scopes."
  (vec (concat
        '[[?sx :prop/r "vocab.rdf/subject"] [?sx :prop/a-id ?x] [?sx :prop/b-id ?s]
          [?sy :prop/b-id ?s] [?sy :prop/r "vocab.rdf/subject"] [?sy :prop/a-id ?y]
          [(< ?x ?y)]
          [?px :prop/a-id ?x] [?px :prop/r "vocab.rdf/predicate"] [?px :prop/b-id ?rel]
          [?py :prop/a-id ?y] [?py :prop/r "vocab.rdf/predicate"] [?py :prop/b-id ?rel]
          [?tx :prop/a-id ?x] [?tx :prop/r "vocab.rdf/type"] [?tx :prop/b-id "term:wiki.core/Claim"]
          [?ty :prop/a-id ?y] [?ty :prop/r "vocab.rdf/type"] [?ty :prop/b-id "term:wiki.core/Claim"]
          [?cx :prop/a-id ?x] [?cx :prop/r "wiki.core/context"] [?cx :prop/b-id ?c]
          [?cy :prop/a-id ?y] [?cy :prop/r "wiki.core/context"] [?cy :prop/b-id ?c]
          [?ox :prop/a-id ?x] [?ox :prop/r "vocab.rdf/object"] [?ox :prop/b-id ?vx]
          [?oy :prop/a-id ?y] [?oy :prop/r "vocab.rdf/object"] [?oy :prop/b-id ?vy]]
        [(optional-part '?x "wiki.core/limitedTo" '?l)
         (optional-part '?y "wiki.core/limitedTo" '?l)
         (denied-part '?x '?dx)
         (denied-part '?y '?dy)]
        '[(or-join [?rel ?f]
            (and [?fr :prop/a-id ?rel] [?fr :prop/r "vocab.rdf/type"] [?fr :prop/b-id "term:vocab.owl/FunctionalProperty"]
                 [(str "functional") ?f])
            (and [?p :prop/b-id ?rel] [?p :prop/r "vocab.rdf/predicate"]
                 (not [?nf :prop/a-id ?rel] [?nf :prop/r "vocab.rdf/type"] [?nf :prop/b-id "term:vocab.owl/FunctionalProperty"])
                 [(str "many") ?f]))
          [(= ?vx ?vy) ?same]
          [(str ?same " " ?f " " ?dx " " ?dy) ?case]
          ;; the ways to clash
          (or-join [?case]
            [(str "false functional affirmed affirmed") ?case]
            [(str "true functional affirmed denied") ?case]
            [(str "true functional denied affirmed") ?case]
            [(str "true many affirmed denied") ?case]
            [(str "true many denied affirmed") ?case])]
        [(optional-part '?x "wiki.core/scope" '?scx)
         (optional-part '?y "wiki.core/scope" '?scy)])))

(def ^:private stated-in-clauses
  "The `:where` clauses that bind `?wx` and `?wy` to where `?x` and `?y` are stated."
  '[[?dxw :prop/a-id ?x] [?dxw :prop/r "wiki.core/statedIn"] [?dxw :prop/b-id ?wx]
    [?dyw :prop/a-id ?y] [?dyw :prop/r "wiki.core/statedIn"] [?dyw :prop/b-id ?wy]])

(def-view wiki-clashes "Rows [claim where claim where]: each pair of Claims that clash, once per pair — same subject, relation and context, same scope (or both without one) and same limitedTo (or both without one) — when either the relation is owl/FunctionalProperty, the objects differ and neither Claim is denied, or the object is the same and exactly one is denied (a `denied` counts only when its value is true). A Claim stated in several anchors gives one row per combination. :standing: a Claim or part corrected with :replaces is out, so it does not clash; the answer says under :not-in-force what was left out."
  {:standing true
   :query {:find ['?x '?wx '?y '?wy]
           :where (vec (concat clashing-pair-clauses '[[(= ?scx ?scy)]] stated-in-clauses))}})

(def-view wiki-scope-mixes "Rows [claim scope where claim scope where]: each pair of Claims that would clash (same subject, relation, context and limitedTo, and one of the two ways to clash) but talk about different scopes, once per pair — a scope said in one Claim and not in the other counts as different, the missing one reads \"unstated\". No pair appears in wiki-clashes too. A Claim stated in several anchors gives one row per combination. :standing: a Claim or part corrected with :replaces is out, so it does not mix; the answer says under :not-in-force what was left out."
  {:standing true
   :query {:find ['?x '?scx '?wx '?y '?scy '?wy]
           :where (vec (concat clashing-pair-clauses '[[(not= ?scx ?scy)]] stated-in-clauses))}})

(def-view wiki-anchors "Rows [thing anchor]: every anchor the wiki stands on, out of date or not. The out of date ones, as [thing anchor status] by kimun's own anchor calculation:
(vec (for [x (distinct (map first (:rows (view-data \"wiki-anchors\"))))
           s (:supports (certainty x))
           :when (not= :resolved (:status s))]
       [x (:ref s) (:status s)]))"
  {:query '[:find ?x ?anchor
           :where
           [?p :prop/r ?field]
           [(contains? #{"wiki.core/definedIn" "wiki.core/statedIn" "wiki.core/verifiedBy" "vocab.dcterms/source"} ?field)]
           [?p :prop/a-id ?x] [?p :prop/b-id ?anchor]
           [(clojure.string/starts-with? ?anchor "anchor:")]]})

(def-view wiki-uses-of "Rows [concept user]: the pages that use each Concept and the claims that name it."
  {:query '[:find ?concept ?user
           :where [?t :prop/r "vocab.rdf/type"] [?t :prop/a-id ?concept] [?t :prop/b-id "term:wiki.core/Concept"]
           (or-join [?concept ?user]
             (and [?p :prop/r "wiki.core/uses"] [?p :prop/a-id ?user] [?p :prop/b-id ?concept])
             (and [?p :prop/r ?part] [(contains? #{"vocab.rdf/subject" "vocab.rdf/object"} ?part)]
                  [?p :prop/a-id ?user] [?p :prop/b-id ?concept]))]})
