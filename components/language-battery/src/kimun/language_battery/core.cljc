(ns kimun.language-battery.core
  "The battery of formal languages (docs/v2/drafts/bateria-lenguajes-formales.md): for each
   of the ten languages and each of the three levels, what happened in this run. A level
   whose case runs answers by its checks (`kimun.language-battery.outcome`); the others say
   why no case runs, from `kimun/battery/languages.edn`. Nothing is stored."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.owlrl :as owlrl]
            [kimun.language-battery.rdf :as rdf]
            [kimun.language-battery.shacl :as shacl]
            [kimun.language-battery.skos :as skos]
            [kimun.language-battery.sparql :as sparql]
            [kimun.language-battery.translate :as translate]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def cases
  "Namespace of the id of a case (`:rdf/represents` → \"rdf\") → the function that runs it:
   `(fn [engine-and-health opts])` → `{level [check …]}`."
  {"rdf" rdf/run
   "skos" skos/run
   "sparql" sparql/run
   "shacl" shacl/run
   "owlrl" owlrl/run})

(def ^:private results
  "The outcomes of EARL a row may have, in the order the summary counts them."
  ["passed" "failed" "cantTell" "inapplicable" "untested"])

(defn manifest
  "The languages, the levels and what each level does: `kimun/battery/languages.edn`."
  []
  (edn/read-string (translate/resource-text "languages.edn")))

(defn language-names
  "The names of the languages of the battery, in its order."
  []
  (mapv :name (:languages (manifest))))

(defn- engine-health
  "`{:en engine :health versions}` of the reference implementations, or `{:unavailable
   message}` when they do not start."
  []
  (try
    (let [en (semantic/engine)]
      {:en en :health (semantic/health en)})
    (catch Exception e
      {:unavailable (str "the reference implementations (rdflib, owlrl, pyshacl, pyoxigraph: the semantic adapter) did not start: "
                         (ex-message e))})))

(defn- row
  "The row of `level` of `language`. `ran` answers the checks of a case by its id, or
   `{:unavailable message}`; `missing` says each node of the plan in words."
  [language {:keys [level name]} ran missing]
  (let [{:keys [runs result why needs delegated]} (get-in language [:levels level])
        base (cond-> {:language (:name language) :level level :level-name name :case-node (:case-node language)}
               delegated (assoc :delegated delegated))]
    (if-not runs
      (cond-> (assoc base :result result :why why)
        (seq needs) (assoc :needs needs :missing-first (mapv #(get missing % %) needs)))
      (let [answer (ran runs)]
        (if-let [message (:unavailable answer)]
          (assoc base :result "cantTell" :why message :checks [])
          (let [checks (get answer level)]
            (merge base (outcome/of-checks checks) {:checks checks})))))))

(defn run
  "Runs the battery and returns `{:battery :design :plan :levels :oracles :rows :summary}`:
   one row per language and level, `{:language :level :level-name :result :why :case-node
   :needs? :missing-first? :delegated? :checks?}`, `:missing-first` saying in words what each
   node of `:needs` is. `opts`: `:languages` names (any case) to keep only those,
   and `:cases` `{\"rdf\" opts …}` passed to each case (the controls of the tests)."
  ([] (run {}))
  ([opts]
   (let [{:keys [levels languages design plan missing]} (manifest)
         wanted (set (map str/lower-case (:languages opts)))
         kept (if (seq wanted) (filter #(wanted (str/lower-case (:name %))) languages) languages)
         needed (set (for [l kept [_ v] (:levels l) :when (:runs v)] (namespace (:runs v))))
         {:keys [unavailable] :as engine} (if (seq needed) (engine-health) {})
         answers (into {} (for [k needed]
                            [k (if unavailable
                                 {:unavailable unavailable}
                                 (try ((cases k) engine (get-in opts [:cases k]))
                                      (catch Exception e
                                        {:unavailable (str "the case could not start: " (ex-message e))})))]))
         rows (vec (for [l kept lv levels] (row l lv #(get answers (namespace %)) missing)))]
     {:battery "formal languages"
      :design design
      :plan plan
      :levels levels
      :languages (mapv #(select-keys % [:name :tests :oracle :case-node]) kept)
      :oracles (if unavailable
                 {:unavailable unavailable}
                 (select-keys (:health engine) [:rdflib :owlrl :pyoxigraph :pyshacl :python]))
      :rows rows
      :summary (into {} (for [r results] [r (count (filter #(= r (:result %)) rows))]))})))
