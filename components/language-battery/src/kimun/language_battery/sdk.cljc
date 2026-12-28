(ns kimun.language-battery.sdk
  "The battery of formal languages in the SDK: `language-battery`."
  (:require [kimun.language-battery.core :as core]
            [kimun.language-battery.report :as report]))

(def ^:private catalog
  [{:name "language-battery"
    :signature "(language-battery) | (language-battery {:languages [\"RDF\" \"SPARQL\"]})"
    :category "semantic"
    :read-only true
    :doc "Run the battery of formal languages (RDF, SKOS, SPARQL, SHACL, OWL RL, SCXML, Prolog, ELIZA, Lisp, SHRDLU): per language and level (1 represents: the case is written as propositions; 2 conserves: it comes back unchanged; 3 runs alike: kimun's own engine answers what the reference implementation answers) one EARL outcome. It brings its own cases and does not read the project. Returns {:rows [{:language :level :level-name :result \"passed\"|\"failed\"|\"cantTell\"|\"inapplicable\"|\"untested\" :why :needs [nodes of the plan of kimun] :missing-first [what each of them is, in words] :delegated :checks [{:id :says :ok :found :oracle}]}] :summary :oracles :levels :report text}. A row is passed only when every check ran against its reference implementation (rdflib, owlrl, pyshacl, pyoxigraph) in this call; what kimun does by sending the case to that implementation is :delegated, never passed. :why of a failed row is one line where what each check found is cut at 120 characters; :checks has it whole, and so does :report. `kimun languages --format text` prints :report."
    :example "(language-battery {:languages [\"SPARQL\"]})"}])

(defn- fns
  "The functions of the `language-battery` group; they do not read the session."
  [_]
  (let [answer (fn [opts] (let [a (core/run (select-keys opts [:languages]))] (assoc a :report (report/text a))))]
    {'language-battery
     (fn
       ([] (answer {}))
       ([opts] (answer (or opts {}))))}))

(def group
  "The `language-battery` functions of the SDK: `{:name :catalog :fns}`."
  {:name "language-battery"
   :catalog catalog
   :fns fns})
