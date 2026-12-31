(ns kimun.session.sdk
  "SDK functions over what the live session holds, and the help of its forms."
  (:require [kimun.graph-store.interface :as graph-store]
            [kimun.kernel.interface.err :as err]))

(def help-entries
  "Catalog of supported S-expression forms a live session evaluates."
  [{:form "(def-relation r doc)" :doc "Define a relation with a non-empty docstring."}
   {:form "(assert-prop r a b)" :doc "Assert a proposition (symbols become terms)."}
   {:form "(def-type name spec)" :doc "Register a universal type specification."}
   {:form "(type-of target type-name)" :doc "Bind a node/term to a type and assert an isa proposition."}
   {:form "(def-plugin name spec)" :doc "Register a governed plugin descriptor."}
   {:form "(def-command plugin name spec)" :doc "Register a command descriptor under a plugin."}
   {:form "(def-view name doc spec)" :doc "Declare a view: a spec with exactly one of :focus, :query or :hierarchy."}
   {:form "(q pattern & inputs)" :doc "Query propositions by {:r :a :b :context :exact :as-of :standing}, by a non-empty vector of such maps joined on ?variables (a symbol starting with ? in :r, :a, :b or :context; the answer is one {:row {?var value} :propositions [p ...]} per distinct binding, with the propositions that support it), or by Datomic [:find ... :where ...]. A statement that is not in force today (or on the date :as-of, 2026-06-01) is still answered, with why under :not-in-force: it is deprecated, expired or replaced, not deleted and not false; see (not-in-force). With :standing true the answer keeps only what stands — no statement another one :replaces and none not in force — and its metadata says under :not-in-force how many were left out, each with why and what replaces it."}
   {:form "(d-q query & inputs)" :doc "Evaluate a Datomic Datalog query against the kernel DB."}
   {:form "(d-pull pattern eid)" :doc "Pull attributes of an entity ID or [:entity/id ...] lookup ref."}
   {:form "(d-schema)" :doc "Return Kimun's canonical Datomic-style schema map."}
   {:form "(about target [opts])" :doc "Inspect a term or {:proposition id}; with {:standing true} only what stands is answered, and :not-in-force in the answer says how many were left out, each with why and what replaces it."}
   {:form "(about-path path)" :doc "Inspect anchors, files patterns, generated paths, and sources for path."}
   {:form "(terms)" :doc "List all terms and implicit dotted ancestors."}
   {:form "(typed [opts])" :doc "List bound typed nodes, filtered by :type or :kind."}
   {:form "(types)" :doc "List registered universal type definitions."}
   {:form "(plugins)" :doc "List registered plugin descriptors."}
   {:form "(commands [plugin])" :doc "List registered command descriptors."}
   {:form "(relations)" :doc "List registered relations."}
   {:form "(views)" :doc "List declared views sorted by name."}
   {:form "(summary)" :doc "Return DB counts summary."}
   {:form "(publications)" :doc "List the publications of the project (each time kimun read it after its sources changed), oldest first."}
   {:form "(publication pub [opts])" :doc "What the project said at publication pub (its number, batch or commit): statements and the files each was read from."}
   {:form "(publication-diff from to [opts])" :doc "What changed between two publications: statements that appeared, disappeared, or gained or lost a source file."}
   {:form "(do f1 f2 ...)" :doc "Evaluate forms sequentially, threading DB state."}
   {:form "(help)" :doc "List the forms of the kernel (these). Every form: (sdk-catalog), or `kimun help forms` to read them one per line."}])

(def ^:private catalog
  [{:name "publications"
    :signature "(publications)"
    :category "publications"
    :read-only true
    :doc "List the publications of the project, oldest first: a publication is what kimun wrote in the database of the project each time it read it after its sources changed. Each is {:n :at :commit :batch}: its number in order from 1, when, the commit git was at, and its batch. They start when the database of the project was created."
    :example "(publications)"}
   {:name "publication"
    :signature "(publication pub) | (publication pub {:context c :about name})"
    :category "publications"
    :read-only true
    :doc "What the project said at publication pub, named by its number (1 is the first), its batch or the start of its commit: {:publication :statements :contexts}. A statement is {:statement :context :sources :declared-at :id}: the proposition as a declaration writes it, the files it was read from and the places a declaration says it. :context keeps one context; :about keeps what names a term, a relation or a file; with neither, only what was read from project files. :contexts counts every statement per context. An unknown name lists the publications there are."
    :example "(publication 2 {:context \"qa\"})"}
   {:name "publication-diff"
    :signature "(publication-diff from to) | (publication-diff from to {:context c :about name})"
    :category "publications"
    :read-only true
    :doc "What changed between two publications (named as in publication): {:from :to :files-changed :declarations-changed :appeared :disappeared :changed}. :appeared and :disappeared are the statements only the second or only the first says; :changed are the ones both say that gained or lost a source file or a place (:sources-gained :sources-lost :declared-at-gained :declared-at-lost); :files-changed are the files read whose content differs, which is what caused it."
    :example "(publication-diff 1 2)"}])

(defn- fns
  "The functions of the `session` group over the session context."
  [{:keys [session-box]}]
  (let [store (fn []
                (or (some-> @session-box :state deref :store)
                    (err/raise :publication/no-database
                               (str "the publications are in the database of the project, and this session keeps none: "
                                    "it runs in memory (`--memory`, `--no-reading`, or another process holds the database)")
                               {})))
        chosen #(select-keys (or % {}) [:context :about])]
    {'declaration-errors
     (fn []
       (vec (or (:declaration-errors @(:state @session-box)) [])))

     'publications
     (fn [] (graph-store/publications (store)))

     'publication
     (fn
       ([pub] (graph-store/said-at (store) pub {}))
       ([pub opts] (graph-store/said-at (store) pub (chosen opts))))

     'publication-diff
     (fn
       ([from to] (graph-store/changes-between (store) from to {}))
       ([from to opts] (graph-store/changes-between (store) from to (chosen opts))))}))

(def group
  "The `session` functions of the SDK: `{:name :catalog :fns}`; `declaration-errors` is
   not listed in `sdk-catalog`."
  {:name "session"
   :catalog catalog
   :fns fns})
