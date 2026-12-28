(ns kimun.language-battery.skos
  "The SKOS case of the battery (docs/v2/drafts/bateria-lenguajes-formales.md §4.2), levels
   1 and 2: a concept scheme goes to propositions and comes back; rdflib says whether it is
   the same graph, and owlrl with the SKOS ontology says whether it still means the same:
   that broader was not flattened into its transitive closure."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.translate :as translate]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(defn- reading
  "The scheme `text` taken to propositions and back: its statements as rdflib reads them,
   the context the compiler wrote (through `spoil`), the db and the Turtle that comes back."
  [en text case-edn spoil]
  (let [triples (translate/graph-triples en text)
        contexts (translate/->propositions triples case-edn)
        db (translate/read-db (map #(update % :text spoil) contexts))]
    {:text text
     :triples triples
     :contexts contexts
     :db db
     :back (translate/export db (map :context contexts) :turtle)}))

(defn- all-written
  "The check that every statement of the scheme became a proposition."
  [{:keys [triples contexts]} oracle]
  (let [lost (mapcat :lost contexts)
        written (reduce + (map :propositions contexts))
        n (count triples)]
    {:ok (and (empty? lost) (= n written))
     :oracle oracle
     :expected n
     :got written
     :lost (mapv #(dissoc % :triple) lost)
     :found (str written " of " n " statements written as propositions"
                 (when (seq lost)
                   (str "; " (count lost) " left out: "
                        (str/join "; " (for [[what k] (sort-by key (frequencies (map :what lost)))]
                                         (str k " " (subs (str what) 1)))))))}))

(defn- labels-keep-language
  "The check that each label with a language is a proposition whose value keeps the text
   and the language apart."
  [{:keys [triples contexts db]} oracle]
  (let [tagged (set (for [{:keys [o]} triples :when (:lang o)] [(:literal o) (:lang o)]))
        in? (set (map :context contexts))
        kept (set (for [p (:propositions db)
                        :let [b (:b p)]
                        :when (and (in? (:context p)) (map? b) (:lang b))]
                    [(:literal b) (:lang b)]))]
    {:ok (and (seq tagged) (= tagged kept))
     :oracle oracle
     :expected (count tagged)
     :got (count (set/intersection tagged kept))
     :found (str (count (set/intersection tagged kept)) " of " (count tagged)
                 " labels with a language are propositions that keep text and language apart")}))

(defn- same-graph
  "The check that the Turtle that comes back is the scheme, for rdflib."
  [en {:keys [text back]} oracle]
  (let [r (semantic/isomorphic en {:text (:text back) :format :turtle} {:text text :format :turtle})]
    {:ok (true? (:isomorphic r))
     :oracle oracle
     :only-back (:only-a r)
     :only-scheme (:only-b r)
     :found (if (:isomorphic r)
              "the Turtle that comes back is isomorphic to the scheme"
              (str "not isomorphic: " (count (:only-b r)) " statements of the scheme are missing and "
                   (count (:only-a r)) " came back that it does not have"
                   (when-let [l (first (:only-b r))] (str "; missing, for one: " l))
                   (when-let [l (first (:only-a r))] (str "; added, for one: " l))))}))

(defn- nt-line
  "`[s p o]` IRIs as the N-Triples line owlrl's answer would hold."
  [[s p o]]
  (str "<" s "> <" p "> <" o "> ."))

(defn- deductions
  "What owlrl deduces from the Turtle `text` and the SKOS ontology: the lines of its answer
   that name no blank node, as a set, and the statements of `text` as N-Triples."
  [en text ontology-nt]
  (let [stated (:text (semantic/serialize en text :turtle :nt))
        r (semantic/reason en {:text (str ontology-nt "\n" stated) :format :nt} :owlrl)]
    {:engine (:engine r)
     :stated (set (map str/trim (remove str/blank? (str/split-lines stated))))
     :inferred (set (remove #(str/includes? % "_:") (remove str/blank? (str/split-lines (:inferred r)))))}))

(defn- broader-stays-broader
  "The control of the design: after the round trip owlrl still deduces what SKOS says
   follows (the transitive closure, the inverse, the symmetry) and still does not deduce,
   nor finds stated, what does not: broader is not transitive."
  [en {:keys [text back]} case-edn]
  (let [ontology-nt (:text (semantic/serialize en (slurp (io/resource (:ontology case-edn))) :xml :nt))
        source (deductions en text ontology-nt)
        returned (deductions en (:text back) ontology-nt)
        wanted (map nt-line (:deduced case-edn))
        unwanted (map nt-line (:not-deduced case-edn))
        missing (remove (:inferred returned) wanted)
        flattened (filter #(or ((:inferred returned) %) ((:stated returned) %)) unwanted)
        same? (= (:inferred source) (:inferred returned))]
    {:ok (and (empty? missing) (empty? flattened) same?)
     :oracle (str (:engine returned) " with the SKOS ontology")
     :expected {:deduced (vec wanted) :not-deduced (vec unwanted)}
     :got {:missing (vec missing) :flattened (vec flattened) :same-deductions-as-the-scheme same?}
     :found (cond
              (seq flattened) (str "broader was flattened: what came back states or implies " (first flattened))
              (seq missing) (str "what came back no longer implies " (first missing))
              (not same?) (str "owlrl deduces " (count (:inferred returned)) " statements from what came back and "
                               (count (:inferred source)) " from the scheme")
              :else (str "from what came back owlrl deduces the same " (count (:inferred returned))
                         " statements as from the scheme: a broaderTransitive c, b narrower a and x exactMatch c among them, and not a broader c"))}))

(defn run
  "The checks of the SKOS case by level, `{1 [...] 2 [...]}`, made with the semantic engine
   `en`, whose versions are `health`. `opts`: `:scheme` another Turtle in place of the one
   of the case and `:spoil` a function of the declarations applied before they are read
   back (both for the controls of the tests)."
  [{:keys [en health]} opts]
  (let [case-edn (edn/read-string (translate/resource-text "skos/case.edn"))
        text (or (:scheme opts) (translate/resource-text (str "skos/" (:scheme case-edn))))
        rdflib (str "rdflib " (:rdflib health))
        r (delay (reading en text case-edn (or (:spoil opts) identity)))]
    {1 [(outcome/check "all written" "every statement of the scheme becomes a proposition, none left out"
                       #(all-written @r (str rdflib " (it reads the scheme)")))
        (outcome/check "labels" "the labels keep their language"
                       #(labels-keep-language @r (str rdflib " (it reads the scheme)")))]
     2 [(outcome/check "same graph" "scheme → propositions → Turtle is isomorphic to the scheme"
                       #(same-graph en @r (str rdflib " (isomorphic)")))
        (outcome/check "broader stays broader" "control: what comes back means the same: the closure, the inverse and the symmetry follow, and broader is not made transitive"
                       #(broader-stays-broader en @r case-edn))]}))
