(ns sldb.docs
  "SLDB Ring 3 package: Markdown document projections (`WorkItemDoc`,
   `SpecTaskDoc`, `ReviewNoteDoc`), semantic graph summary projection, and
   synthetic corpus round-trip evaluator using `kimun.typed-document.core`
   under the uniform Ring 3 envelope `{:data :projection :lost :looked :empty-reason}`."
  (:require [clojure.string :as str]
            [kimun.typed-document.interface :as typed-document]
            [kimun.package-contract.interface :as contracts]))

(def work-item-template
  "Markdown template matching `WorkItemDoc`."
  (str "---\n"
       "id: ⸢rev•id⸥\n"
       "status: ⸢rev•status⸥\n"
       "tags: ⸢rev•tags⸥\n"
       "depends_on: ⸢rev•depends_on⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n\n"
       "## Summary\n\n"
       "⸢optrev•summary⸥\n"))

(def spec-task-template
  "Markdown template matching `SpecTaskDoc`."
  (str "---\n"
       "id: ⸢rev•id⸥\n"
       "status: ⸢rev•status⸥\n"
       "owner: ⸢rev•owner⸥\n"
       "tags: ⸢rev•tags⸥\n"
       "depends_on: ⸢rev•depends_on⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n\n"
       "## Goal\n\n"
       "⸢rev•goal⸥\n\n"
       "## Summary\n\n"
       "⸢optrev•summary⸥\n"))

(def review-note-template
  "Markdown template matching `ReviewNoteDoc`."
  (str "---\n"
       "id: ⸢rev•id⸥\n"
       "subject: ⸢rev•subject⸥\n"
       "verdict: ⸢rev•verdict⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n"))

(def projections-clj
  "Declarative Ring 3 `(def-projection ...)` and `(isa (files ...) ...)` source
   built on top of `sldb.onto`."
  (str "(ns sldb.docs.projections\n"
       "  \"Document projections binding SLDB markdown files to `sldb.onto` classes and SHACL shapes.\"\n"
       "  {:iri \"urn:kimun:pkg:sldb:docs:\" :how :declared :by \"sldb\"}\n"
       "  (:require [sldb.onto :as onto]\n"
       "            [vocab.dcterms :as dcterms]\n"
       "            [vocab.prov :as prov]))\n\n"
       "(def work-item-template\n" (pr-str work-item-template) ")\n\n"
       "(def spec-task-template\n" (pr-str spec-task-template) ")\n\n"
       "(def review-note-template\n" (pr-str review-note-template) ")\n\n"
       "(def-projection WorkItemDoc\n"
       "  \"Projection between `WorkItem` Markdown docs and `sldb.onto/WorkItemShape`.\"\n"
       "  {:class sldb.onto/WorkItem\n"
       "   :shape sldb.onto/WorkItemShape\n"
       "   :template work-item-template\n"
       "   :fields {dcterms/identifier {:key \"id\" :placement :frontmatter}\n"
       "            sldb.onto/status {:key \"status\" :placement :frontmatter}\n"
       "            sldb.onto/tags {:key \"tags\" :placement :frontmatter}\n"
       "            dcterms/requires {:key \"depends_on\" :placement :frontmatter}\n"
       "            dcterms/title {:key \"title\" :placement :title}\n"
       "            dcterms/abstract {:key \"summary\" :placement :section :title \"Summary\"}}})\n\n"
       "(def-projection SpecTaskDoc\n"
       "  \"Projection between `SpecTask` Markdown docs and `sldb.onto/SpecTaskShape`.\"\n"
       "  {:class sldb.onto/SpecTask\n"
       "   :shape sldb.onto/SpecTaskShape\n"
       "   :template spec-task-template\n"
       "   :fields {dcterms/identifier {:key \"id\" :placement :frontmatter}\n"
       "            sldb.onto/status {:key \"status\" :placement :frontmatter}\n"
       "            prov/wasAttributedTo {:key \"owner\" :placement :frontmatter}\n"
       "            sldb.onto/tags {:key \"tags\" :placement :frontmatter}\n"
       "            dcterms/requires {:key \"depends_on\" :placement :frontmatter}\n"
       "            dcterms/title {:key \"title\" :placement :title}\n"
       "            sldb.onto/goal {:key \"goal\" :placement :section :title \"Goal\"}\n"
       "            dcterms/abstract {:key \"summary\" :placement :section :title \"Summary\"}}})\n\n"
       "(def-projection ReviewNoteDoc\n"
       "  \"Projection between `ReviewNote` Markdown docs and `sldb.onto/ReviewNoteShape`.\"\n"
       "  {:class sldb.onto/ReviewNote\n"
       "   :shape sldb.onto/ReviewNoteShape\n"
       "   :template review-note-template\n"
       "   :fields {dcterms/identifier {:key \"id\" :placement :frontmatter}\n"
       "            dcterms/subject {:key \"subject\" :placement :frontmatter}\n"
       "            sldb.onto/verdict {:key \"verdict\" :placement :frontmatter}\n"
       "            dcterms/title {:key \"title\" :placement :title}}})\n\n"
       "(onto/isa (files \"docs/items/item-*.md\") sldb.onto/WorkItem)\n"
       "(onto/isa (files \"docs/items/task-*.md\") sldb.onto/SpecTask)\n"
       "(onto/isa (files \"docs/reviews/review-*.md\") sldb.onto/ReviewNote)\n"))

