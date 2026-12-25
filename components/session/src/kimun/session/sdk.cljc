(ns kimun.session.sdk
  "SDK functions over what the live session holds, and the help of its forms.")

(def help-entries
  "Catalog of supported S-expression forms a live session evaluates."
  [{:form "(def-relation r doc)" :doc "Define a relation with a non-empty docstring."}
   {:form "(assert-prop r a b)" :doc "Assert a proposition (symbols become terms)."}
   {:form "(def-type name spec)" :doc "Register a universal type specification."}
   {:form "(type-of target type-name)" :doc "Bind a node/term to a type and assert an isa proposition."}
   {:form "(def-plugin name spec)" :doc "Register a governed plugin descriptor."}
   {:form "(def-command plugin name spec)" :doc "Register a command descriptor under a plugin."}
   {:form "(def-view name doc spec)" :doc "Declare a view: a spec with exactly one of :focus, :query or :hierarchy."}
   {:form "(q pattern & inputs)" :doc "Query propositions by {:r :a :b :context :exact} or Datomic [:find ... :where ...]."}
   {:form "(d-q query & inputs)" :doc "Evaluate a Datomic Datalog query against the kernel DB."}
   {:form "(d-pull pattern eid)" :doc "Pull attributes of an entity ID or [:entity/id ...] lookup ref."}
   {:form "(d-schema)" :doc "Return Kimun's canonical Datomic-style schema map."}
   {:form "(about target [opts])" :doc "Inspect a term or {:proposition id}."}
   {:form "(about-path path)" :doc "Inspect anchors, files patterns, generated paths, and sources for path."}
   {:form "(terms)" :doc "List all terms and implicit dotted ancestors."}
   {:form "(typed [opts])" :doc "List bound typed nodes, filtered by :type or :kind."}
   {:form "(types)" :doc "List registered universal type definitions."}
   {:form "(plugins)" :doc "List registered plugin descriptors."}
   {:form "(commands [plugin])" :doc "List registered command descriptors."}
   {:form "(relations)" :doc "List registered relations."}
   {:form "(views)" :doc "List declared views sorted by name."}
   {:form "(summary)" :doc "Return DB counts summary."}
   {:form "(do f1 f2 ...)" :doc "Evaluate forms sequentially, threading DB state."}
   {:form "(help)" :doc "List available REPL forms."}])

(defn- fns
  "The functions of the `session` group over the session context."
  [{:keys [session-box]}]
  {'declaration-errors
   (fn []
     (vec (or (:declaration-errors @(:state @session-box)) [])))})

(def group
  "The `session` functions of the SDK: `{:name :catalog :fns}`. Not listed in `sdk-catalog`."
  {:name "session"
   :catalog []
   :fns fns})
