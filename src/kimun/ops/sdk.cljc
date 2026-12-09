(ns kimun.ops.sdk
  "Ring 3 S-expression SDK injected into `kimun.lib.session.session`: exposes
   project files, declared/reading anchors, universal type checks, AST
   compaction, Kernel DB graph queries/analytics, generated previews/writers,
   block decomposition/recomposition authoring, and atomic declaration appends
   so Clojure, Python, JS, MCP, and HTTP clients can compose every Kimun
   capability via S-expressions."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [kimun.lib.analysis.ast-compact :as ast-compact]
            [kimun.lib.session.engine :as engine]
            [kimun.lib.session.session :as session]
            [kimun.lib.analysis.analysis :as analysis]
            [kimun.lib.analysis.search :as text-search]
            [kimun.lib.views.traversal :as traversal]
            [kimun.ops.author :as author]
            [kimun.kernel.ports.default :as host]
            [kimun.kernel.ports.git :as git]
            [kimun.kernel.ports.seen :as seen]
            [kimun.kernel.graph.db :as db]
            [kimun.lib.typing.members :as members-of]
            [kimun.lib.links.core :as links]
            [kimun.lib.links.recovery :as links-recovery]
            [kimun.kernel.action.hooks :as hooks]
            [kimun.kernel.action.contributions :as contributions]
            [kimun.kernel.ports.contributor :as contributor]
            [kimun.ops.contrib :as contrib]
            [clojure.tools.reader :as tools-reader]
            [clojure.tools.reader.reader-types :as reader-types]
            [kimun.kernel.ports.exec :as exec]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.base.ref :as ref]
            [kimun.lib.session.repl :as repl]
            [kimun.lib.declare.amend :as amend]
            [kimun.lib.declare.authoring :as authoring]
            [kimun.lib.declare.propagate :as propagate]
            [kimun.lib.views.graph :as graph-db]
            [kimun.lib.notation.notation :as notation]
            [kimun.lib.notation.spec-export :as spec-export]
            [kimun.kernel.support.support :as support]
            [kimun.lib.typing.typing :as typing]
            [kimun.lib.views.views :as views]
            [kimun.kernel.projection.write :as write-seen]
            [kimun.lib.declare.declare :as declare]
            [kimun.kernel.anchoring.declared :as declared-anchors]
            [kimun.lib.languages :as languages]
            [kimun.lib.declare.generate :as generate]
            [kimun.lib.declare.propositions :as props]
            [kimun.lib.declare.reading :as reading]
            [kimun.lib.declare.reading-cache :as reading-cache]
            [kimun.lib.models.extract :as extract]
            [kimun.lib.models.projection :as projection]
            [kimun.lib.notation.spec-read :as spec-read]
            [kimun.lib.rdf.engine :as rdf-engine]
            [kimun.lib.rdf.overlaps :as rdf-overlaps]
            [kimun.lib.rdf.process :as rdf-process]
            [kimun.lib.rdf.reason :as rdf-reason]
            [kimun.lib.rdf.shapes :as rdf-shapes]
            [kimun.lib.rdf.sparql :as rdf-sparql]
            [kimun.lib.rdf.turtle :as rdf]
            [kimun.lib.pkg.resolver :as pkg-resolver]
            [kimun.lib.scxml.machine :as scxml]
            [kimun.ops.pkg :as ops-pkg]))

