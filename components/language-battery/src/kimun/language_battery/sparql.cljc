(ns kimun.language-battery.sparql
  "The SPARQL case of the battery (docs/v2/drafts/bateria-lenguajes-formales.md §4.3), level
   3: each question is asked in SPARQL to pyoxigraph, over the RDF export of the data, and
   in Datalog to kimun's own engine, over the same data; the two answers are compared as
   multisets of rows. Sending the SPARQL to pyoxigraph is what `kimun sparql` does and is
   not what is measured: the Datalog side is."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.graph-query.interface :as graph-query]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.translate :as translate]
            [kimun.session.interface.session :as session]
            [kimun.sparql.interface.sparql :as sparql]))

(defn- data-db
  "The db of a session that read the declaration `files` of the case."
  [files]
  (let [sess (session/open {:sources (mapv (fn [f] {:file (str "kimun/" f) :text (translate/resource-text (str "sparql/" f))}) files)})]
    (try
      (:db (session/snapshot sess))
      (finally (session/close! sess)))))

(defn- plain
  "A value of an answer of `kimun.sparql.interface.sparql/query`, as Datalog shows the same thing: a context by its name."
  [v]
  (if (and (map? v) (= :context (:kind v))) (:name v) v))

(defn- sparql-rows
  "`{:rows [[v …]] :engine name}` of SPARQL `query` over `db`, a row in the order of its
   SELECT, nil where a variable is not bound."
  [en db query]
  (let [r (sparql/query db query {:engine en})]
    {:engine (get-in r [:looked :engine])
     :rows (mapv (fn [row] (mapv #(plain (get row (keyword %))) (:vars r))) (:rows r))}))

(defn- shown
  "The multiset `rows` as text: each distinct row once, with ×n when it comes n times."
  [rows]
  (if (empty? rows)
    "no rows"
    (str/join " " (for [[row n] (sort-by (comp pr-str key) (frequencies rows))]
                    (str (pr-str row) (when (< 1 n) (str "×" n)))))))

(defn- compare-query
  "The check of question `q`: its SPARQL to pyoxigraph and its Datalog to the engine
   (`ask`, the function of `kimun.graph-query.interface/with-db`), compared as multisets."
  [en db ask {:keys [sparql datalog rules missing]}]
  (let [{:keys [rows engine]} (sparql-rows en db sparql)
        answer (try
                 {:rows (mapv vec (apply ask datalog (when rules [rules])))}
                 (catch clojure.lang.ExceptionInfo e
                   (if (= "datalog" (namespace (or (:type (ex-data e)) :none/none)))
                     {:refused (ex-message e)}
                     (throw e))))
        base {:oracle engine :sparql sparql :datalog (pr-str datalog) :pyoxigraph rows}]
    (if-let [refused (:refused answer)]
      (merge base {:ok false
                   :engine-refused refused
                   :found (str "the engine refuses the query (" refused ")"
                               (when missing (str "; missing: " missing)))})
      (let [mine (:rows answer)
            same? (= (frequencies rows) (frequencies mine))]
        (merge base {:ok same?
                     :engine mine
                     :same-as-sets (= (set rows) (set mine))
                     :found (if same?
                              (str "the same " (count rows) (if (= 1 (count rows)) " row" " rows") " from both: " (shown rows))
                              (str "pyoxigraph answers " (shown rows) " and the engine " (shown mine)
                                   (if (= (set rows) (set mine)) " (the same rows, counted differently)" "")
                                   (when missing (str "; missing: " missing))))})))))

(defn run
  "The checks of the SPARQL case, `{3 [...]}`, one per question of the case, made with the
   semantic engine `en`. `opts`: `:queries` other questions in place of the ones of the
   case (for the controls of the tests)."
  [{:keys [en]} opts]
  (let [case-edn (edn/read-string (translate/resource-text "sparql/queries.edn"))
        queries (or (:queries opts) (:queries case-edn))
        db (delay (data-db (:data case-edn)))
        checks (fn [ask]
                 (mapv (fn [q] (outcome/check (:id q) (:operator q) #(compare-query en @db ask q))) queries))]
    {3 (try
         (graph-query/with-db @db checks)
         (catch Exception e
           ;; the data or the engine could not be opened: no question was asked
           (checks (fn [& _] (throw e)))))}))