(def cataloged-losses
  "Set of known, cataloged round-trip loss keywords for SLDB documents and exports."
  #{:sldb-frontmatter-block
    :frontmatter-comments
    :extra-unmodeled-sections
    :yaml-or-section-normalization
    :whitespace-or-line-endings
    :provenance-ids})

(defn project-doc
  "Projects `fields-map` under named SLDB projection `proj-name` (`WorkItemDoc`,
   `SpecTaskDoc`, or `ReviewNoteDoc`) using the uniform Ring 3 envelope."
  [db {:keys [proj-name fields]}]
  (typed-document/project-document db (or proj-name "WorkItemDoc") fields))

(defn doc-descriptor
  "Returns a Ring 3 executable projection descriptor for `proj-name` over `sldb/onto`."
  [db proj-name]
  (-> (typed-document/ring3-descriptor db proj-name)
      (assoc :id (symbol "sldb" (str/lower-case (str proj-name)))
             :requires-ontologies ['sldb/onto])))

(defn project-semantic-summary
  "Projects SLDB domain propositions in `db` into a deterministic summary map
   wrapped in the uniform Ring 3 envelope `{:data :projection :lost :looked :empty-reason}`."
  [db _opts]
  (let [sldb-props (->> (:propositions db)
                        (filter #(or (str/starts-with? (str (:context %)) "sldb")
                                     (= "sldb.onto/WorkItem" (get-in % [:b :term]))
                                     (= "sldb.onto/SpecTask" (get-in % [:b :term]))
                                     (= "sldb.onto/ReviewNote" (get-in % [:b :term]))))
                        (map (fn [p] {:r (:r p) :a (:a p) :b (:b p)}))
                        (sort-by (comp pr-str (juxt :r :a :b)))
                        vec)
        lost [:provenance-ids :source-line-numbers]]
    (contracts/ring3-envelope
     {:data (when (seq sldb-props) {:triples sldb-props :count (count sldb-props)})
      :projection {:id 'sldb/semantic-export
                   :rules "sorted sldb.* & doc proposition projection"
                   :conserves :part
                   :check :roundtrip
                   :lost lost}
      :lost lost
      :looked {:propositions (count sldb-props)}
      :empty-reason (when (empty? sldb-props) "sin-proposiciones-sldb")})))

(def semantic-export-descriptor
  "Ring 3 executable descriptor for `sldb/semantic-export`."
  {:id 'sldb/semantic-export
   :requires-ontologies ['sldb/onto]
   :rules "sorted sldb.* & doc proposition projection"
   :keeps [:r :a :b]
   :project project-semantic-summary
   :read-back (fn [_db out _opts] (set (map (juxt :r :a :b) (get-in out [:data :triples]))))
   :check-roundtrip (fn [db out opts]
                      {:ok (= (:data out) (:data (project-semantic-summary db opts)))
                       :lost (:lost out)})})

(defn evaluate-corpus
  "Ingests all SLDB documents matched in `db`/`repo-paths`, audits round-trip
   losses against `cataloged-losses`, and returns `{:files :read :findings
   :ops :roundtrips :uncataloged-losses}`."
  [db repo-paths read-now]
  (let [ing (typed-document/ingest-project db repo-paths read-now {:roundtrip? true})
        rts (mapv :roundtrip (:docs ing))
        all-loss-keys (into #{} (mapcat :losses) rts)
        uncataloged (vec (sort (remove cataloged-losses all-loss-keys)))]
    (assoc ing
           :roundtrips rts
           :uncataloged-losses uncataloged)))