(def sdk-catalog-entries
  "Structured catalog of S-expression SDK functions beyond core `repl/help-entries`."
  [{:name "sdk-catalog"
    :signature "(sdk-catalog)"
    :category "meta"
    :read-only true
    :doc "Return structured metadata for all Kernel REPL and SDK S-expression forms."
    :example "(sdk-catalog)"}
   {:name "list-files"
    :signature "(list-files) | (list-files pattern)"
    :category "files"
    :read-only true
    :doc "List project files relative to root (git-tracked + untracked), optionally filtered by glob pattern."
    :example "(list-files \"src/**/*.cljc\")"}
   {:name "read-file"
    :signature "(read-file path)"
    :category "files"
    :read-only true
    :doc "Safely read a project file as {:path :kind :content :line-count}."
    :example "(read-file \"README.md\")"}
   {:name "anchors"
    :signature "(anchors) | (anchors {:path p :since commit})"
    :category "anchors"
    :read-only true
    :doc "Resolve all declared and reader anchors against workspace files (optionally filtered by :path or diffed against :since). A row whose proposition another one :replaces (reanchor!) carries :replaced true."
    :example "(anchors {:path \"src/kimun/kernel/graph/db.cljc\"})"}
   {:name "check-types"
    :signature "(check-types)"
    :category "typing"
    :read-only true
    :doc "Validate all universal type bindings across Markdown docs, sections, spans, code defs, and docstrings."
    :example "(check-types)"}
   {:name "type-report"
    :signature "(type-report)"
    :category "types"
    :read-only true
    :doc "The universal types of the live session in one answer: {:types (registered types) :bindings (typed nodes) :validation (the check-types result)}."
    :example "(type-report)"}
   {:name "compact-ast"
    :signature "(compact-ast path) | (compact-ast path {:min-run n})"
    :category "ast"
    :read-only true
    :doc "Prune ungoverned body lines and collapse homogeneous runs for a project file."
    :example "(compact-ast \"src/kimun/kernel/graph/db.cljc\")"}
   {:name "infer-structure"
    :signature "(infer-structure path)"
    :category "ast"
    :read-only true
    :doc "Infer format, frontmatter keys, heading skeleton, and signature hash for path."
    :example "(infer-structure \"README.md\")"}
   {:name "cluster-structures"
    :signature "(cluster-structures pattern)"
    :category "ast"
    :read-only true
    :doc "Cluster files matching glob pattern by inferred structural signature hash."
    :example "(cluster-structures \"docs/**/*.md\")"}
   {:name "preview"
    :signature "(preview) | (preview paths)"
    :category "generate"
    :read-only true
    :doc "Render (generated ...) recipes in memory without touching disk."
    :example "(preview)"}
   {:name "graph-data"
    :signature "(graph-data) | (graph-data {:relation r :kind k :limit n})"
    :category "graph"
    :read-only true
    :doc "Project the live Kernel DB onto graph {:nodes :edges :stats} for visualization and analytics."
    :example "(graph-data {:limit 100})"}
   {:name "graph-cycles"
    :signature "(graph-cycles) | (graph-cycles {:relation r :limit n})"
    :category "graph"
    :read-only true
    :doc "Detect simple directed cycles in the Kernel DB graph."
    :example "(graph-cycles)"}
   {:name "graph-neighborhood"
    :signature "(graph-neighborhood id) | (graph-neighborhood id {:depth n :direction \"both\"})"
    :category "graph"
    :read-only true
    :doc "Return reachable node IDs around id within depth hops."
    :example "(graph-neighborhood \"term:KernelDocstring\" {:depth 2})"}
   {:name "graph-central"
    :signature "(graph-central) | (graph-central {:metric \"pagerank\" :limit n})"
    :category "graph"
    :read-only true
    :doc "Rank central nodes in the Kernel DB graph using pagerank, degree, in_degree, out_degree, or betweenness."
    :example "(graph-central {:metric \"degree\" :limit 10})"}
   ;; ---- graph analysis, text links and concept members (como-funciona.md §4 points 11-12)
   {:name "members-under"
    :signature "(members-under concept)"
    :category "graph"
    :read-only true
    :doc "The members of a concept or class and of every concept under it, sorted: the A of each isa/rdf:type proposition whose B falls under the concept by the dotted hierarchy, rdfs:subClassOf, skos:broader/narrower (transitively) or skos:exactMatch (kimun.lib.typing.members)."
    :example "(members-under \"UI.view\")"}
   {:name "graph-path"
    :signature "(graph-path from to) | (graph-path from to {:directed true :relations [r]})"
    :category "graph"
    :read-only true
    :doc "Shortest path [from ... to] between two node ids of the Kernel DB graph, or nil (sldb graph_path). Undirected unless :directed; walks the authored relations unless :relations (or :relation) names others, \"*\" for all."
    :example "(graph-path \"term:A\" \"term:B\")"}
   {:name "graph-order"
    :signature "(graph-order) | (graph-order {:relations [r]})"
    :category "graph"
    :read-only true
    :doc "Dependency layers of the Kernel DB graph (sldb graph_order): first the nodes pointing at nothing, then those pointing only at earlier layers. Fails with graph/cycle when the relations walked are not acyclic."
    :example "(graph-order {:relation \"requires-ns\"})"}
   {:name "graph-components"
    :signature "(graph-components) | (graph-components {:relations [r] :node-types [t]})"
    :category "graph"
    :read-only true
    :doc "Weakly connected components (largest first) and isolated nodes of the Kernel DB graph (sldb graph_components): {:components [[id ...] ...] :isolated [id ...]}."
    :example "(graph-components)"}
   {:name "graph-similar"
    :signature "(graph-similar id) | (graph-similar id {:relations [r] :limit n :node-types [t]})"
    :category "graph"
    :read-only true
    :doc "Nodes that share targets with id along the relations walked (default the authored ones), as [[id shared-count] ...], most shared first (sldb graph_similar)."
    :example "(graph-similar \"term:A\" {:relation \"isa\"})"}
   {:name "links-recover"
    :signature "(links-recover path) | (links-recover path {:depth n})"
    :category "links"
    :read-only true
    :doc "The [[links]], ![[transclusions]] and [pred:: [[links]]] of a project Markdown file, each resolved or not (sldb documents_links_resolve / docs recover): {:root :path :links [{:target :kind :resolved :path :source :predicate :reason}] :unresolved [target ...]}. A target resolves to the project file whose name without extension it is, else to the path next to the document, else to the path from the root; a #Section suffix is ignored for resolving. With :depth > 1 resolved targets are followed."
    :example "(links-recover \"README.md\")"}
   {:name "links-lint"
    :signature "(links-lint) | (links-lint pattern)"
    :category "links"
    :read-only true
    :doc "Broken [[links]] across the project Markdown files matching pattern (default **/*.md) (sldb links_lint): {:count n :problems [{:doc :kind \"links/unresolved\" :target :reason :predicate}]}; :reason is missing or ambiguous."
    :example "(links-lint \"docs/**/*.md\")"}
   {:name "sections-find"
    :signature "(sections-find query) | (sections-find query {:limit n :path-prefix p})"
    :category "search"
    :read-only true
    :doc "Find Markdown sections matching query by phrase and normalized heading tokens across the project."
    :example "(sections-find \"Goal\")"}
   {:name "text-search"
    :signature "(text-search query) | (text-search query {:case-sensitive? bool :regex? bool :path-prefix p :limit n})"
    :category "search"
    :read-only true
    :doc "Deterministic line-level text or regex search across workspace files."
    :example "(text-search \"compact-dir!\")"}
   {:name "corpus-rank"
    :signature "(corpus-rank query) | (corpus-rank query {:limit n :path-prefix p :graph-boost x})"
    :category "search"
    :read-only true
    :doc "Rank project documents by Okapi BM25 combined with neighbor score propagation along Kernel DB graph edges."
    :example "(corpus-rank \"datalevin compact\" {:limit 10})"}
   ;; ---- end graph analysis, text links and concept members
   {:name "decompose-doc"
    :signature "(decompose-doc path)"
    :category "authoring"
    :read-only true
    :doc "Decompose a Markdown, Clojure, or text file into ordered blocks with Kimun locators, AST outline, anchors, and types. The anchors are measured as certainty measures them: resolved now and compared with the commit of stores seen (else HEAD) in a git repository; a re-anchored row that differs from that commit carries :pending true."
    :example "(decompose-doc \"README.md\")"}
   {:name "recompose-doc"
    :signature "(recompose-doc kind blocks)"
    :category "authoring"
    :read-only true
    :doc "Recompose edited block maps back into canonical file text."
    :example "(recompose-doc \"markdown\" [{:content \"# Hola\"} {:content \"Texto.\"}])"}
   {:name "write-file!"
    :signature "(write-file! path content) | (write-file! path content {:expected-hash h :base seen-text})"
    :category "authoring"
    :read-only false
    :doc "Atomically write content to a project-confined path (blocked in --read-only mode). With :expected-hash (the :content-hash of decompose-doc) and the file changed on disk: with :base (the :content that was read) the edit is merged by lines over the current file, keeping changes made elsewhere, and fails with authoring/conflict (data :conflicts, each {:base-from :base-to :ours :theirs}) without writing when both touched the same lines; without :base it fails with authoring/conflict without writing. A kimun/**/*.clj path is checked first: if the project's declarations would no longer read with the new content, the declare/* error propagates and nothing is written. Returns {:path :kind :bytes :line-count :merged :written true :document} (:merged true when a merge was written), :document being the decompose-doc of the written file (its :content-hash chains a second write)."
    :example "(write-file! \"notes/demo.md\" \"# Demo\\n\")"}
   {:name "save-blocks!"
    :signature "(save-blocks! path blocks) | (save-blocks! path blocks {:expected-hash h :base seen-text})"
    :category "authoring"
    :read-only false
    :doc "Recompose and atomically save edited blocks to path, reloading Kernel DB if under kimun/. With :expected-hash and :base it merges or fails as write-file! does. A kimun/**/*.clj path is checked first: if the project's declarations would no longer read with the new content, the declare/* error propagates and nothing is written. Returns {:path :kind :bytes :line-count :merged :written true :document} (:merged true when a merge was written), :document being the decompose-doc of the written file (its :content-hash chains a second write)."
    :example "(save-blocks! \"notes/demo.md\" [{:content \"# Demo\"}])"}
   {:name "save-many!"
    :signature "(save-many! entries) | (save-many! entries {:actor actor})"
    :category "authoring"
    :read-only false
    :doc "Atomically save multiple [{:path p :content s}] or [{:path p :blocks b}] entries in one batch, running :before-write hooks on every file before writing and applying a single incremental reload."
    :example "(save-many! [{:path \"notes/a.md\" :content \"# A\\n\"} {:path \"notes/b.md\" :content \"# B\\n\"}])"}
   {:name "declare-add!"
    :signature "(declare-add! to-file form) | (declare-add! to-file form {:context ns-name :expected-hash h :by author :reason why})"
    :category "authoring"
    :read-only false
    :doc "Validate and atomically append a Clojure declaration form under kimun/*.clj, then reload the session; a missing to-file is created with an (ns ...) named after its path. With :expected-hash and to-file changed on disk, the form is appended to the file as it is now (other changes are kept) and the answer has :merged true; if the current file no longer reads, the declare/* error propagates and nothing is written. With :by (a non-blank string, the author) the form is written as ^{:by author :at <ISO instant now>} form, so its propositions are :how :declared :by author; with :reason (and :replaces, a proposition id) too, non-blank strings, the metadata also carries them, and so do its propositions as read; without :by no metadata is written. Returns :content-hash, the hash of to-file afterwards, to chain a second write."
    :example "(declare-add! \"kimun/types.clj\" '(type-of (at \"README.md\") Doc))"
    }
   {:name "generate!"
    :signature "(generate!) | (generate! {:check true})"
    :category "generate"
    :read-only false
    :doc "Run (generated ...) writers (or check diffs when {:check true})."
    :example "(generate! {:check true})"}
   {:name "ref"
    :signature "(ref s) | (ref m)"
    :category "refs"
    :read-only true
    :doc "Parse a canonical reference string (term, at:, doc:, files:, generated:, prop:, rel:, view:) into {:kind ...}, or render such a map back to its string."
    :example "(ref \"at:src/kimun/kernel/graph/db.cljc#[{:ns \\\"kimun.kernel.graph.db\\\"}]\")"}
   {:name "resolve-ref"
    :signature "(resolve-ref s)"
    :category "refs"
    :read-only true
    :doc "Resolve a reference against the live session: {:ref :kind :label :origin :exists :types :views} plus :status (:resolved|:changed|:missing) for anchors and :doc for a declared view; fails with ref/unknown when it names nothing."
    :example "(resolve-ref \"RingZeroNamespace\")"}
   {:name "view-data"
    :signature "(view-data spec) | (view-data name)"
    :category "views"
    :read-only true
    :doc "Subgraph of a view: spec {:focus ref :depth n :direction :out|:in|:both}, {:query datalog} or {:hierarchy prefix}, with optional :relations, :types and :limit (default 200); or the name of a (def-view ...). Returns {:spec :nodes :edges :groups :truncated} (+ :rows for a query); each node has its :parent in the dotted hierarchy and each edge its :relation-ancestors."
    :example "(view-data {:focus \"RingZeroNamespace\" :depth 1})"}
   {:name "views"
    :signature "(views)"
    :category "views"
    :read-only true
    :doc "List the views declared with (def-view name \"doc\" spec) in kimun/*.clj: [{:name :doc :spec :context :at}]."
    :example "(views)"}
   {:name "notations"
    :signature "(notations)"
    :category "views"
    :read-only true
    :doc "List the notations a view can be drawn with: the ten builtin (spec2viz's eight, mindmap, hierarchy) and kimun/notations/*.edn of the project, which replace a builtin of the same id: [{:id :title :diagram_type :level :layout :origin}]."
    :example "(notations)"}
   {:name "render-view"
    :signature "(render-view spec-or-name) | (render-view spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Draw a view with a notation (spec2viz notation contract §11): {:spec :title :diagram_type :notation :palette :level :layout :nodes :links :fragments :skipped :legend}. The view is a spec map or the name of a (def-view ...); the notation defaults to hierarchy for a :hierarchy spec and component otherwise. Fails with notation/unknown, notation/invalid or notation/no-glyph."
    :example "(render-view {:hierarchy \"UI\"} \"hierarchy\")"}
   {:name "export-spec"
    :signature "(export-spec spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "The specIR spec YAML (a string) of a view drawn with a notation: statechart -> state, uml-class -> class, component -> component, activity -> activity. id is the declared view name sanitized to [a-z0-9-] (else kimun-view), title its doc (else the focus label, else the id), version \"1\"; validate it with `sldb notations validate FILE`. Fails with notation/unknown, export/unsupported (a notation without a spec type) or export/empty."
    :example "(export-spec {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "export-check"
    :signature "(export-check spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Export a view drawn with a notation (as export-spec) and check it by reading the YAML back: {:yaml :projection {:rules :conserves :check :roundtrip :lost {:nodes [view ids not in the spec] :edges [[source relation target] of the view not in the spec]}}}. Nodes match by their spec id, relations by relation_type from source to target. Fails as export-spec."
    :example "(export-check {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "export-rdf"
    :signature "(export-rdf) | (export-rdf {:format :turtle|:trig :contexts [ctx ...]})"
    :category "semantic"
    :read-only true
    :doc "Compile the session to Turtle (default) or TriG with the public, deterministic rules of kimun.lib.rdf.turtle/rules (same bytes for the same session): each proposition (R A B) a triple in the named graph urn:kimun:context:<context>; type-of rdf:type; relation rdf:Property with rdfs:comment; its provenance by reification in urn:kimun:context:kimun.provenance (kimun:how, prov:wasAttributedTo the author, prov:wasGeneratedBy a reading when :observed, prov:wasRevisionOf for :replaces); typed literals as XSD; each anchor (at path locator) of a part of a file an oa:SpecificResource with oa:hasSource its file and, when it resolves now, an oa:TextQuoteSelector (oa:exact, the full text of its lines) and an oa:FragmentSelector (rdf:value line=s,e, RFC 5147). :contexts keeps only those contexts. What has no rule is listed in :lost as {:what :id :reason}; Turtle joins the graphs and says so in :lost. Returns {:format :text :triples :lost}."
    :example "(export-rdf {:format :trig})"}
   {:name "export-rdf-check"
    :signature "(export-rdf-check) | (export-rdf-check {:format :turtle|:trig :contexts [ctx ...]})"
    :category "semantic"
    :read-only true
    :doc "Compile the session as export-rdf and as plain N-Quads (kimun.lib.rdf.turtle/compile-nquads), read both in the semantic adapter (rdflib) and compare them graph by graph by isomorphism. Returns {:isomorphic bool :triples n :only-turtle [N-Quads lines only in the Turtle/TriG] :only-reference [lines only in the N-Quads] :lost}. Fails with semantic/unavailable (run `bb semantic-env`), semantic/timeout, semantic/process-died or semantic/parse-error."
    :example "(export-rdf-check {:format :trig})"}
   {:name "semantic-health"
    :signature "(semantic-health)"
    :category "semantic"
    :read-only true
    :doc "Start (or reuse) the long-lived semantic adapter (adapters/semantic/, python -m kimun_semantic over stdio) and return its health: {:python :rdflib :owlrl :pyshacl :pyoxigraph :pid}. Fails with semantic/unavailable when its interpreter ($KIMUN_SEMANTIC_PYTHON, else adapters/semantic/.venv/bin/python) is missing."
    :example "(semantic-health)"}
   {:name "sparql"
    :signature "(sparql query) | (sparql query {:contexts #{...} :limit 1000})"
    :category "semantic"
    :read-only true
    :doc "Run a read-only SPARQL query (SELECT, ASK, CONSTRUCT, DESCRIBE) via pyoxigraph over the deterministic TriG projection of the live session. Returns {:form :vars/:rows/:boolean/:triples :looked {:projected-at :contexts :triples :engine :lost}} (+ :truncated true when SELECT rows exceed :limit, default 1000). Rejects updates with sparql/read-only and syntax errors with sparql/query-error."
    :example "(sparql \"SELECT ?a ?b WHERE { ?a ?r ?b } LIMIT 5\")"}
   {:name "vocab-overlaps"
    :signature "(vocab-overlaps) | (vocab-overlaps {:prefixes [...]})"
    :category "semantic"
    :read-only true
    :doc "Measure local-name and English-label overlaps across compiled vocab.* contexts (or those named in :prefixes), returning [{:key :terms [{:ref :kind :label}] :asserted [...]}] sorted by :key."
    :example "(vocab-overlaps {:prefixes [\"dc\" \"dcterms\"]})"}
   {:name "pkg-check"
    :signature "(pkg-check) | (pkg-check {:ring N})"
    :category "packages"
    :read-only true
    :doc "Discover, validate, and topologically resolve bundled (`resources/kimun/vocab/packages`), project (`kimun/packages`), and locked (`kimun.lock.edn`) packages strictly by ring (1 -> 2 -> 3 -> 4), checking ring monotonicity, allowed capabilities, quarantine rules, cycles outside Ring 1, and entry SHA-256 hashes. Optional `:ring` filters the returned `:packages` and `:order`."
    :example "(pkg-check)"}
   {:name "reason"
    :signature "(reason) | (reason {:profile :rdfs|:owlrl})"
    :category "semantic"
    :read-only false
    :doc "Export the live session without prior owlrl assertions to TriG, run owlrl (profile :owlrl default or :rdfs) through the semantic adapter, retract prior owlrl assertions, and assert the inferred propositions as :calculated :by \"owlrl <version>\" in context kimun.reasoned (skipping any proposition marked with correct!)."
    :example "(reason)"}
   {:name "correct!"
    :signature "(correct! prop-id reason) | (correct! prop-id reason {:by author :to file})"
    :category "semantic"
    :read-only false
    :doc "Mark a :calculated proposition prop-id as corrected in kimun/corrections.clj via (correction prop:<id> reason) so subsequent (reason) runs exclude it. Fails with action/no-reason, action/unknown-proposal, or action/not-calculated."
    :example "(correct! (:id p) \"false positive\")"}
   {:name "validate-shapes"
    :signature "(validate-shapes) | (validate-shapes shape-name)"
    :category "semantic"
    :read-only true
    :doc "Validate the live session's def-type and direct sh:NodeShape constraints against resolved anchors and targets using pySHACL via the semantic adapter, returning {:engine :conforms :results [{:type \"sh:ValidationResult\" :focus :path :value :severity :source-shape :constraint :message}]}."
    :example "(validate-shapes)"}
   {:name "certainty"
    :signature "(certainty) | (certainty ref)"
    :category "support"
    :read-only true
    :doc "How firmly each node stands on its anchors, calculated now and never stored (principle 7). The supports of a node are the at: anchors joined to it by a proposition in either direction, each :missing when it is not found now, else :changed or :resolved against the stored fingerprint: the commit of stores seen (.kimun/seen.edn), else HEAD (no comparison outside a git repository). A re-anchored support found now but different from that commit is :pending (mark it seen with stores seen, or commit). Without arguments {ref -> :firm|:moved|:loose} for every node with supports (:firm all resolved, :moved some resolved and some not, :loose none resolved); a node without supports is absent. With ref {:ref :state :supports [{:ref :status :pending?}]} plus :pending true when it is not firm only because of pending supports, or nil when it has no supports."
    :example "(certainty \"Decision\")"}
   {:name "consequences"
    :signature "(consequences) | (consequences ref)"
    :category "support"
    :read-only true
    :doc "Where a change goes: from every node whose certainty is not :firm, the nodes with a path from it over the propositions that are not anchor relations (both directions, breadth first, no repeats): [{:from ref :state :reaches [refs]}]. With ref, only from that node (empty when it is firm or has no supports)."
    :example "(consequences)"}
   {:name "reanchor!"
    :signature "(reanchor! {:node ref :at \"at:...\" :reason s :to file :old \"at:...\" :by author})"
    :category "support"
    :read-only false
    :doc "Review a node: declare (as declare-add!) a new proposition joining it to the new anchor :at with the relation of its old anchor relation (the first standing proposition, by :id, joining the node to an anchor, or to the anchor :old when given; same side), written as ^{:by author :at <now> :reason s :replaces <old id>} form. The old declaration stays written; a proposition another one :replaces no longer supports anything, so certainty counts the new anchor instead. :to defaults to the file that declares the old proposition; :by to KIMUN_AUTHOR, git user.name or \"kimun-sdk\". Fails with support/no-reason (missing or blank :reason), support/bad-anchor, support/no-anchor (the node has no anchor relation), support/bad-node or support/unsupported-node. Returns the declare-add! answer plus :replaces (the id of the old proposition)."
    :example "(reanchor! {:node \"Decision\" :at \"at:docs/a.md#[[\\\"Doc\\\"] {:type :paragraph :n 1}]\" :reason \"the paragraph moved\"})"}
   {:name "hooks"
    :signature "(hooks)"
    :category "action"
    :read-only true
    :doc "List the hooks declared with (def-hook name \"doc\" {:on #{:manual :before-write :anchor-changed :contribution} :when datalog :effect :calculate|:observe|:propose|:reject|:decide :scope :calculate|:write-inside :run (fn [ctx] ...)}) in kimun/*.clj: [{:name :doc :on :when :effect :scope :by :context :at}] sorted by name (:by nil is «sin autor»). A :when that declares :in $ ?subject receives the subject of the event. :observe, :propose and :decide hooks must have :scope :calculate (else action/out-of-scope). A :decide hook is the contribution policy (see contribute!): its :on is #{:contribution}, and at most one is declared."
    :example "(hooks)"}
   {:name "run-hook"
    :signature "(run-hook name) | (run-hook name subject)"
    :category "action"
    :read-only false
    :doc "Fire a hook by hand (its :on must contain :manual). With a :when that answers nothing it does not run: {:status :skipped :reason :condition-false}. Its code gets {:event :manual :subject :db-summary}. A :calculate hook answers {:status :calculated :propositions [...]}: those propositions are added to the live session only (never to kimun/*.clj; reload! drops them) with :how :calculated and :by \"hook <name> (declared by <author>)\"; adding is blocked in --read-only mode. A :reject hook answers {:status :rejected :reason s} or {:status :passed}. Fails with action/unknown-hook, action/not-triggered, action/bad-result, action/out-of-scope or action/failed. A :before-write hook runs on every write (write-file!, save-blocks!, declare-add!, generate!) after the declarations check, in name order, its code getting {:event :before-write :subject path :text final-text :db-summary}: if one rejects, the write fails with action/rejected (data :hook :reason :subject) and the file is left as it was; what a :calculate one calculates is added to the session after the write."
    :example "(run-hook \"cuenta-explica\" \"guide.md\")"}
   {:name "react"
    :signature "(react)"
    :category "action"
    :read-only false
    :doc "Compute certainty exactly as (certainty) does, then run the :anchor-changed hooks once per node whose state is :moved or :loose (nodes by reference, hooks by name), the node as the subject; their code gets {:event :anchor-changed :subject ref :certainty state :db-summary}. Returns {:certainty {ref state} :hooks [run-hook answers, each with :subject and :certainty]}. What they calculate (:calculated), observe (:observed) or propose (:proposed) is added to the live session only, blocked in --read-only mode. (certainty) and every query never fire a hook. An :observe hook answers {:observed [{:r :a :value}]}: a value that is (at ...) is the endpoint and carries :fingerprint, the hash anchoring gives of that part now (action/bad-result when it does not resolve). A :propose hook answers {:propositions [[r a b] ...] :why s}: proposals with :id, :how :proposed, :by the hook and :why, also appended as :proposed events (:author-kind :hook) to kimun/contributions.edn unless that hook's proposal is already pending."
    :example "(react)"}
   {:name "proposals"
    :signature "(proposals)"
    :category "action"
    :read-only true
    :doc "The pending proposals, read from the contribution log kimun/contributions.edn (they survive reload!): [{:id :r :a :b :context :by :why :probability :author-kind}] in the order they were first proposed, :author-kind :hook (a :propose hook of react or run-hook) or :model (contribute!), :probability only when the author gave one. A proposal is pending while no :accepted, :dismissed or :replaced event of its :id follows its :proposed one; proposed twice, it keeps its first author. An unreadable log is action/bad-log with the :line."
    :example "(proposals)"}
   {:name "accept-proposal"
    :signature "(accept-proposal id) | (accept-proposal id {:to file :by author})"
    :category "action"
    :read-only false
    :doc "Declare a pending proposal: declare-add! of its (r a b) into :to (default: the kimun/*.clj file of the hook that proposed it, or of the proposal's context, kimun/contributions.clj for a model's), written as ^{:by author :at <now> :reason \"accepted proposal <id>\"} form, through the before-write hooks; the target's ns gets (:require [ctx]) when the relation lives in another context. :by defaults to KIMUN_AUTHOR, git user.name or \"kimun-sdk\". Appends the event :accepted to kimun/contributions.edn and adds (action/accepted prop:<id> author) to the session; what lived only in the session survives the reload. Fails with action/unknown-proposal or the declare-add! errors. Returns the declare-add! answer plus :accepted and :by."
    :example "(accept-proposal (:id (first (proposals))))"}
   {:name "dismiss-proposal"
    :signature "(dismiss-proposal id reason) | (dismiss-proposal id reason {:by author})"
    :category "action"
    :read-only false
    :doc "Dismiss a pending proposal without deleting it: appends the event :dismissed (with the reason and the author, as accept-proposal) to kimun/contributions.edn and adds (action/dismissed prop:<id> reason) to the live session. Fails with action/unknown-proposal or action/no-reason. Returns {:dismissed id :by :reason}."
    :example "(dismiss-proposal (:id (first (proposals))) \"no aplica\")"}
   {:name "replace-proposal"
    :signature "(replace-proposal id {:r :a :b} reason) | (replace-proposal id {:r :a :b} reason {:by author :to file})"
    :category "action"
    :read-only false
    :doc "A person corrects a pending proposal: declares the corrected (r a b) (r a declared relation) as accept-proposal would, written as ^{:by author :at <now> :reason reason} form, and appends the event :replaced with :replacement, the id of the new proposition. Fails with action/unknown-proposal, action/no-reason, action/bad-result (undeclared relation), action/bad-contribution or the declare-add! errors. Returns the declare-add! answer plus :replaced, :replacement and :by."
    :example "(replace-proposal (:id (first (proposals))) {:r \"revisar\" :a 'Decision :b \"el resumen\"} \"era el resumen\")"}
   {:name "contribute!"
    :signature "(contribute! {:r :a :b :by \"<model> <version>\" :why s :probability p}) | (contribute! contribution {:to file})"
    :category "action"
    :read-only false
    :doc "A model's contribution enters through the policy: the one hook declared with {:on #{:contribution} :effect :decide :scope :calculate :run (fn [ctx] {:decision :accept|:propose|:discard :reason s})} gets {:event :contribution :subject contribution :db-summary} (its :when, Datalog, may take the contribution as ?subject). No policy, or a :when that answers nothing or fails: :propose. :accept declares (r a b) into :to (default kimun/contributions.clj) as ^{:by <model> :at <now> :reason why :probability p} form, through the before-write hooks; :propose leaves it pending; :discard keeps it out of the graph. Every decision is an event of kimun/contributions.edn (:auto-accepted, :proposed, :auto-discarded) with :decided-by \"hook <name> (declared by <author>)\". :by is \"<model> <version>\" (a space), :why non-blank, :probability optional in [0, 1]; else action/bad-contribution with :field; a relation that is not declared is action/bad-result; two :decide hooks are action/ambiguous-policy when the session loads. Returns {:id :decision :reason :decided-by}."
    :example "(contribute! {:r \"revisar\" :a 'Decision :b \"el texto\" :by \"jev 0.3\" :why \"su ancla cambio\" :probability 0.72})"}
   {:name "contribution-log"
    :signature "(contribution-log) | (contribution-log {:by \"<model> <version>\"})"
    :category "action"
    :read-only true
    :doc "The events of kimun/contributions.edn in order, the learning data: [{:event :proposed|:auto-accepted|:auto-discarded|:accepted|:dismissed|:replaced :id :r :a :b :context :by :why :probability :author-kind :at :decided-by :reason :replacement}] without nil keys. With :by, the events of that author plus the decisions of a person about what it proposed."
    :example "(contribution-log {:by \"jev 0.3\"})"}
   {:name "ask-contributor!"
    :signature "(ask-contributor! name {:task :choice|:noul|:score :question s :options [...] :state {...}})"
    :category "action"
    :read-only false
    :doc "Ask the contributor registered under name (a kimun.kernel.ports.contributor/Contributor; today only the fixed kimun.ops.contrib/stub-contributor, no real model) and pass each contribution it answers through contribute!. Returns the contribute! answers in order. Fails with action/unknown-contributor, action/bad-request or action/bad-contributor."
    :example "(ask-contributor! \"stub\" {:task :noul :question \"¿revisar Decision?\"})"}
   {:name "reload!"
    :signature "(reload!)"
    :category "meta"
    :read-only false
    :doc "Reload all kimun/*.clj declarations and (reading ...) assertions from disk into the live session."
    :example "(reload!)"}
   {:name "projection-rules"
    :signature "(projection-rules name)"
    :category "models"
    :read-only true
    :doc "Inspect the fields, SHACL facets, target class, and template rules derived from `(def-projection name ...)`."
    :example "(projection-rules \"TaskDoc\")"}
   {:name "projection-report"
    :signature "(projection-report) | (projection-report name)"
    :category "models"
    :read-only true
    :doc "Report ingested projection files, unreadable documents, SHACL shape violations, and round-trip loss summaries."
    :example "(projection-report)"}
   {:name "write-projection!"
    :signature "(write-projection! path fields) | (write-projection! path fields {:expected-hash h :base text :projection name})"
    :category "models"
    :read-only false
    :doc "Validate, merge with existing document fields, render deterministically, check :before-write hooks and optimistic lock/3-way merge, write `path`, and reload the live session."
    :example "(write-projection! \"notes/a.md\" {:status \"active\"})"}
   {:name "pkg-new!"
    :signature "(pkg-new! {:ring <1|2|3|4> :id pkg/name})"
    :category "packages"
    :read-only false
    :doc "Generate a per-ring package skeleton (pkg.edn, starter source, contract tests) under kimun/packages/ and verify with pkg-check."
    :example "(pkg-new! {:ring 3 :id 'demo/views})"}
   {:name "author-structural-edit!"
    :signature "(author-structural-edit! rel-path op opts)"
    :category "authoring"
    :read-only false
    :doc "Apply a structural block operation (:move, :wrap, :unwrap, :extract) on `rel-path` respecting `:expected-hash` / `:base`, before-write hooks, and atomic save."
    :example "(author-structural-edit! \"docs/a.md\" :move {:from-idx 1 :to-idx 0 :expected-hash h})"}
   {:name "propagation-plan"
    :signature "(propagation-plan edited-path) | (propagation-plan edited-path before-rows)"
    :category "support"
    :read-only true
    :doc "Compute anchor degradations, Sostén downstream consequences, and non-destructive `:correction-proposal` entries after editing `edited-path`."
    :example "(propagation-plan \"docs/spec.md\")"}
   {:name "reversibility"
    :signature "(reversibility preview-entry)"
    :category "generate"
    :read-only true
    :doc "Check whether a `(preview)` entry satisfies the reversible-projection subset (all blocks carrying distinct `:resolved` `:origin` refs and `:lost = 0`)."
    :example "(reversibility (first (preview)))"}
   {:name "writeback-plan"
    :signature "(writeback-plan preview-entry edited-blocks)"
    :category "generate"
    :read-only true
    :doc "Purely map edited blocks of a reversible `preview` entry back to source line patches, or return `{:ok? false :uninvertible [...]}` without touching disk."
    :example "(writeback-plan (first (preview)) [{:id \"b-0\" :text \"updated\"}])"}
   {:name "diagram-amend-form"
    :signature "(diagram-amend-form prop action args)"
    :category "views"
    :read-only true
    :doc "Build an append-only declarative amendment (`:retract`, `:redirect`, `:retype`, `:rename`) with `:replaces`/`:retracts` and `:reason` without rewriting history."
    :example "(diagram-amend-form prop :retype {:relation \"refines\" :reason \"more specific\"})"}])

