(ns kimun.sdk.compose-test
  "Tests of composing SDK groups."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.sdk.interface :as sdk]))

(def ^:private greet
  {:name "greet" :catalog [{:name "greet"}] :fns (fn [{:keys [root]}] {'greet (fn [] root)})})

(deftest compose-joins-the-groups-and-lists-only-their-catalog
  (let [fns ((sdk/compose [greet] ["repl"]) {:root "r"})
        answer ((get fns 'sdk-catalog))]
    (is (= "r" ((get fns 'greet))))
    (is (= ["repl"] (:repl answer)))
    (is (= ["sdk-catalog" "greet"] (mapv :name (:sdk answer))))))

(deftest a-repeated-name-is-rejected
  (let [err (fn [thunk] (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))]
    (is (= :sdk/duplicate-name (err #(sdk/compose [greet greet] []))))
    (is (= :sdk/duplicate-name
           (err #((sdk/compose [greet (assoc greet :catalog [])] []) {}))))))

(def ^:private graphs
  {:name "graphs"
   :catalog [{:name "export-rdf" :signature "(export-rdf)" :category "semantic" :read-only true
              :doc "Compile the session to Turtle. Same bytes for the same session." :example "(export-rdf)"}
             {:name "reason" :signature "(reason)" :category "semantic" :read-only false
              :doc "Run owlrl over the RDF export and assert what it infers." :example "(reason)"}
             {:name "grep" :signature "(grep pattern)" :category "files" :read-only true
              :doc "Search project file contents." :example "(grep \"x\")"}]
   :fns (fn [_] {'export-rdf (fn [] nil) 'reason (fn [] nil) 'grep (fn [_] nil)})})

(def ^:private kernel-forms
  [{:form "(q pattern)" :doc "Query propositions."} {:form "(help)" :doc "List the forms."}])

(deftest the-catalog-is-asked-by-category-or-by-word
  (let [catalog (get ((sdk/compose [graphs] kernel-forms) {}) 'sdk-catalog)
        names (fn [answer] [(mapv :form (:repl answer)) (mapv :name (:sdk answer))])]
    (is (= [["(q pattern)" "(help)"] ["sdk-catalog" "export-rdf" "reason" "grep"]] (names (catalog))))
    (testing "a category"
      (is (= [[] ["export-rdf" "reason"]] (names (catalog "semantic"))))
      (is (= [[] ["export-rdf" "reason"]] (names (catalog "Semantic"))))
      (is (= [["(q pattern)" "(help)"] []] (names (catalog "kernel")))))
    (testing "a word of the name, the signature or the description"
      (is (= [[] ["export-rdf" "reason"]] (names (catalog "rdf"))))
      (is (= [["(q pattern)"] []] (names (catalog "propositions"))))
      (is (= [[] []] (names (catalog "zzz")))))
    (testing "nothing asked is everything"
      (is (= (catalog) (catalog ""))))))

(deftest the-catalog-reads-one-form-per-line
  (let [catalog (get ((sdk/compose [graphs] kernel-forms) {}) 'sdk-catalog)
        whole (str/split-lines (sdk/catalog-text (catalog) nil))
        of-rdf (sdk/catalog-text (catalog "rdf") "rdf")]
    (testing "every form, under its category, with the first sentence of what it does"
      (is (some #{"6 forms; categories: kernel 2 · meta 1 · semantic 2 · files 1"} whole))
      (is (some #{"  (export-rdf)   Compile the session to Turtle."} whole))
      (is (some #{"  (reason) (w)   Run owlrl over the RDF export and assert what it infers."} whole) "a form that writes is marked")
      (is (= ["kernel" "  (q pattern)   Query propositions." "  (help)   List the forms."]
             (take 3 (drop-while #(not= "kernel" %) whole))))
      (is (some #(str/includes? % "kimun help forms WORD") whole) "how to ask for less"))
    (testing "what a word keeps, with the whole description and an example"
      (is (str/includes? of-rdf "2 forms for `rdf`:"))
      (is (str/includes? of-rdf "      Compile the session to Turtle. Same bytes for the same session."))
      (is (str/includes? of-rdf "      e.g. (export-rdf)"))
      (is (not (str/includes? of-rdf "(grep"))))
    (testing "a word nothing mentions says so"
      (is (str/includes? (sdk/catalog-text (catalog "zzz") "zzz") "no form of eval is in a category `zzz` or mentions it")))))
