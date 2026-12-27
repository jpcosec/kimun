(ns wiki.docs
  "Markdown pages of a wiki: one projection per page class of `wiki.core` (Decision, Rule, Question,
   Guide). What a page says is read as observed, on the anchor of its file; its `id` names the thing the
   page is the located version of (`prov/specializationOf`). The package binds no path: the project says
   which files are of which class, with a relation `isa` of its own (the built-in `isa` would also type the
   file pattern itself): `(isa (files \"decisions/*.md\") wiki/Decision)`. What is declared about a page is
   said in `kimun/*.clj` on `(at \"path\")`, or on the thing its `id` names, and never copied to the page.
   The body under the title is prose of the page: no projection reads or writes it."
  {:iri "urn:kimun:pkg:wiki:docs:" :how :declared :by "kimun"}
  (:require [wiki.core :as wiki]
            [vocab.sh :as sh]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]))

;; The doc shapes give each projection its fields: they target no class, so they judge nothing; what a
;; page lacks or repeats is judged by the shapes of wiki/core.

;; ------------------------------------------------------------------ Decision

(sh/NodeShape wiki.docs/DecisionDocShape
  {sh/property [{sh/path prov/specializationOf sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/status sh/maxCount 1 sh/in [wiki/proposed wiki/current wiki/replaced]}
                {sh/path wiki/context sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path dcterms/isReplacedBy sh/maxCount 1 sh/class wiki/Page}
                {sh/path prov/wasAttributedTo sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path dcterms/date sh/maxCount 1}
                {sh/path dcterms/source sh/maxCount 1}
                {sh/path dcterms/title sh/maxCount 1}]})

(def decision-template
  (str "---\n"
       "id: ⸢optrev•id⸥\n"
       "status: ⸢optrev•status⸥\n"
       "context: ⸢optrev•context⸥\n"
       "replaced_by: ⸢optrev•replaced_by⸥\n"
       "decided_by: ⸢optrev•decided_by⸥\n"
       "date: ⸢optrev•date⸥\n"
       "source: ⸢optrev•source⸥\n"
       "---\n"
       "\n"
       "# ⸢optrev•title⸥\n"))

(def-projection DecisionDoc
  "A Markdown page read and written as a wiki/Decision."
  {:class wiki/Decision
   :shape wiki.docs/DecisionDocShape
   :template decision-template
   :fields {prov/specializationOf {:key "id" :placement :frontmatter}
            wiki/status {:key "status" :placement :frontmatter}
            wiki/context {:key "context" :placement :frontmatter}
            dcterms/isReplacedBy {:key "replaced_by" :placement :frontmatter}
            prov/wasAttributedTo {:key "decided_by" :placement :frontmatter}
            dcterms/date {:key "date" :placement :frontmatter}
            dcterms/source {:key "source" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}}})

;; ------------------------------------------------------------------ Rule

(sh/NodeShape wiki.docs/RuleDocShape
  {sh/property [{sh/path prov/specializationOf sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/status sh/maxCount 1 sh/in [wiki/proposed wiki/current wiki/replaced]}
                {sh/path wiki/context sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path dcterms/isReplacedBy sh/maxCount 1 sh/class wiki/Page}
                {sh/path wiki/enforcedBy sh/maxCount 1 sh/in [wiki/test wiki/lint wiki/review wiki/nothing]}
                {sh/path dcterms/title sh/maxCount 1}]})

(def rule-template
  (str "---\n"
       "id: ⸢optrev•id⸥\n"
       "status: ⸢optrev•status⸥\n"
       "context: ⸢optrev•context⸥\n"
       "replaced_by: ⸢optrev•replaced_by⸥\n"
       "enforced_by: ⸢optrev•enforced_by⸥\n"
       "---\n"
       "\n"
       "# ⸢optrev•title⸥\n"))

(def-projection RuleDoc
  "A Markdown page read and written as a wiki/Rule."
  {:class wiki/Rule
   :shape wiki.docs/RuleDocShape
   :template rule-template
   :fields {prov/specializationOf {:key "id" :placement :frontmatter}
            wiki/status {:key "status" :placement :frontmatter}
            wiki/context {:key "context" :placement :frontmatter}
            dcterms/isReplacedBy {:key "replaced_by" :placement :frontmatter}
            wiki/enforcedBy {:key "enforced_by" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}}})

;; ------------------------------------------------------------------ Question