(def contributions-file
  "The contribution log of a project: proposals and every decision about them, in
   order (`kimun.kernel.action.contributions`); versioned with the project."
  "kimun/contributions.edn")

(def default-contributions-target
  "Where an accepted model contribution is declared unless `:to` says otherwise."
  "kimun/contributions.clj")

(def default-corrections-target
  "Where `correct!` writes `(correction prop:<id> ...)` unless `:to` says otherwise."
  "kimun/corrections.clj")

(defn session-executor
  "The `kimun.kernel.ports.exec/Executor` of `session`: runs a hook's `:run`
   function, evaluated by the session's isolated sci when its `def-hook` was
   read (`kimun.lib.session.session/hook-fn`), on the ctx it is given (binding
   `*shape-violations-fn*` when supplied). Raises `:action/no-code` when the
   session holds no code for the hook."
  ([session] (session-executor session nil))
  ([session shape-fn]
   (reify exec/Executor
     (execute [_ hook ctx]
       (let [f (session/hook-fn session (:name hook))]
         (when-not (fn? f)
           (err/raise :action/no-code (str "no code loaded for hook `" (:name hook) "`") {:hook (:name hook)}))
         (binding [session/*shape-violations-fn* shape-fn]
           (f ctx)))))))

(defn- kimun-files
  "Sorted relative `*.clj` paths under `<root>/kimun/`."
  [root]
  (authoring/declaration-files root))

(defn- project-sources
  "Reads `{:file rel :text ...}` for `.clj` entries pinned via `kimun.lock.edn`
   (deduplicated against local files) and all `*.clj` under `<root>/kimun/`."
  [root]
  (let [local-rels (kimun-files root)
        local-reals (into #{}
                          (map (fn [f] (str (fs/real-path (fs/path root f)))))
                          local-rels)
        locked-items (->> (pkg-resolver/locked-clj-entries root)
                          (remove #(contains? local-reals (:real %))))]
    (into (mapv (fn [{:keys [abs rel]}]
                  {:file rel :text (slurp (str abs))})
                locked-items)
          (map (fn [f] {:file f :text (slurp (str (fs/path root f)))})
               local-rels))))

(defn- project-reader
  "Safe file reader `(fn [rel] text-or-nil)` scoped under `root`."
  [root]
  (fn [rel]
    (try
      (let [{:keys [abs]} (authoring/safe-project-path root rel {:must-exist? true})]
        (slurp (str abs)))
      (catch Exception _
        nil))))

(defn- anchor-fingerprint
  "`(fn [anchor-node] hash-or-nil)` over `read-now`: the hash anchoring gives
   now of the part an `(at ...)` node names (`kimun.kernel.anchoring.declared/states`),
   nil when it does not resolve. The fingerprint of what an `:observe` hook
   observes."
  [read-now]
  (fn [node]
    (let [row (first (declared-anchors/states
                      host/host
                      [{:id "observe" :r "observe" :at {:file "observe" :line 0}
                        :a node :b {:term "observe"}}]
                      {:read-now read-now :languages languages/default}))]
      (when (#{:resolved :anchored} (:status row))
        (:hash row)))))

(defn- hook-shape-violations
  "Validates SHACL `shape-name` against the live `session` overlaid with the
   pending `:subject`/`:text` of a `:before-write` event `hctx`."
  [root session]
  (let [read-base (project-reader root)]
    (fn [hctx shape-name]
      (let [raw-subj (:subject hctx)
            subj (when (string? raw-subj) (authoring/normalize-rel-path raw-subj))
            txt (:text hctx)
            overlaid (fn [rel]
                       (if (and subj (= rel subj) (string? txt))
                         txt
                         (read-base rel)))
            target-db (if (and subj
                               (str/starts-with? subj "kimun/")
                               (str/ends-with? subj ".clj")
                               (string? txt))
                        (let [base-srcs (remove #(= subj (:file %)) (project-sources root))
                              srcs (vec (sort-by :file (conj base-srcs {:file subj :text txt})))
                              s (session/open {:root (str root) :sources srcs})]
                          (:db (session/snapshot s)))
                        (:db (session/snapshot session)))]
        (:results (rdf-shapes/validate-shapes
                   host/host
                   target-db
                   (rdf-process/engine)
                   {:shape (when shape-name (str shape-name))
                    :read-now overlaid}))))))

(defn- hook-opts
  "The options `kimun.kernel.action.hooks/run!` gets from the SDK over `session`
   and the project at `root`: its executor (with `shape-violations`), the host
   and the fingerprint of an observed anchor."
  [session root]
  {:execute (session-executor session (hook-shape-violations root session))
   :host host/host
   :fingerprint (anchor-fingerprint (project-reader root))})

(defn- invoke-reload!
  "Invokes `reload-fn` passing `paths` when it accepts 1-arity, falling back to
   0-arity `(reload-fn)` for legacy callers."
  [reload-fn paths]
  (when reload-fn
    (try
      (reload-fn paths)
      (catch clojure.lang.ArityException _
        (reload-fn)))))

(defn- guarded-save!
  "`kimun.lib.declare.authoring/save-document!` of `body` to `rel` with the
   `:before-write` hooks of `session` as its `:guard` (after the declarations
   check; a rejection raises `:action/rejected` and nothing is written), then
   `reload-fn` (when given), then what those hooks calculated, observed or
   proposed added to the session."
  [session reload-fn root rel body]
  (let [sink (atom [])
        guard (fn [rel' text]
                (let [db (:db (session/snapshot session))]
                  (when (seq (hooks/select db :before-write))
                    (swap! sink into (hooks/guard-write! db rel' text (hook-opts session root))))))
        res (authoring/save-document! root rel (cond-> body session (assoc :guard guard)))]
    (invoke-reload! reload-fn [(:path res)])
    (when-let [ops (seq (hooks/session-ops @sink))]
      (session/transact! session ops))
    res))

(defn- guarded-save-many!
  "Atomically saves multiple document `entries` through `authoring/save-documents!`,
   running `:before-write` hooks on every pending file before any disk mutation,
   then reloading, transacting hook session ops, and recording a `prov:Activity`
   when `session` has an attached `EngineStore`."
  [session reload-fn root entries {:keys [actor timeout-ms lock-path]}]
  (let [sink (atom [])
        guard (when session
                (fn [rel' text]
                  (let [db (:db (session/snapshot session))]
                    (when (seq (hooks/select db :before-write))
                      (swap! sink into (hooks/guard-write! db rel' text (hook-opts session root)))))))
        res (authoring/save-documents! root entries (cond-> {}
                                                     guard (assoc :guard guard)
                                                     timeout-ms (assoc :timeout-ms timeout-ms)
                                                     lock-path (assoc :lock-path lock-path)))]
    (invoke-reload! reload-fn (mapv :path (:files res)))
    (when (and session (seq @sink))
      (when-let [ops (seq (hooks/session-ops @sink))]
        (session/transact! session ops)))
    (if-let [eng (and session (:engine @(:state session)))]
      (let [paths (mapv :path (:files res))
            act (engine/prov-activity host/host
                                      {:actor (or actor "kimun")
                                       :retract-sources paths
                                       :asserted-ids paths
                                       :used-hashes (:before-hashes res)})]
        (engine/apply-delta! eng {:activity act})
        (assoc res :activity act))
      res)))

(defn- repo-file-list
  "Sorted regular files inside `root`, excluding `.git` and `.kimun`."
  [root]
  (let [candidates (if-let [l (git/list-files root [".kimun"])]
                     l
                     (->> (fs/glob root "**" {:hidden true})
                          (remove #(or (fs/directory? %)
                                       (re-find #"(^|/)(\.git|\.kimun)(/|$)" (str (fs/relativize root %)))))
                          (map #(str (fs/relativize root %)))))]
    (->> candidates
         (map authoring/normalize-rel-path)
         (filter (fn [rel]
                   (try
                     (boolean (:abs (authoring/safe-project-path root rel {:must-exist? true})))
                     (catch Exception _
                       false))))
         distinct
         sort
         vec)))

(defn- read-all-propositions
  "Evaluates project declarations and optional `(reading ...)` assertions for
   `anchors`, `preview`, and `generate!`, reusing optional `:eval-cache` and
   `:reading-mem-cache` atoms when provided."
  ([root] (read-all-propositions root {}))
  ([root cache-opts]
   (let [sources (project-sources root)]
     (if (empty? sources)
       {:results [] :propositions [] :recipes [] :reading-errors [] :paths (repo-file-list root)}
       (let [eval-opts {:eval-cache (or (:eval-cache cache-opts) declare/eval-cache*)}
             results (declare/read-project host/host sources eval-opts)
             declared (vec (mapcat :propositions results))
             rs (declare/readers results)
             recs (declare/recipes results)
             all-ps (repo-file-list root)]
         (if (empty? rs)
           {:results results :propositions declared :recipes recs :reading-errors [] :paths all-ps}
           (let [gen-paths (into #{} (map :path) recs)
                 rcache (reading-cache/open-cache root sources
                                                  (cond-> {}
                                                    (:reading-mem-cache cache-opts) (assoc :mem-cache (:reading-mem-cache cache-opts))))
                 {:keys [emitted errors]} (reading/run rs all-ps {:read-now (project-reader root)
                                                                  :exclude gen-paths
                                                                  :cache (:cache-opt rcache)})]
             ((:flush! rcache))
             {:results results
              :propositions (reading/combine declared emitted)
              :recipes recs
              :reading-errors errors
              :paths (vec (remove gen-paths all-ps))})))))))

(defn- with-certainty
  "Annotates the answer `vd` of `views/view-data` with the certainty map `cert`
   (`support/certainty`): every node with supports carries `:certainty` and
   `:looked` the certainty of the zone over the nodes, `{:firm n :moved n :loose
   n :none n}` (principle 7)."
  [vd cert]
  (-> vd
      (update :looked assoc :certainty (support/zone cert (map :id (:nodes vd))))
      (update :nodes (fn [nodes]
                       (mapv (fn [n] (cond-> n (get cert (:id n)) (assoc :certainty (get cert (:id n)))))
                             nodes)))))

(defn- seen-baseline
  "The commit Sostén compares the anchors with, the same one `declare anchors` uses
   without `--since`: the pointer of `stores seen` (`<root>/.kimun/seen.edn` of a
   store; a damaged one is `git/bad-pointer`, never ignored), else HEAD; nil when
   `root` is not a git repository or has no commits (then nothing is compared)."
  [root]
  (let [store-dir (str (fs/path root ".kimun"))]
    (or (seen/read-pointer store-dir root)
        (try (git/repo-head root)
             (catch clojure.lang.ExceptionInfo e
               (if (#{:git/not-a-repository :git/no-commits} (:type (ex-data e))) nil (throw e)))))))

(defn- support-rows
  "The anchor rows of `propositions` as Sostén measures them (`support/compared-rows`):
   resolved now and compared with `seen-baseline`."
  [root read-now propositions]
  (let [now (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default})
        sha (seen-baseline root)
        cmp (when sha
              (declared-anchors/states host/host propositions
                                       {:read-now read-now
                                        :languages languages/default
                                        :read-then #(git/show root sha %)
                                        :changed (-> (into #{} (mapcat (juxt :path :from))
                                                           (remove nil? (git/changed-since root sha [".kimun"])))
                                                     (disj nil))}))]
    (support/compared-rows propositions now cmp)))

(defn anchor-standing
  "The Sostén rows of `propositions` (resolved now, compared with the seen
   baseline, standing after re-anchoring) that `(certainty)` and
   `(consequences)` measure, for propositions a caller already holds (the
   tolerant session of `kimun doctor`)."
  [root propositions]
  (support/standing propositions (support-rows root (project-reader root) propositions)))

(defn- node-label
  "Compact human-readable label for a `kimun.lib.views.model` node entry."
  [id {:keys [type semantics]}]
  (case type
    "term" (or (:term semantics) id)
    "anchor" (let [p (:path semantics)
                   loc (:locator semantics)]
               (if (seq loc) (str p " " (pr-str loc)) p))
    "files" (or (:pattern semantics) id)
    "generated" (or (:path semantics) id)
    "proposition" (subs (or (:id semantics) id) 0 (min 10 (count (or (:id semantics) id))))
    (str (or (:value semantics) id))))

(defn graph-from-db
  "Projects `kimun.kernel.graph.db` into `{:nodes :edges :stats}` via `graph-db/db->graph`,
   applying optional filters `{:relation str :kind str :limit n}`."
  ([db] (graph-from-db db {}))
  ([db {:keys [relation kind limit] :or {limit 300}}]
   (let [g (graph-db/db->graph db)
         all-nodes (:nodes g)
         all-edges (:edges g)
         rel-names (vec (sort (distinct (map :type all-edges))))
         kind-counts (frequencies (map (comp :type val) all-nodes))
         filtered-edges (cond->> all-edges
                          (and (string? relation) (not (str/blank? relation)))
                          (filter #(= relation (:type %)))

                          (and (string? kind) (not (str/blank? kind)))
                          (filter #(or (= kind (get-in all-nodes [(:from %) :type]))
                                       (= kind (get-in all-nodes [(:to %) :type])))))
         capped-edges (vec (take (max 1 (long (or limit 300))) filtered-edges))
         edge-node-ids (into #{} (mapcat (juxt :from :to)) capped-edges)
         filtered-nodes (cond
                          (seq capped-edges)
                          (select-keys all-nodes edge-node-ids)

                          (and (string? kind) (not (str/blank? kind)))
                          (into {} (filter #(= kind (:type (val %)))) all-nodes)

                          :else
                          (into {} (take (max 1 (long (or limit 300)))) all-nodes))
         node-list (->> filtered-nodes
                        (map (fn [[id {:keys [type semantics facets]}]]
                               {:id id
                                :label (node-label id {:type type :semantics semantics})
                                :kind type
                                :semantics semantics
                                :types (vec (or (:types facets) []))}))
                        (sort-by :id)
                        vec)
         edge-list (mapv (fn [e]
                           {:id (or (get-in e [:metadata :id])
                                    (str (:from e) "->" (:type e) "->" (:to e)))
                            :source (:from e)
                            :target (:to e)
                            :relation (:type e)
                            :context (get-in e [:metadata :context])
                            :at (get-in e [:metadata :at])})
                         capped-edges)]
     {:nodes node-list
      :edges edge-list
      :stats {:nodes (count all-nodes)
              :edges (count all-edges)
              :returned-nodes (count node-list)
              :returned-edges (count edge-list)
              :relations rel-names
              :kinds (into {} (map (fn [[k v]] [(str k) v])) kind-counts)}})))

(defn- project-notations
  "`{id notation}` of `<root>/kimun/notations/*.edn` (the id is the file
   name), read with `notation/read-notation`."
  [root]
  (let [dir (fs/path root "kimun" "notations")]
    (if (fs/directory? dir)
      (into {} (for [f (sort (map str (fs/glob dir "*.edn")))
                     :let [id (str/replace (str (fs/file-name f)) #"\.edn$" "")]]
                 [id (notation/read-notation id (slurp f) (str "kimun/notations/" id ".edn"))]))
      {})))

(defn- default-decl-context
  "Infers a declaration `(ns ...)` name from relative path under `kimun/`."
  [rel-path]
  (let [stem (-> rel-path
                 (str/replace #"^kimun/" "kimun.")
                 (str/replace #"\.clj$" "")
                 (str/replace "/" ".")
                 (str/replace "_" "-"))]
    (if (str/blank? stem) "kimun.declared" stem)))

(defn- authored
  "`form-str` preceded by the metadata `^{:by by :at <now-iso>}` (plus the
   `:reason`/`:replaces` of `note` when given) when `by` is given (it must be a
   non-blank string, else `:cli/usage`); `form-str` itself otherwise."
  ([form-str by] (authored form-str by nil))
  ([form-str by note]
   (cond
     (nil? by) form-str
     (and (string? by) (not (str/blank? by))) (declare/authored form-str by (author/now-iso) note)
     :else (err/raise :cli/usage (str ":by must be a non-blank string (the author), got " (pr-str by)) {:by by}))))

(defn- ns-form-span
  "`[form end]` of the first form of the declaration `text` (of `rel`, for
   messages), which must be `(ns name ...)`: the form read and the offset just
   after its closing paren; else `:declare/ns-clauses`."
  [rel text]
  (let [rdr (reader-types/indexing-push-back-reader text)
        form (err/rescue-any (fn [_] nil) (tools-reader/read {:eof nil :read-cond :allow} rdr))
        line (reader-types/get-line-number rdr)
        col (reader-types/get-column-number rdr)]
    (when-not (and (seq? form) (= 'ns (first form)) (symbol? (second form)))
      (err/raise :declare/ns-clauses (str rel ": the first form must be (ns context.name)") {:file rel :line 1}))
    [form (+ (reduce + (map #(inc (count %)) (take (dec line) (str/split text #"\n" -1)))) (dec col))]))

(defn- file-context
  "The context (`ns` name) of the declaration file `rel` whose text is `text`,
   or the one `default-decl-context` gives it when it does not exist yet (nil)."
  [rel text]
  (if (some? text)
    (str (second (first (ns-form-span rel text))))
    (default-decl-context rel)))

(defn- with-require
  "The declaration `text` of `rel` with `(:require [ctx])` added at the end of its
   `ns` form, unless that context is the file's own or is already required."
  [text rel ctx]
  (let [[form end] (ns-form-span rel text)
        own (str (second form))
        required (into #{} (for [c (drop 2 form)
                                 :when (and (seq? c) (= :require (first c)))
                                 spec (rest c)]
                             (str (if (vector? spec) (first spec) spec))))]
    (if (or (= own (str ctx)) (contains? required (str ctx)))
      text
      (str (subs text 0 (dec end)) " (:require [" ctx "])" (subs text (dec end))))))

(def ^:private decl-graph-cache*
  "Per-root cache of declaration dependency graphs `{root {:stats :graph}}`
   so `declare-add!` validates locally without re-reading sibling `.clj` files."
  (atom {}))

(defn- kimun-decl-stats
  "Returns `{:stats {rel [mtime-ms size]} :paths {rel abs-path}}` for all
   `*.clj` under `<root>/kimun/` plus pinned `kimun.lock.edn` `.clj` entries."
  [root]
  (let [local-entries (for [rel (kimun-files root)
                            :let [p (fs/path root rel)]]
                        [rel p [(fs/file-time->millis (fs/last-modified-time p)) (fs/size p)]])
        locked-entries (for [{:keys [abs rel]} (pkg-resolver/locked-clj-entries root)
                             :when (fs/regular-file? abs)]
                         [rel abs [(fs/file-time->millis (fs/last-modified-time abs)) (fs/size abs)]])
        all (concat local-entries locked-entries)]
    {:stats (into {} (map (fn [[rel _ st]] [rel st])) all)
     :paths (into {} (map (fn [[rel p _]] [rel p])) all)}))

(defn- sdk-decl-graph!
  "Returns an up-to-date declaration graph for `root` from `decl-graph-cache*`."
  [root]
  (let [rkey (str root)
        {:keys [stats paths]} (kimun-decl-stats root)
        cur-stats stats
        cached (get @decl-graph-cache* rkey)]
    (if (and cached (= cur-stats (:stats cached)))
      {:graph (:graph cached) :stats cur-stats}
      (let [old-g (:graph cached)
            old-stats (:stats cached)
            changed (when old-g
                      (vec (for [[rel st] cur-stats :when (not= st (get old-stats rel))] rel)))
            deleted (when old-g
                      (vec (remove #(contains? cur-stats %) (keys old-stats))))
            build-all (fn []
                        (let [srcs (mapv (fn [f] {:file f :text (slurp (str (get paths f)))}) (keys cur-stats))]
                          (declare/build-decl-graph host/host srcs {:eval-cache declare/eval-cache*})))
            g (if (and old-g (empty? deleted) (<= (count changed) 2))
                (try
                  (reduce (fn [ga rel]
                            (:graph (declare/validate-file-in-graph
                                     host/host ga rel (slurp (str (get paths rel)))
                                     {:eval-cache declare/eval-cache*})))
                          old-g
                          (sort changed))
                  (catch Throwable _
                    (build-all)))
                (build-all))]
        (swap! decl-graph-cache*
               (fn [m]
                 (let [m' (if (>= (count m) 32) (dissoc m (first (keys m))) m)]
                   (assoc m' rkey {:stats cur-stats :graph g}))))
        {:graph g :stats cur-stats}))))

(defn- add-declaration!
  "Validates and atomically appends Clojure form string/data to `to-file` under
   `<root>/kimun/*.clj`, reloading `session` afterward. A missing `to-file` is
   created with an `(ns ...)` named after its path (or `:context`). With
   `:expected-hash` and `to-file` changed on disk since (docs/v2/principios.md,
   \"Editar\"), adding is still only appending: the file is read again and the
   form appended to what it holds now, keeping the other changes, and the
   answer says `:merged true`; if the current file no longer reads, that
   `declare/*` error propagates and nothing is written. With `:by` the form is written after the metadata
   `^{:by by :at <now>}` (principle 6: what an entry writes says who wrote it),
   plus `:reason` and `:replaces` when given (principle 7, `reanchor!`);
   without it, as given; a `:probability` (a model's) is written in that metadata
   too. With `:require-context` (a context name) the `ns` form of `to-file` is
   made to require it when it does not (`with-require`), so a relation of another
   context can be used there. The answer's `:content-hash` is the hash of `to-file`
   after the call (nil if it still does not exist), so a second write can chain
   on it."
  [root session reload-fn to-file form {:keys [context expected-hash by reason replaces probability require-context]}]
  (let [{:keys [abs rel]} (authoring/safe-project-path root to-file {:must-exist? false})
        stale? (boolean (and (some? expected-hash)
                             (not= (str expected-hash) (write-seen/file-hash abs))))
        _ (when-not (and (str/ends-with? rel ".clj") (str/starts-with? rel "kimun/"))
            (err/raise :declare/bad-target
                       "declaration target must be a *.clj file under kimun/"
                       {:to rel}))
        bare (str/trim (if (string? form) form (pr-str form)))
        _ (when (str/blank? bare)
            (err/raise :cli/usage "declaration form must not be blank" {:to rel}))
        form-str (authored bare by (not-empty (into {} (filter (comp some? val)) {:reason reason :replaces replaces :probability probability})))
        n (declare/count-forms form-str "FORM")
        _ (when-not (= 1 n)
            (err/raise :cli/usage (str "declaration expects 1 form, got " n) {:forms n}))
        exists? (fs/regular-file? abs)
        ctx-name (or (when (and (string? context) (not (str/blank? context))) context)
                     (when-not exists? (default-decl-context rel)))
        {:keys [graph stats]} (sdk-decl-graph! root)
        current (cond-> (if exists? (slurp (str abs)) (str "(ns " ctx-name ")\n"))
                  require-context (with-require rel require-context))
        appended (str current (if (or (str/blank? current) (str/ends-with? current "\n")) "" "\n") form-str "\n")
        graph-res (declare/validate-file-in-graph host/host graph rel appended {:eval-cache declare/eval-cache*})
        before (:before graph-res)
        after (:after graph-res)
        updated-graph (:graph graph-res)
        prev-ids (into #{} (map :id) (:propositions before))
        prev-rels (set (keys (:relations before)))
        new-props (vec (remove #(contains? prev-ids (:id %)) (:propositions after)))
        new-rels (vec (sort (remove prev-rels (keys (:relations after)))))
        added? (boolean (or (seq new-props) (seq new-rels)))
        leaf-inc? (boolean
                   (and added?
                        session
                        exists?
                        (= #{rel} (:affected-files graph-res))
                        (let [db (:db (session/snapshot session))]
                          (and (empty? (hooks/select db :before-write))
                               (not-any? #(= :calculated (:how %)) (:propositions db))))
                        (empty? (:readings after))
                        (empty? (:projections after))
                        (empty? (:hooks after))
                        (empty? (:commands after))
                        (empty? (:plugins after))
                        (empty? (:views after))
                        (empty? (:types after))
                        (empty? (:generated after))
                        (nil? (:store-namespace after))
                        (empty? (:store-links after))
                        (empty? (get-in updated-graph [:rev-adj (symbol (:context after))]))))]
    (when added?
      (if leaf-inc?
        (let [ctx-str (:context after)
              rel-ops (mapv (fn [r-name]
                              (let [spec (get-in after [:relations r-name])]
                                {:op :def-relation
                                 :relation r-name
                                 :doc (:doc spec)
                                 :kind (or (:kind spec) :property)
                                 :context ctx-str
                                 :at {:file rel :line 1}
                                 :how (:how spec)
                                 :by (:by spec)}))
                            new-rels)
              prop-ops (mapv (fn [p]
                               (cond-> {:op :assert
                                        :r (:r p)
                                        :a (:a p)
                                        :b (:b p)
                                        :context (:context p)
                                        :at (:at p)
                                        :how (:how p)
                                        :by (:by p)}
                                 (:reason p) (assoc :reason (:reason p))
                                 (:replaces p) (assoc :replaces (:replaces p))
                                 (some? (:probability p)) (assoc :probability (:probability p))))
                             new-props)]
          (guarded-save! session nil root rel {:content appended :declarations-checked true})
          (session/transact! session (into rel-ops prop-ops)))
        (guarded-save! session reload-fn root rel {:content appended :declarations-checked true}))
      (let [new-st [(fs/file-time->millis (fs/last-modified-time abs)) (fs/size abs)]]
        (swap! decl-graph-cache* assoc (str root)
               {:stats (assoc stats rel new-st)
                :graph updated-graph})))
    {:root (str root)
     :file rel
     :added added?
     :merged stale?
     :form form-str
     :propositions new-props
     :relations new-rels
     :content-hash (write-seen/file-hash abs)
     :summary (db/summary (:db (session/snapshot session)))}))

(def ^:private origin-of
  "Where the thing a reference kind names lives (docs/v2/drafts/diseno-vistas-y-grafo.md §3.1)."
  {:term :own :proposition :own :relation :own :view :own
   :anchor :source :doc :source :files :source
   :generated :generated})

(def ^:private views-of
  "The views where a reference kind can be opened."
  {:doc ["graph" "document" "ide"]
   :anchor ["graph" "document" "ide"]
   :generated ["graph" "document"]})

(defn- vocab-prefixes
  "Set of compiled vocabulary prefix strings listed in `kimun/vocab/sources.edn`."
  []
  (if-let [u (io/resource "kimun/vocab/sources.edn")]
    (into #{} (map name) (keys (edn/read-string (slurp u))))
    #{}))

(defn- short-vocab-ref
  "Formats internal `vocab.<p>/<name>` as `<p>:<name>` when appropriate."
  [term-str]
  (if (and (string? term-str) (str/starts-with? term-str "vocab."))
    (let [i (str/index-of term-str "/")]
      (if i
        (str (subs term-str 6 i) ":" (subs term-str (inc i)))
        term-str))
    term-str))

(defn- skos-matches
  "Finds `vocab.skos/exactMatch` and `vocab.skos/closeMatch` links across `dbs`
   touching any term in `target-names` (in either direction)."
  [dbs target-names]
  (let [match-rels {"vocab.skos/exactMatch" "skos:exactMatch"
                    "vocab.skos/closeMatch" "skos:closeMatch"}]
    (->> (mapcat :propositions dbs)
         (keep (fn [{:keys [r a b]}]
                 (when-let [rel-str (get match-rels r)]
                   (let [ta (when (map? a) (:term a))
                         tb (when (map? b) (:term b))]
                     (cond
                       (contains? target-names ta) {:ref (short-vocab-ref (str tb)) :relation rel-str}
                       (contains? target-names tb) {:ref (short-vocab-ref (str ta)) :relation rel-str}
                       :else nil)))))
         distinct
         (sort-by (juxt :relation :ref))
         vec)))

(defn- canonical-for
  "Canonical short name of `target` from itself or its SKOS `canon:` matches."
  [target matches]
  (if (and (string? target) (str/starts-with? target "vocab.canon/"))
    (subs target 12)
    (some (fn [{:keys [ref]}]
            (when (str/starts-with? (str ref) "canon:")
              (subs ref 6)))
          matches)))

(defn resolve-reference
  "Resolves reference `r` (string or `kimun.kernel.base.ref` map) against `db`.
   `ctx` supplies `:file?`, `:members`, `:generated-paths`, `:anchor-state`, and
   optional `:load-vocab-db` `(fn [prefixes] read-only-vocab-db)`. Supports
   `ns:nombre` cross-store references (`store-namespace`, `store-link`,
   `vocab.<p>`, `canon`) with SKOS `:matches` and `:canonical`. A local term
   that names a `def-projection` exists and carries its `:projection` and
   `:class`, whatever dialect its name is written in. A concept's members are
   asked with the `members-under` op, not computed here (it walks the graph)."
  [db {:keys [file? members generated-paths anchor-state load-vocab-db]} r]
  (let [m (ref/parse (if (string? r) r (ref/render r)))
        k (:kind m)
        s (ref/render m)
        ns-str (:ns m)
        [vdb target external-link?]
        (if (and (= :term k) (some? ns-str))
          (let [own-sn (db/store-namespace db)
                links (db/store-links db)
                vpfxs (vocab-prefixes)
                nm (:name m)]
            (cond
              (= ns-str (:prefix own-sn))
              [nil nm false]

              (= ns-str "canon")
              [(when (and load-vocab-db (not (contains? (db/contexts db) "vocab.canon")))
                 (load-vocab-db ["canon"]))
               (str "vocab.canon/" nm)
               false]

              (contains? vpfxs ns-str)
              [(when (and load-vocab-db
                          (or (not (contains? (db/contexts db) (str "vocab." ns-str)))
                              (not (contains? (db/contexts db) "vocab.canon"))))
                 (load-vocab-db [ns-str "canon"]))
               (str "vocab." ns-str "/" nm)
               false]

              (contains? links ns-str)
              [nil (str ns-str ":" nm) (get links ns-str)]

              :else
              (err/raise :ref/unknown-namespace
                         (str "unknown namespace `" ns-str "` in reference " (pr-str s))
                         {:ref s :ns ns-str})))
          [nil (:name m) false])
        dbs (cond-> [db] vdb (conj vdb))
        bindings (vals (:type-bindings db))
        node-key (if (= :doc k) (str "at:" (:path m)) s)]
    (if external-link?
      (let [link-iri (str (:iri external-link?) (:name m))
            matches (skos-matches dbs #{target link-iri})
            exists? (boolean (seq matches))
            canon-name (canonical-for target matches)]
        (cond-> {:ref s
                 :kind :term
                 :ns ns-str
                 :label (ref/label m)
                 :origin :external
                 :exists exists?
                 :types []
                 :views ["graph"]
                 :matches matches}
          canon-name (assoc :canonical canon-name)))
      (let [term-exists? (fn [n]
                           (or (contains? (:projections db) n)
                               (some (fn [d]
                                       (or (contains? (db/types d) n)
                                           (contains? (db/relations d) n)
                                           (some #(= n (:type %)) (vals (:type-bindings d)))
                                           (some #(and (= n (:term %)) (not (:implicit %))) (db/terms d))))
                                     dbs)))
            exists? (case k
                      :term (term-exists? target)
                      (:anchor :doc) (file? (:path m))
                      :files (boolean (seq (members (:pattern m))))
                      :generated (contains? (set (generated-paths)) (:path m))
                      :proposition (contains? (:prop-index db) (:id m))
                      :relation (let [n (:name m)]
                                  (some #(or (= n %) (str/ends-with? % (str "/" n)))
                                        (keys (db/relations db))))
                      :view (contains? (:views db) (:name m)))]
        (when-not exists?
          (err/raise :ref/unknown (str "reference " (pr-str s) " names nothing in this project")
                     {:ref s :kind k}))
        (let [matches (when (= :term k) (skos-matches dbs #{target}))
              canon-name (when (= :term k) (canonical-for target matches))
              proj (when (= :term k) (get-in db [:projections target]))]
          (cond-> {:ref s
                   :kind k
                   :label (ref/label m)
                   :origin (origin-of k)
                   :exists true
                   :types (if (= :view k)
                            []
                            (vec (sort (distinct (keep #(when (or (= node-key (ref/node-id (:target %)))
                                                                  (and (= :term k) (= target (ref/node-id (:target %)))))
                                                          (:type %))
                                                       bindings)))))
                   :views (get views-of k ["graph"])}
            (some? ns-str) (assoc :ns ns-str)
            (seq matches) (assoc :matches matches)
            canon-name (assoc :canonical canon-name)
            proj (assoc :projection (:name proj) :class (str (get-in proj [:spec :class])))
            (= :anchor k) (assoc :status (support/anchor-status (anchor-state (:path m) (:locator m))))
            (= :doc k) (assoc :generated (contains? (set (generated-paths)) (:path m)))
            (= :view k) (assoc :doc (get-in db [:views (:name m) :doc]))
            (= :proposition k) (merge (select-keys (nth (:propositions db) (get-in db [:prop-index (:id m)]))
                                                   [:how :by]))))))))

;; ------------------------------------------ graph analysis and text links
;; The FALTA operations of taxonomia-vs-kimun.md that kimun already had as
;; libraries (`kimun.lib.analysis.analysis`, `kimun.lib.links`).

(defn- walked-relations
  "The relations an analysis walks from SDK `opts`: `:relations` (a
   collection, or \"*\" for all), else `[:relation]`, else nil (the authored ones)."
  [opts]
  (let [{:keys [relations relation]} opts]
    (cond
      (= "*" relations) "*"
      (some? relations) (mapv str relations)
      (some? relation) [(str relation)]
      :else nil)))

(defn- graph-components
  "`{:components :isolated}` of graph `g` under SDK `opts`."
  [g opts]
  (let [rels (walked-relations opts)
        tys (some->> (:node-types opts) (mapv str))]
    {:components (analysis/components g :relations rels :node-types tys)
     :isolated (analysis/isolated g :relations rels :node-types tys)}))

(defn- link-lookup
  "The `kimun.lib.links.resolver` lookup over the project files `files`: a
   target (its `#Section` dropped) names the files whose name without
   extension it is (`:store`, the files kimun sees through git), else the
   file at that path next to the linking document or from the root (`:path`)."
  [files]
  (let [present (set files)
        by-stem (group-by links-recovery/stem files)]
    (fn [{:keys [target from]}]
      (let [base (first (str/split (str target) #"#" 2))
            near (when from
                   (some-> (fs/parent from) (fs/path base) fs/normalize str
                           authoring/normalize-rel-path))]
        (concat (map (fn [p] {:path p :source :store}) (get by-stem base))
                (for [p (distinct (remove nil? [near (authoring/normalize-rel-path base)]))
                      :when (contains? present p)]
                  {:path p :source :path}))))))

(defn- recover-links
  "`kimun.lib.links.core/recover-links` of project file `path` over `files`."
  [root read-now files path {:keys [depth]}]
  (let [rel (authoring/normalize-rel-path (str path))]
    (authoring/safe-project-path root rel {:must-exist? true})
    (links/recover-links rel {:lookup (link-lookup files)
                              :content #(or (read-now %) "")
                              :depth (or depth 1)})))

(defn- lint-links
  "`{:count :problems}`: one problem per unresolved link of each file of
   `files` matching glob `pattern`."
  [read-now files pattern]
  (let [lookup (link-lookup files)
        problems (vec (for [f (props/members pattern files)
                            :let [text (read-now f)]
                            :when (string? text)
                            l (:links (links/recover-links f {:lookup lookup :content #(or (read-now %) "")}))
                            :when (not (:resolved l))]
                        (cond-> {:doc f :kind "links/unresolved" :target (:target l)
                                 :reason (some-> (:reason l) name)}
                          (:predicate l) (assoc :predicate (:predicate l)))))]
    {:count (count problems) :problems problems}))

(defn lint-links-project
  "Lints unresolved `[[links]]` across project Markdown files matching `pattern`
   (default `**/*.md`) under project directory `root`."
  ([root] (lint-links-project root "**/*.md"))
  ([root pattern]
   (let [r (str root)]
     (lint-links (project-reader r) (repo-file-list r) (str pattern)))))

;; -------------------------------------- end graph analysis and text links

(defn- anchor-resolution
  "The resolution of the anchors of `db` as the RDF export takes it (option
   `:anchors`, `kimun.lib.rdf.turtle/resolved-anchors`): their states now
   (`kimun.kernel.anchoring.declared/states` with `languages/default` over
   `read-now`) and the text of their files. A declaration whose locator does
   not read leaves every anchor without selectors (the export lists them in
   `:lost`) instead of failing the export."
  [db read-now]
  (let [ps (filterv (fn [p] (some #(and (map? %) (:anchor %)) [(:a p) (:b p)])) (:propositions db))
        rows (err/rescue-any (fn [_] [])
                             (declared-anchors/states host/host ps {:read-now read-now :languages languages/default}))
        texts (into {} (for [path (distinct (keep (comp :path :anchor) rows))
                             :let [t (read-now path)]
                             :when t]
                         [path t]))]
    (rdf/resolved-anchors rows texts)))

(defn- rdf-opts
  "The options of `kimun.lib.rdf.turtle/compile-db` from SDK `opts`: `:format`
   as a keyword (a string from JSON clients too), `:contexts` as a set, and
   `:anchors` the resolution of the anchors of `db` over `read-now`
   (`anchor-resolution`), so each one carries its Web Annotation selectors."
  [db read-now opts]
  (cond-> {:anchors (anchor-resolution db read-now)}
    (:format opts) (assoc :format (keyword (name (:format opts))))
    (some? (:contexts opts)) (assoc :contexts (set (map str (:contexts opts))))))

(defn- rdf-check
  "Compiles `db` with `opts` to Turtle/TriG and to N-Quads and compares both in
   the semantic engine: `{:isomorphic :triples :only-turtle :only-reference :lost}`."
  [db opts]
  (let [out (rdf/compile-db db opts)
        ref-out (rdf/compile-nquads db opts)
        r (rdf-engine/isomorphic (rdf-process/engine)
                                 {:text (:text out) :format (:format out)}
                                 {:text (:text ref-out) :format :nquads})]
    {:isomorphic (:isomorphic r)
     :triples (:triples out)
     :only-turtle (:only-a r)
     :only-reference (:only-b r)
     :lost (:lost out)}))

(defn- node-has-anchor-on?
  "True when proposition node `node` (or any element inside a collection node)
   is an `:anchor` referencing normalized path `norm`."
  [norm node]
  (cond
    (map? node)
    (when-let [ap (get-in node [:anchor :path])]
      (= norm (authoring/normalize-rel-path ap)))

    (vector? node)
    (boolean (some #(node-has-anchor-on? norm %) node))

    :else false))

(defn- has-anchor-on?
  "True when any proposition in `db` holds an `:anchor` pointing at `norm`."
  [db norm]
  (boolean (some (fn [p]
                   (or (node-has-anchor-on? norm (:a p))
                       (node-has-anchor-on? norm (:b p))))
                 (:propositions db))))

(defn make-sdk-fns
  "Constructs the symbol -> function map injected as `:extra-fns` into
   `kimun.lib.session.session/open`. Enforces path confinement and blocks mutating
   calls when `allow-writes?` is false."
  [{:keys [root session-box allow-writes? reload-fn contributors cache-opts]}]
  (let [ensure-writable! (fn [op]
                           (when-not allow-writes?
                             (err/raise :eval/read-only
                                        (str "`" op "` is blocked in --read-only mode")
                                        {:op op})))
        read-now (project-reader root)
        current-db #(:db (session/snapshot @session-box))
        file-exists? (fn [p]
                       (boolean (err/rescue-any (fn [_] false)
                                            (:abs (authoring/safe-project-path root p {:must-exist? true})))))
        exportable (fn [x nid]
                     ;; [drawn-view export-opts] of view x drawn with notation nid
                     (let [x (if (symbol? x) (str x) x)
                           db (current-db)
                           n (notation/notation (project-notations root) (str nid))
                           _ (spec-export/spec-type (:id n))
                           vd (views/view-data db x {:default-edges "all"})
                           declared (when (:view vd) (get-in db [:views (:view vd)]))]
                       [(notation/resolve-view vd n)
                        {:view (:view vd) :doc (:doc declared) :focus (:focus (:spec vd))}]))
        ;; A row whose proposition another one :replaces (reanchor!) says so.
        mark-replaced (fn [propositions rows]
                        (let [gone (support/replaced-ids propositions)]
                          (mapv #(cond-> % (contains? gone (:proposition %)) (assoc :replaced true)) rows)))
        anchors-fn (fn
                     ([] (let [{:keys [propositions]} (read-all-propositions root cache-opts)]
                           (mark-replaced propositions (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default}))))
                     ([opts]
                      (let [{:keys [path since]} opts
                            {:keys [propositions]} (read-all-propositions root cache-opts)
                            sha (when (and (string? since) (not (str/blank? since)))
                                  (git/resolve-commit root since))
                            changed (when sha
                                      (-> (into #{} (mapcat (juxt :path :from))
                                                (remove nil? (git/changed-since root sha [".kimun"])))
                                          (disj nil)))
                            rows (mark-replaced propositions
                                                (declared-anchors/states host/host propositions
                                                                         {:read-now read-now
                                                                          :languages languages/default
                                                                          :read-then (when sha #(git/show root sha %))
                                                                          :changed changed}))]
                        (if (and (string? path) (not (str/blank? path)))
                          (let [norm (authoring/normalize-rel-path path)]
                            (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path]))) rows))
                          rows))))
        run-generate! (fn [check]
                        (when-not check (ensure-writable! "generate!"))
                        (let [{:keys [recipes propositions paths]} (read-all-propositions root cache-opts)
                              ask-ctx {:propositions propositions :paths paths :read-now read-now}
                              _ (doseq [r recipes]
                                  (when-let [why (generate/forbidden (:path r))]
                                    (err/raise :declare/bad-generated why {:path (:path r)})))
                              texts (generate/run host/host recipes ask-ctx {})]
                          (if check
                            (mapv (fn [{:keys [path text]}]
                                    (let [old (read-now path)]
                                      {:path path
                                       :status (cond (nil? old) :missing (= old text) :same :else :differs)}))
                                  texts)
                            (if (seq texts)
                              (:files (guarded-save-many! @session-box nil root
                                                          (mapv (fn [{:keys [path text]}]
                                                                  {:path path :content text})
                                                                texts)
                                                          {:actor "kimun/generate"}))
                              []))))
        decompose-fn (fn [rel-path]
                       (let [db (current-db)
                             norm (authoring/normalize-rel-path rel-path)
                             ;; The reader shows the anchors as Sostén measures them; skip scanning when db holds no anchor on norm.
                             ancs (if (has-anchor-on? db norm)
                                    (let [ps (:propositions (read-all-propositions root cache-opts))]
                                      (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path])))
                                               (mark-replaced ps (support-rows root read-now ps))))
                                    [])
                             t-res (:results (typing/validate host/host db {:read-now read-now}))]
                         (authoring/decompose-document host/host root db ancs t-res norm)))
        ;; Sostén reads the declarations as written (with :reason/:replaces) and the
        ;; anchors as they are now; nothing is kept between calls.
        support-input (fn []
                        (let [ps (:propositions (read-all-propositions root cache-opts))]
                          [ps (support/standing ps (support-rows root read-now ps))]))
        save! (fn [op rel-path body opts]
                (ensure-writable! op)
                (let [res (guarded-save! @session-box reload-fn root rel-path
                                         (assoc body
                                                :expected-hash (:expected-hash opts)
                                                :base (:base opts)))]
                  (assoc res :written true :document (decompose-fn (:path res)))))
        write-file! (fn [rel-path content opts]
                      (save! "write-file!" rel-path {:content content} opts))
        save-blocks! (fn [rel-path blocks opts]
                       (save! "save-blocks!" rel-path {:blocks blocks} opts))
        str-key (fn [k] (if (keyword? k) (name k) (str k)))
        projection-report-fn
        (fn [proj-name]
          (let [db (current-db)
                projs (db/projections db)
                target (when proj-name
                         (let [pn (str proj-name)]
                           (or (some #(when (= pn (:name %)) %) projs)
                               (err/raise :projection/unknown
                                          (str "no projection named `" pn "`")
                                          {:projection pn}))))
                st @(:state @session-box)
                cached-rep (:projection-report st)
                cached-rts (:projection-roundtrips st)
                computed (when (or (nil? cached-rep) (nil? cached-rts))
                           (when (seq projs)
                             (projection/ingest-project db (repo-file-list root) read-now {:roundtrip? true})))
                base-rep (or cached-rep
                             (when computed (dissoc computed :ops :docs))
                             {:files 0 :read 0 :findings [] :per-projection []})
                all-rts (or cached-rts
                            (when computed (mapv :roundtrip (:docs computed)))
                            [])
                shape-res (when (and (seq projs) (fs/exists? (rdf-process/python-path)))
                            (rdf-shapes/validate-shapes
                             host/host db (rdf-process/engine)
                             {:read-now read-now
                              :shape (when target (get-in target [:spec :shape]))}))
                violations (vec (or (:results shape-res) []))]
            (if target
              (let [pn (:name target)
                    linked (set (projection/linked-files db (repo-file-list root) target))
                    rts (filterv #(contains? linked (:path %)) all-rts)
                    per (filterv #(= pn (:projection %)) (:per-projection base-rep))
                    findings (filterv #(= pn (:projection %)) (:findings base-rep))]
                {:projection pn
                 :files (reduce + 0 (map :files per))
                 :read (reduce + 0 (map :read per))
                 :findings findings
                 :per-projection per
                 :violations violations
                 :conforms (if shape-res (:conforms shape-res) true)
                 :roundtrips rts
                 :roundtrip-summary {:total (count rts)
                                     :exact (count (filter :exact? rts))
                                     :with-losses (count (remove :exact? rts))
                                     :losses-by-kind (frequencies (mapcat :losses rts))}})
              (assoc base-rep
                     :violations violations
                     :conforms (if shape-res (:conforms shape-res) true)
                     :roundtrips all-rts
                     :roundtrip-summary {:total (count all-rts)
                                         :exact (count (filter :exact? all-rts))
                                         :with-losses (count (remove :exact? all-rts))
                                         :losses-by-kind (frequencies (mapcat :losses all-rts))}))))
        write-projection-fn
        (fn [rel-path fields opts]
          (ensure-writable! "write-projection!")
          (let [db (current-db)
                norm (authoring/normalize-rel-path rel-path)
                proj (if-let [pn (:projection opts)]
                       (let [pn-str (str pn)]
                         (or (some #(when (= pn-str (:name %)) %) (db/projections db))
                             (err/raise :projection/unknown
                                        (str "no projection named `" pn-str "`")
                                        {:projection pn-str})))
                       (or (projection/find-projection-for-path db (repo-file-list root) norm)
                           (err/raise :projection/unknown
                                      (str "no projection matches path `" norm "`")
                                      {:path norm})))
                _ (when (and (= false (get-in proj [:spec :edit-policy :allow-direct?]))
                             (not (:force? opts)))
                    (err/raise :projection/policy-denied
                               (str "direct write denied by `:edit-policy` on projection `" (:name proj) "` (pass {:force? true} to override)")
                               {:projection (:name proj) :path norm :edit-policy (get-in proj [:spec :edit-policy])}))
                _ (when-not (map? fields)
                    (err/raise :projection/bad-value
                               "write-projection! fields must be a map"
                               {:path norm :fields (pr-str fields)}))
                patch (into {} (map (fn [[k v]] [(str-key k) v])) (or fields {}))
                remove-keys (map str-key (or (:remove opts) []))
                base-src (cond
                           (string? (:base opts)) (:base opts)
                           :else (read-now norm))
                base-raw (if (string? base-src)
                           (->> (extract/extract-raw (get-in proj [:spec :template]) base-src)
                                (remove (fn [[_ v]] (or (nil? v) (= "" v))))
                                (into {}))
                           {})
                base-cleaned (reduce dissoc base-raw remove-keys)
                merged (reduce-kv (fn [m k v]
                                    (if (nil? v) (dissoc m k) (assoc m k v)))
                                  base-cleaned
                                  patch)
                new-text (projection/render db (:name proj) merged)
                save-res (guarded-save! @session-box reload-fn root norm
                                        {:content new-text
                                         :expected-hash (:expected-hash opts)
                                         :base (:base opts)})
                final-bytes (let [txt-now (or (read-now norm) new-text)]
                              (.getBytes txt-now "UTF-8"))]
            (assoc save-res
                   :written true
                   :projection (:name proj)
                   :content-hash (write-seen/content-hash final-bytes))))
        ;; The contribution log, kimun/contributions.edn: proposals and every
        ;; decision, in order (kimun.kernel.action.contributions).
        log-rel contributions-file
        read-events (fn [] (contributions/read-log (read-now log-rel) log-rel))
        log! (fn [events]
               (when (seq events)
                 (let [all (into (read-events) events)]
                   (guarded-save! @session-box nil root log-rel {:content (contributions/render all)})))
               events)
        log-hook-proposals! (fn [results]
                              ;; what :propose hooks proposed, unless that hook's
                              ;; proposal is already pending (a react that fires
                              ;; again does not repeat it)
                              (let [open (into #{} (map (juxt :id :by)) (contributions/pending (read-events)))
                                    at (author/now-iso)]
                                (log! (vec (distinct
                                            (for [r results
                                                  :when (= :proposed (:status r))
                                                  p (:propositions r)
                                                  :when (not (contains? open [(:id p) (:by p)]))]
                                              (contributions/event :proposed (assoc p :author-kind :hook :at at))))))))
        run-hook (fn [hook-name subject]
                   (let [s @session-box
                         db (current-db)
                         k (if (string? hook-name) hook-name (str hook-name))
                         hook (get-in db [:hooks k])
                         _ (when-not hook
                             (err/raise :action/unknown-hook (str "no hook named `" k "` is declared") {:hook k}))
                         res (hooks/run! db hook {:type :manual :subject subject} (hook-opts s root))]
                     (when-let [ops (seq (hooks/session-ops [res]))]
                       (ensure-writable! "run-hook")
                       (session/transact! s ops))
                     (log-hook-proposals! [res])
                     res))
        react (fn []
                (let [s @session-box
                      db (current-db)
                      cert (support/certainty (second (support-input)))
                      results (hooks/on-support db cert (hook-opts s root))]
                  (when-let [ops (seq (hooks/session-ops results))]
                    (ensure-writable! "react")
                    (session/transact! s ops))
                  (log-hook-proposals! results)
                  {:certainty cert :hooks results}))
        author-of (fn [by] (author/resolve-author by (into {} (System/getenv)) (str root) "kimun-sdk"))
        context-file (fn [ctx]
                       ;; the kimun/*.clj file whose ns is ctx, else the path that ns names
                       (or (first (filter #(= ctx (file-context % (read-now %))) (kimun-files root)))
                           (str (str/replace (str/replace ctx "." "/") "-" "_") ".clj")))
        target-context (fn [to]
                         (let [{:keys [rel]} (authoring/safe-project-path root to {:must-exist? false})]
                           (when-not (and (str/ends-with? rel ".clj") (str/starts-with? rel "kimun/"))
                             (err/raise :declare/bad-target "declaration target must be a *.clj file under kimun/" {:to rel}))
                           (file-context rel (read-now rel))))
        ;; Declares (r a b) of `p` in `to` as add-declaration! does, keeping what
        ;; lived only in the session (hooks' propositions, closing facts) across
        ;; the reload, and requiring the relation's context when it is another.
        declare-keeping! (fn [to p note extra-ops]
                           (let [db (current-db)
                                 tctx (target-context to)
                                 rctx (get-in (db/relations db) [(:r p) :context])
                                 kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                                             (-> q (dissoc :id :also-at) (assoc :op :assert))))
                                 res (add-declaration! root @session-box reload-fn to
                                                       (hooks/proposal-form (assoc p :context tctx))
                                                       (cond-> note
                                                         (and rctx (not= rctx tctx)) (assoc :require-context rctx)))]
                             (session/transact! @session-box (into kept extra-ops))
                             res))
        proposal-target (fn [p opts]
                          (or (:to opts)
                              (when (= :hook (:author-kind p))
                                (get-in (first (filter #(= (:by p) (hooks/origin %)) (db/hooks (current-db))))
                                        [:at :file]))
                              (when (:context p) (context-file (:context p)))
                              (err/raise :cli/usage (str "no file to declare proposal " (:id p) " in: give {:to \"kimun/….clj\"}")
                                         {:id (:id p)})))
        accept-proposal (fn [id opts]
                          (ensure-writable! "accept-proposal")
                          (let [p (contributions/proposal (read-events) id)
                                to (proposal-target p opts)
                                by (author-of (:by opts))
                                res (declare-keeping! to p {:by by :reason (str "accepted proposal " id)}
                                                      [(hooks/acceptance id by)])]
                            (log! [(contributions/event :accepted (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :at (author/now-iso)))])
                            (assoc res :accepted id :by by)))
        dismiss-proposal (fn [id reason opts]
                           (ensure-writable! "dismiss-proposal")
                           (let [p (contributions/proposal (read-events) id)
                                 by (author-of (:by opts))
                                 fact (hooks/dismissal id reason by)]
                             (session/transact! @session-box [fact])
                             (log! [(contributions/event :dismissed (assoc (select-keys p [:id :r :a :b :context])
                                                                         :by by :reason reason :at (author/now-iso)))])
                             {:dismissed id :by by :reason reason}))
        replace-proposal (fn [id replacement reason opts]
                           (ensure-writable! "replace-proposal")
                           (when-not (and (string? reason) (not (str/blank? reason)))
                             (err/raise :action/no-reason "replacing a proposal needs a reason" {:id id}))
                           (let [p (contributions/proposal (read-events) id)
                                 to (proposal-target p opts)
                                 by (author-of (:by opts))
                                 q (assoc (contributions/check-proposition (current-db) replacement)
                                          :context (target-context to))
                                 new-id (db/proposition-id host/host q)
                                 res (declare-keeping! to q {:by by :reason reason} [])]
                             (log! [(contributions/event :replaced (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :reason reason :replacement new-id
                                                                        :at (author/now-iso)))])
                             (assoc res :replaced id :replacement new-id :by by)))
        contribute! (fn [c opts]
                      (ensure-writable! "contribute!")
                      (let [db (current-db)
                            checked (contributions/check db c)
                            to (or (:to opts) default-contributions-target)
                            p (assoc checked :context (target-context to))
                            id (db/proposition-id host/host p)
                            {:keys [decision reason decided-by]} (hooks/decide db checked (hook-opts @session-box root))
                            ev (assoc p :id id :author-kind :model :at (author/now-iso)
                                      :decided-by decided-by :reason reason)]
                        (case decision
                          :accept (do (declare-keeping! to p {:by (:by p) :reason (:why p) :probability (:probability p)} [])
                                      (log! [(contributions/event :auto-accepted ev)]))
                          :propose (log! [(contributions/event :proposed ev)])
                          :discard (log! [(contributions/event :auto-discarded ev)]))
                        {:id id :decision decision :reason reason :decided-by decided-by}))
        correct! (fn [prop-id reason opts]
                   (ensure-writable! "correct!")
                   (when-not (and (string? reason) (not (str/blank? reason)))
                     (err/raise :action/no-reason "correcting a calculated proposition needs a reason" {:id prop-id}))
                   (let [raw (str prop-id)
                         id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                         db (current-db)
                         p (first (filter #(= id (:id %)) (:propositions db)))]
                     (when-not p
                       (err/raise :action/unknown-proposal (str "no proposition " (pr-str id)) {:id id}))
                     (when (not= :calculated (:how p))
                       (err/raise :action/not-calculated
                                  (str "only :calculated propositions can be corrected, got " (pr-str (:how p)))
                                  {:id id :how (:how p)}))
                     (let [to (or (:to opts) default-corrections-target)
                           tctx (target-context to)
                           {:keys [abs rel]} (authoring/safe-project-path root to {:must-exist? false})
                           by (author-of (:by opts))
                           kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                                       (-> q (dissoc :id :also-at) (assoc :op :assert))))
                           has-rel? (some #(and (= (str (or tctx (default-decl-context rel))) (:context %))
                                                (= "correction" (:name %)))
                                          (vals (:relations db)))
                           _ (when (or (not (fs/regular-file? abs)) (not has-rel?))
                               (add-declaration! root @session-box reload-fn rel
                                                 "(relation correction \"Marks a calculated proposition as rejected by a person.\" {:kind :annotation})"
                                                 {:context (or tctx (default-decl-context rel)) :by by}))
                           res (add-declaration! root @session-box reload-fn rel
                                                 (str "(correction prop:" id " " (pr-str reason) ")")
                                                 {:by by :reason reason})]
                       (when (seq kept)
                         (session/transact! @session-box kept))
                       (assoc res :corrected id :by by :reason reason))))
        ask-contributor! (fn [nm request]
                           (ensure-writable! "ask-contributor!")
                           (let [c (contrib/lookup contributors nm)
                                 answers (contributor/contribute c (contributor/check-request request))]
                             (when-not (sequential? answers)
                               (err/raise :action/bad-contributor
                                          (str "contributor `" nm "` must answer a sequence of contributions, got " (pr-str answers))
                                          {:name (str nm)}))
                             (mapv #(contribute! % {}) answers)))
        vocab-overlay (atom nil)
        ref-ctx {:file? (fn [rel]
                          (fs/regular-file? (:abs (authoring/safe-project-path root rel {:must-exist? false}))))
                 :members (fn [pattern] (props/members (str pattern) (repo-file-list root)))
                 :generated-paths (fn [] (map :path (:recipes (read-all-propositions root cache-opts))))
                 :load-vocab-db (fn [prefixes]
                                  (let [vs (or @vocab-overlay
                                               (let [s (session/open {:root root})]
                                                 (reset! vocab-overlay s)
                                                 s))]
                                    (doseq [p prefixes]
                                      (session/ensure-vocab! vs p))
                                    (:db (session/snapshot vs))))
                 :anchor-state (fn [path locator]
                                 (:status (first (declared-anchors/states
                                                  host/host
                                                  [{:id "resolve-ref" :r "resolve-ref" :at {:file "resolve-ref" :line 0}
                                                    :a {:anchor {:path path :locator locator}} :b {:term "resolve-ref"}}]
                                                  {:read-now read-now :languages languages/default}))))}]
    {'sdk-catalog
     (fn []
       {:repl repl/help-entries
        :sdk sdk-catalog-entries})

     'list-files
     (fn
       ([] (repo-file-list root))
       ([pattern]
        (props/members (str pattern) (repo-file-list root))))

     'read-file
     (fn [rel-path]
       (let [{:keys [abs rel kind]} (authoring/safe-project-path root rel-path {:must-exist? true})
             content (slurp (str abs))
             lines (str/split-lines content)]
         {:path rel
          :kind kind
          :content content
          :line-count (if (empty? content) 0 (count lines))}))

     'anchors anchors-fn

     'validate-shapes
     (fn
       ([] (rdf-shapes/validate-shapes host/host (current-db) (rdf-process/engine) {:read-now read-now}))
       ([shape-name]
        (rdf-shapes/validate-shapes host/host (current-db) (rdf-process/engine)
                                    {:read-now read-now :shape (when shape-name (str shape-name))})))

     'projection-rules
     (fn [proj-name]
       (projection/projection-rules (current-db) (str proj-name)))

     'projection-report
     (fn
       ([] (projection-report-fn nil))
       ([proj-name] (projection-report-fn proj-name)))

     'write-projection!
     (fn
       ([rel-path fields] (write-projection-fn rel-path fields {}))
       ([rel-path fields opts] (write-projection-fn rel-path fields (or opts {}))))

     'fields-remove!
     (fn
       ([rel-path remove-keys]
        (let [ks (if (coll? remove-keys) remove-keys [remove-keys])]
          (write-projection-fn rel-path {} {:remove ks})))
       ([rel-path remove-keys opts]
        (let [ks (if (coll? remove-keys) remove-keys [remove-keys])]
          (write-projection-fn rel-path {} (assoc (or opts {}) :remove ks)))))

     'scxml-machines
     (fn [] (scxml/machines (current-db)))

     'scxml-current-state
     (fn
       ([node]
        (let [db (current-db)]
          (first (keep (fn [mid]
                         (when-let [s (scxml/current-state db mid node)]
                           {:machine mid :state s}))
                       (scxml/machine-ids db)))))
       ([machine-id node]
        (scxml/current-state (current-db) machine-id node)))

     'scxml-transition
     (fn
       ([machine-id node event]
        (scxml/transition (current-db) machine-id node event {}))
       ([machine-id node event opts]
        (scxml/transition (current-db) machine-id node event (or opts {}))))

     'scxml-on-retract
     (fn
       ([machine-id node]
        (scxml/on-retract (current-db) machine-id node {}))
       ([machine-id node opts]
        (scxml/on-retract (current-db) machine-id node (or opts {}))))

     'scxml-undo
     (fn
       ([prop] (scxml/undo (current-db) prop nil))
       ([prop opts] (scxml/undo (current-db) prop opts)))

     'scxml-check-change
     (fn [before after]
       (scxml/check-changes before after))

     'pkg-new!
     (fn [opts]
       (ensure-writable! "pkg-new!")
       (ops-pkg/create-package! root (or opts {})))

     'check-types
     (fn []
       (let [db (current-db)
             base (typing/validate host/host db {:read-now read-now})]
         (if (fs/exists? (rdf-process/python-path))
           (assoc base :shacl (rdf-shapes/validate-shapes host/host db (rdf-process/engine) {:read-now read-now}))
           base)))

     'type-report
     (fn []
       (let [db (current-db)
             base (typing/validate host/host db {:read-now read-now})
             val-res (if (fs/exists? (rdf-process/python-path))
                       (assoc base :shacl (rdf-shapes/validate-shapes host/host db (rdf-process/engine) {:read-now read-now}))
                       base)]
         {:types (db/types db)
          :bindings (db/typed-nodes db)
          :validation val-res}))

     'compact-ast
     (fn
       ([rel-path]
        (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})]
          (ast-compact/compact-ast host/host rel (slurp (str abs)))))
       ([rel-path opts]
        (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})
              text (or (:text opts) (slurp (str abs)))]
          (ast-compact/compact-ast host/host rel text opts))))

     'infer-structure
     (fn [rel-path]
       (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})]
         (ast-compact/infer-structure host/host rel (slurp (str abs)))))

     'cluster-structures
     (fn [pattern]
       (let [paths (props/members (str pattern) (repo-file-list root))
             items (keep (fn [rel]
                           (when-let [t (read-now rel)]
                             {:path rel :text t}))
                         paths)]
         (ast-compact/cluster-structures host/host items)))

     'preview
     (fn
       ([] (let [{:keys [recipes propositions paths]} (read-all-propositions root)
                 ask-ctx {:propositions propositions :paths paths :read-now read-now}]
             (generate/preview host/host recipes ask-ctx {})))
       ([paths-arg]
        (let [{:keys [recipes propositions paths]} (read-all-propositions root)
              req (if (string? paths-arg) [paths-arg] (vec paths-arg))
              ask-ctx {:propositions propositions :paths paths :read-now read-now}]
          (generate/preview host/host recipes ask-ctx {:paths req}))))

     'graph-data
     (fn
       ([] (graph-from-db (current-db) {}))
       ([opts] (graph-from-db (current-db) (or opts {}))))

     'view-data
     (fn [x]
       (with-certainty (views/view-data (current-db) x {:exists? file-exists?})
         (support/certainty (second (support-input)))))

     'certainty
     (fn
       ([] (support/certainty (second (support-input))))
       ([node] (support/certainty (second (support-input)) node)))

     'consequences
     (fn
       ([] (apply support/consequences (support-input)))
       ([node] (let [[ps rows] (support-input)] (support/consequences ps rows node))))

     'reanchor!
     (fn [opts]
       (ensure-writable! "reanchor!")
       (let [{:keys [to form replaces]} (support/reanchor-form (first (support-input)) opts)
             by (author/resolve-author (:by opts) (into {} (System/getenv)) (str root) "kimun-sdk")]
         (assoc (add-declaration! root @session-box reload-fn to form {:by by :reason (:reason opts) :replaces replaces})
                :replaces replaces)))

     'notations
     (fn [] (notation/catalog (project-notations root)))

     'render-view
     (fn
       ([x] (let [vd (views/view-data (current-db) (if (symbol? x) (str x) x) {:default-edges "all"})]
              (notation/resolve-view vd (notation/notation (project-notations root)
                                                           (notation/default-id (:spec vd))))))
       ([x nid] (let [vd (views/view-data (current-db) (if (symbol? x) (str x) x) {:default-edges "all"})]
                  (notation/resolve-view vd (notation/notation (project-notations root) (str nid))))))

     'export-spec
     (fn [x nid]
       (let [[r opts] (exportable x nid)]
         (spec-export/view->yaml r opts)))

     'export-check
     (fn [x nid]
       (let [[r opts] (exportable x nid)]
         (spec-export/export-check r opts spec-read/read-spec)))

     'export-rdf
     (fn
       ([] (let [d (current-db)] (select-keys (rdf/compile-db d (rdf-opts d read-now {})) [:format :text :triples :lost])))
       ([opts] (let [d (current-db)] (select-keys (rdf/compile-db d (rdf-opts d read-now opts)) [:format :text :triples :lost]))))

     'export-rdf-check
     (fn
       ([] (let [d (current-db)] (rdf-check d (rdf-opts d read-now {}))))
       ([opts] (let [d (current-db)] (rdf-check d (rdf-opts d read-now opts)))))

     'semantic-health
     (fn [] (rdf-engine/health (rdf-process/engine)))

     'sparql
     (fn
       ([q] (rdf-sparql/query (current-db) q {}))
       ([q opts] (rdf-sparql/query (current-db) q (or opts {}))))

     'reason
     (fn
       ([] (let [_ (ensure-writable! "reason")
                 {:keys [ops result]} (rdf-reason/reason-ops host/host (current-db) (rdf-process/engine) {})]
             (when (seq ops) (session/transact! @session-box ops))
             result))
       ([opts] (let [_ (ensure-writable! "reason")
                     {:keys [ops result]} (rdf-reason/reason-ops host/host (current-db) (rdf-process/engine) (or opts {}))]
                 (when (seq ops) (session/transact! @session-box ops))
                 result)))

     'correct!
     (fn
       ([prop-id reason] (correct! prop-id reason {}))
       ([prop-id reason opts] (correct! prop-id reason (or opts {}))))

     'vocab-overlaps
     (fn
       ([] (rdf-overlaps/compute-overlaps {}))
       ([opts] (rdf-overlaps/compute-overlaps (or opts {}))))

     'pkg-check
     (fn
       ([] (pkg-resolver/check-project root {}))
       ([opts] (pkg-resolver/check-project root (or opts {}))))

     'graph-cycles
     (fn
       ([] (analysis/cycles (graph-db/db->graph (current-db))))
       ([opts] (let [{:keys [relation limit]} opts
                     rels (when relation [relation])]
                 (analysis/cycles (graph-db/db->graph (current-db))
                                  :relations rels
                                  :limit (or limit 20)))))

     'graph-neighborhood
     (fn
       ([id] (vec (sort (traversal/neighborhood-by-direction (graph-db/db->graph (current-db)) [(str id)] 1 "both"))))
       ([id opts]
        (let [{:keys [depth direction relations]} opts]
          (vec (sort (traversal/neighborhood-by-direction
                      (graph-db/db->graph (current-db))
                      [(str id)]
                      (or depth 1)
                      (or direction "both")
                      :types (when relations (set relations))))))))

     'graph-central
     (fn
       ([] (analysis/central (graph-db/db->graph (current-db))))
       ([opts]
        (let [{:keys [metric limit relation]} opts]
          (analysis/central (graph-db/db->graph (current-db))
                            :kind (or metric "pagerank")
                            :relations (when relation [relation])
                            :limit (or limit 20)))))

;; ---- graph analysis and text links (como-funciona.md §4 point 12)
     'members-under
     (fn [concept] (members-of/members-under (current-db) (str concept)))

     'graph-path
     (fn
       ([from to] (analysis/path-between (graph-db/db->graph (current-db)) (str from) (str to)))
       ([from to opts]
        (analysis/path-between (graph-db/db->graph (current-db)) (str from) (str to)
                               :relations (walked-relations opts)
                               :directed (boolean (:directed opts)))))

     'graph-order
     (fn
       ([] (analysis/layers (graph-db/db->graph (current-db))))
       ([opts] (analysis/layers (graph-db/db->graph (current-db)) :relations (walked-relations opts))))

     'graph-components
     (fn
       ([] (graph-components (graph-db/db->graph (current-db)) {}))
       ([opts] (graph-components (graph-db/db->graph (current-db)) (or opts {}))))

     'graph-similar
     (fn
       ([id] (analysis/similar-to (graph-db/db->graph (current-db)) (str id) :relations nil))
       ([id opts]
        (analysis/similar-to (graph-db/db->graph (current-db)) (str id)
                             :relations (walked-relations opts)
                             :limit (or (:limit opts) 10)
                             :node-types (some->> (:node-types opts) (mapv str)))))

     'links-recover
     (fn
       ([path] (recover-links root read-now (repo-file-list root) path {}))
       ([path opts] (recover-links root read-now (repo-file-list root) path (or opts {}))))

     'links-lint
     (fn
       ([] (lint-links read-now (repo-file-list root) "**/*.md"))
       ([pattern] (lint-links read-now (repo-file-list root) (str pattern))))

     'sections-find
     (fn
       ([query]
        (let [md-docs (keep (fn [p]
                              (when (or (str/ends-with? p ".md") (str/ends-with? p ".markdown"))
                                (when-let [t (read-now p)] {:path p :text t})))
                            (repo-file-list root))]
          (text-search/sections-find md-docs query {})))
       ([query opts]
        (let [md-docs (keep (fn [p]
                              (when (or (str/ends-with? p ".md") (str/ends-with? p ".markdown"))
                                (when-let [t (read-now p)] {:path p :text t})))
                            (repo-file-list root))]
          (text-search/sections-find md-docs query (or opts {})))))

     'text-search
     (fn
       ([query]
        (text-search/repo-text-search
         (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-file-list root))
         query {}))
       ([query opts]
        (text-search/repo-text-search
         (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-file-list root))
         query (or opts {}))))

     'corpus-rank
     (let [run-rank (fn [query opts]
                      (let [docs (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-file-list root))
                            props (:propositions (current-db))
                            neighbors (reduce (fn [m p]
                                                (let [pa (get-in p [:a :anchor :path])
                                                      pb (get-in p [:b :anchor :path])]
                                                  (if (and pa pb (not= pa pb))
                                                    (-> m
                                                        (update pa (fnil conj #{}) pb)
                                                        (update pb (fnil conj #{}) pa))
                                                    m)))
                                              {}
                                              props)]
                        (text-search/corpus-rank docs query (assoc (or opts {}) :graph-neighbors neighbors))))]
       (fn
         ([query] (run-rank query {}))
         ([query opts] (run-rank query opts))))
     ;; ---- end graph analysis and text links

     'decompose-doc decompose-fn

     'recompose-doc
     (fn [kind blocks]
       (authoring/recompose-document kind blocks))

     'write-file!
     (fn
       ([rel-path content] (write-file! rel-path content nil))
       ([rel-path content opts] (write-file! rel-path content opts)))

     'save-blocks!
     (fn
       ([rel-path blocks] (save-blocks! rel-path blocks nil))
       ([rel-path blocks opts] (save-blocks! rel-path blocks opts)))

     'author-structural-edit!
     (fn [rel-path op opts]
       (let [doc (decompose-fn rel-path)
             blocks (:blocks doc)
             edited (case op
                      :move (authoring/move-block blocks (:from-idx opts) (:to-idx opts))
                      :wrap (authoring/wrap-block blocks (:idx opts) opts)
                      :unwrap (authoring/unwrap-block blocks (:idx opts) opts)
                      :extract (authoring/extract-block blocks (:idx opts) opts)
                      (err/raise :author/invalid-op (str "unknown structural op: " (pr-str op)) {:op op}))]
         (save! "author-structural-edit!" rel-path {:blocks edited}
                {:expected-hash (or (:expected-hash opts) (:content-hash doc))
                 :base (:base opts)})))

     'propagation-plan
     (fn
       ([edited-path] (let [[ps rows] (support-input)]
                        (propagate/propagation-plan ps nil rows edited-path)))
       ([edited-path before-rows] (let [[ps rows] (support-input)]
                                    (propagate/propagation-plan ps before-rows rows edited-path))))

     'reversibility
     (fn [preview-entry]
       (generate/reversibility preview-entry))

     'writeback-plan
     (fn [preview-entry edited-blocks]
       (generate/writeback-plan read-now preview-entry edited-blocks))

     'diagram-amend-form
     (fn [prop action args]
       (case action
         :retract (amend/retract-form prop (:reason args) args)
         :redirect (amend/redirect-form prop args (:reason args))
         :retype (amend/retype-form prop (:relation args) (:reason args) args)
         :rename (amend/rename-form prop args (:reason args))
         (err/raise :amend/unknown-action (str "unknown amend action: " (pr-str action)) {:action action})))

     'declare-add!
     (fn
       ([to-file form]
        (ensure-writable! "declare-add!")
        (add-declaration! root @session-box reload-fn to-file form {}))
       ([to-file form opts]
        (ensure-writable! "declare-add!")
        (add-declaration! root @session-box reload-fn to-file form (or opts {}))))

     'generate!
     (fn
       ([] (run-generate! false))
       ([{:keys [check]}] (run-generate! check)))

     'save-many!
     (fn
       ([entries]
        (ensure-writable! "save-many!")
        (guarded-save-many! @session-box reload-fn root entries {}))
       ([entries opts]
        (ensure-writable! "save-many!")
        (guarded-save-many! @session-box reload-fn root entries (or opts {}))))

     'ref
     (fn [x]
       (if (string? x) (ref/parse x) (ref/render x)))

     'resolve-ref
     (fn [x]
       (resolve-reference (current-db) ref-ctx x))

     'hooks
     (fn []
       (mapv (fn [{:keys [name doc spec by context at]}]
               (merge {:name name :doc doc :by by :context context :at at}
                      (select-keys spec [:on :when :effect :scope :class :projection])))
             (db/hooks (current-db))))

     'policy-for
     (fn [target]
       (let [arg (cond
                   (map? target) target
                   (symbol? target) {:a target}
                   :else {:a (str target)})
             resolved (hooks/policy-for (current-db) arg)]
         (cond-> (dissoc resolved :hook)
           (:hook resolved) (assoc :hook (:name (:hook resolved))))))

     'declaration-errors
     (fn []
       (vec (or (:declaration-errors @(:state @session-box)) [])))

     'run-hook
     (fn
       ([hook-name] (run-hook hook-name nil))
       ([hook-name subject] (run-hook hook-name subject)))

     'react react

     'proposals
     (fn [] (contributions/pending (read-events)))

     'accept-proposal
     (fn
       ([id] (accept-proposal id nil))
       ([id opts] (accept-proposal id (or opts {}))))

     'dismiss-proposal
     (fn
       ([id reason] (dismiss-proposal id reason nil))
       ([id reason opts] (dismiss-proposal id reason (or opts {}))))

     'replace-proposal
     (fn
       ([id replacement reason] (replace-proposal id replacement reason {}))
       ([id replacement reason opts] (replace-proposal id replacement reason (or opts {}))))

     'contribute!
     (fn
       ([c] (contribute! c {}))
       ([c opts] (contribute! c (or opts {}))))

     'contribution-log
     (fn
       ([] (read-events))
       ([{:keys [by]}] (if (some? by) (contributions/for-author (read-events) by) (read-events))))

     'ask-contributor! ask-contributor!

     'reload!
     (fn []
       (ensure-writable! "reload!")
       (if reload-fn
         (reload-fn)
         (db/summary (current-db))))}))
