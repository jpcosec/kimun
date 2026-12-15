(ns kimun.ops.sdk.types
  "Typing and structure operations of the Kernel SDK: type checks and reports, compact ASTs, structure inference and clustering."
  (:require [babashka.fs :as fs]
            [kimun.graph.interface.db :as db]
            [kimun.ports.interface.default :as host]
            [kimun.analysis.interface.ast-compact :as ast-compact]
            [kimun.declare.interface.authoring :as authoring]
            [kimun.declare.interface.propositions :as props]
            [kimun.rdf.interface.process :as rdf-process]
            [kimun.rdf.interface.shapes :as rdf-shapes]
            [kimun.typing.interface.typing :as typing]
            [kimun.ops.grammar :as grammar]))

(defn fns
  "The `types` entries of the SDK map (`kimun.ops.sdk/make-sdk-fns`). `ctx` holds the
   project `:root`, `:current-db` (live db thunk), `:read-now`, `:ensure-writable!`,
   `:session-box` and `:repo-files` (project file list thunk)."
  [{:keys [root current-db read-now ensure-writable! session-box repo-files]}]
  (let [_ nil]
    {'check-types
     (fn []
       (let [db (current-db)
             base (typing/validate host/host db {:read-now read-now})]
         (if (fs/exists? (rdf-process/python-path))
           (assoc base :shacl (rdf-shapes/validate-shapes host/host db (rdf-process/engine) {:read-now read-now :grammar-db (grammar/grammar-db)}))
           base)))

     'type-report
     (fn []
       (let [db (current-db)
             base (typing/validate host/host db {:read-now read-now})
             val-res (if (fs/exists? (rdf-process/python-path))
                       (assoc base :shacl (rdf-shapes/validate-shapes host/host db (rdf-process/engine) {:read-now read-now :grammar-db (grammar/grammar-db)}))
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
       (let [paths (props/members (str pattern) (repo-files))
             items (keep (fn [rel]
                           (when-let [t (read-now rel)]
                             {:path rel :text t}))
                         paths)]
         (ast-compact/cluster-structures host/host items)))}))