(sh/NodeShape wiki.docs/QuestionDocShape
  {sh/property [{sh/path prov/specializationOf sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/status sh/maxCount 1 sh/in [wiki/open wiki/closed]}
                {sh/path wiki/context sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/decider sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/closedBy sh/maxCount 1 sh/class wiki/Decision}
                {sh/path dcterms/title sh/maxCount 1}]})

(def question-template
  (str "---\n"
       "id: ⸢optrev•id⸥\n"
       "status: ⸢optrev•status⸥\n"
       "context: ⸢optrev•context⸥\n"
       "decider: ⸢optrev•decider⸥\n"
       "closed_by: ⸢optrev•closed_by⸥\n"
       "---\n"
       "\n"
       "# ⸢optrev•title⸥\n"))

(def-projection QuestionDoc
  "A Markdown page read and written as a wiki/Question."
  {:class wiki/Question
   :shape wiki.docs/QuestionDocShape
   :template question-template
   :fields {prov/specializationOf {:key "id" :placement :frontmatter}
            wiki/status {:key "status" :placement :frontmatter}
            wiki/context {:key "context" :placement :frontmatter}
            wiki/decider {:key "decider" :placement :frontmatter}
            wiki/closedBy {:key "closed_by" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}}})

;; ------------------------------------------------------------------ Guide

(sh/NodeShape wiki.docs/GuideDocShape
  {sh/property [{sh/path prov/specializationOf sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path wiki/status sh/maxCount 1 sh/in [wiki/proposed wiki/current wiki/replaced]}
                {sh/path wiki/context sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path dcterms/isReplacedBy sh/maxCount 1 sh/class wiki/Page}
                {sh/path dcterms/title sh/maxCount 1}]})

(def guide-template
  (str "---\n"
       "id: ⸢optrev•id⸥\n"
       "status: ⸢optrev•status⸥\n"
       "context: ⸢optrev•context⸥\n"
       "replaced_by: ⸢optrev•replaced_by⸥\n"
       "---\n"
       "\n"
       "# ⸢optrev•title⸥\n"))

(def-projection GuideDoc
  "A Markdown page read and written as a wiki/Guide."
  {:class wiki/Guide
   :shape wiki.docs/GuideDocShape
   :template guide-template
   :fields {prov/specializationOf {:key "id" :placement :frontmatter}
            wiki/status {:key "status" :placement :frontmatter}
            wiki/context {:key "context" :placement :frontmatter}
            dcterms/isReplacedBy {:key "replaced_by" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}}})

;; ------------------------------------------------------------------ page against declaration

(def-view wiki-docs-clash "Rows [page field page-value declared-value declared-in]: where a page says one thing and a declaration, on the page or on the thing its id names, says another of the same field. Both propositions stay."
  {:query '[:find ?page ?field ?value ?other ?file
            :where
            [?p :proposition/how :observed] [?p :prop/a-id ?page] [?p :prop/r ?field] [?p :prop/b-id ?value]
            [(contains? #{"wiki.core/status" "wiki.core/context" "wiki.core/enforcedBy" "wiki.core/decider" "wiki.core/closedBy"
                          "vocab.dcterms/title" "vocab.dcterms/date" "vocab.dcterms/source" "vocab.dcterms/isReplacedBy"
                          "vocab.prov/wasAttributedTo"}
                        ?field)]
            (or-join [?page ?field ?other ?file]
              (and [?d :prop/a-id ?page] [?d :prop/r ?field] [?d :proposition/how :declared]
                   [?d :prop/b-id ?other] [?d :prop/at-file ?file])
              (and [?s :prop/r "vocab.prov/specializationOf"] [?s :proposition/how :observed]
                   [?s :prop/a-id ?page] [?s :prop/b-id ?thing]
                   [?d :prop/a-id ?thing] [?d :prop/r ?field] [?d :proposition/how :declared]
                   [?d :prop/b-id ?other] [?d :prop/at-file ?file]))
            [(not= ?value ?other)]
            ;; a page cited by its file and a declaration that names it by its id say the same
            (not-join [?value ?other]
              [?n :prop/r "vocab.prov/specializationOf"] [?n :prop/a-id ?value] [?n :prop/b-id ?other])]})

(def-view wiki-docs-dangling "Rows [page field text]: where a page cites another (replaced_by, closed_by) by an id that no page has, so the citation stayed as a text and links nothing."
  {:query '[:find ?page ?field ?text
            :where
            [?p :proposition/how :observed] [?p :prop/a-id ?page] [?p :prop/r ?field] [?p :prop/b-id ?text]
            [(contains? #{"wiki.core/closedBy" "vocab.dcterms/isReplacedBy"} ?field)]
            [(clojure.string/starts-with? ?text "lit:")]]})
