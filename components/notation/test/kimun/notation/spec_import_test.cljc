(ns kimun.notation.spec-import-test
  "Tests for `kimun.notation.spec-import`: a hand written `state` or
   `component` spec, declared and exported again, says the same, and what
   does not come back is in `:lost`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.notation.spec-diff :as sd]
            [kimun.notation.spec-import :as si]))

(def ^:private state-spec
  "id: state.quotation
title: Quotation State Machine
type: state
version: \"0.1\"
data:
  entity: Quotation
  initial: browsing
  states:
    - id: browsing
      label: Browsing
    - id: client_selected
      label: Client Selected
    - id: completed
      label: Completed
      final: true
  transitions:
    - from: browsing
      to: client_selected
      \"on\": select_client
    - from: client_selected
      to: completed
      event: complete
      guard: all validations passed
")

(def ^:private component-spec
  "id: component.quotation
title: Quotation Components
type: component
version: \"1\"
data:
  nodes:
    QuotationFlow:
      label: Quotation flow
      contains:
        - ClientSelection
        - Basket
    ClientSelection: {label: ClientSelection, kind: core}
    Basket: {label: Basket}
    Store: {label: Store, kind: boundary}
    Alone: {label: Alone, kind: database}
  edges:
    - from: QuotationFlow
      to: Store
      relation: reads_writes
      label: reads/writes
    - from: Basket
      to: Store
")

(defn- data
  "The `data` facts of a spec text, without the order of its lists."
  [text]
  (let [{:keys [diagram nodes edges]} (sd/facts (sd/parse text))]
    [(into {} (filter #(str/starts-with? (key %) "data.")) diagram)
     (set nodes)
     (set edges)]))

(defn- sldb-validates!
  "Writes `text` to a temp file and asserts `sldb notations validate` exits
   0 on it; prints a warning and skips when sldb is not on PATH."
  [label text]
  (if-let [sldb (fs/which "sldb")]
    (let [dir (fs/create-temp-dir {:prefix "kimun-spec-import-"})
          f (fs/path dir (str label ".yml"))]
      (try
        (spit (str f) text)
        (let [r (process/shell {:out :string :err :string :continue true} (str sldb) "notations" "validate" (str f))]
          (is (zero? (:exit r)) (str label ": " (:err r) (:out r))))
        (finally
          (fs/delete f)
          (fs/delete dir))))
    (println "WARNING: sldb is not on PATH; skipping `sldb notations validate` for" label)))

(defn- through-a-project
  "Imports each of the spec texts `texts` with the SDK, saves the declarations
   of all in one temporary project and answers, in order, `[data same?]`: the
   `data` of what `export-spec` says of its view there, which sldb must take,
   and whether `spec-diff` finds the data of the two the same."
  [& texts]
  (let [dir (fs/create-temp-dir {:prefix "kimun-spec-import-"})
        run (fn [form]
              (let [env (:envelope (command/run ["eval" "--read-only" "--memory" "--" form] {} (str dir) test-sdk/base))]
                (is (true? (:ok env)) (pr-str (:error env)))
                (get-in env [:data :value])))]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (let [imported (mapv #(run (pr-str (list 'import-spec %))) texts)]
        (doseq [{:keys [view] file-text :text} imported]
          (spit (str (fs/path dir "kimun" (str view ".clj"))) file-text))
        (vec (for [[text {:keys [view notation]}] (map vector texts imported)
                   :let [out (run (pr-str (list 'export-spec view notation)))
                         d (run (pr-str (list 'spec-diff text view notation)))]]
               (do (sldb-validates! view out)
                   [(data out)
                    (every? #(contains? #{"id" "version"} (:field %))
                            (concat (:changed d)
                                    (mapcat (fn [side] (mapcat val (side d))) [:only-in-spec :only-in-view])))]))))
      (finally
        (fs/delete-tree dir)))))

(deftest a-state-spec-comes-back
  (is (= [[(data state-spec) true]] (through-a-project state-spec)))
  (let [{:keys [view notation text forms lost]} (si/import-spec state-spec {:path "docs/quotation.yml"})]
    (is (= ["state-quotation" "statechart"] [view notation]))
    (is (some #{'(dcterms/source state.quotation "docs/quotation.yml")} forms))
    (testing "only the header is lost: the data is the same"
      (is (= [["changed" "id"] ["changed" "version"]] (map (juxt :what :field) lost))
          (pr-str lost)))
    (testing "the text imports to the same declarations again"
      (is (= text (:text (si/import-spec state-spec {:path "docs/quotation.yml"})))))))

(deftest a-component-spec-comes-back
  (is (= [[(data component-spec) true]] (through-a-project component-spec)))
  (let [{:keys [lost]} (si/import-spec component-spec {})]
    (is (= [["changed" "id"]] (map (juxt :what :field) lost)) (pr-str lost))))

(defn- machine-on
  "A state spec `id`, without `entity`, of two states every spec of the test
   repeats and a transition on `event`; a third state is named as a transition."
  [id event]
  (str "id: " id "\ntitle: " id "\ntype: state\nversion: \"1\"\ndata:\n  initial: waiting\n"
       "  states:\n    - {id: waiting, label: Waiting}\n    - {id: active, label: active}\n    - {id: t1, label: One}\n"
       "  transitions:\n    - {from: waiting, to: active, event: " event "}\n    - {from: active, to: t1, event: end}\n"))

(deftest two-specs-that-repeat-an-id-do-not-mix
  (testing "machines: each keeps its own transitions; the entity left out is the title"
    (let [[door pump] (map #(machine-on %1 %2) ["door" "pump"] ["open" "start"])
          back (through-a-project door pump)]
      (is (= [true true] (map second back)))
      (is (= [#{["waiting" "open" "active"] ["active" "end" "t1"]}
              #{["waiting" "start" "active"] ["active" "end" "t1"]}]
             (for [[[_ _ edges] _] back] (set (map first edges)))))
      (is (= [] (:lost (si/import-spec door {}))))))
  (testing "components: a shared id is a node of each, with its own kind and edges"
    (let [spec (fn [id kind relation]
                 (str "id: " id "\ntitle: " id "\ntype: component\nversion: \"1\"\ndata:\n  nodes:\n"
                      "    App: {label: App}\n    Store: {label: Store, kind: " kind "}\n"
                      "  edges:\n    - {from: App, to: Store, relation: " relation "}\n"))
          shop (spec "shop" "database" "reads")
          bank (spec "bank" "boundary" "writes")]
      (is (= [[(data shop) true] [(data bank) true]] (through-a-project shop bank))))))

(deftest the-view-of-a-component-needs-no-datalog
  (let [view (last (:forms (si/import-spec component-spec {})))]
    (is (= 'def-view (first view)))
    (is (= {:hierarchy "component.quotation.part" :limit 5} (last view)))))

(deftest what-does-not-come-back-is-told
  (let [spec (-> state-spec
                 (str/replace "label: Browsing" "label: Browsing\n      contains: [client_selected]")
                 (str/replace "event: complete" "event: complete\n      action: notify"))
        {:keys [lost]} (si/import-spec spec {})]
    (is (some #(= "action" (:field %)) lost) (pr-str lost))
    (testing "a composite state: the machine reader takes no state inside a state"
      (is (some #(= ["browsing" "contains" "client_selected"] (:value %)) lost) (pr-str lost))))
  (testing "ids that are no term, or repeated, are not guessed"
    (let [spec (str/replace component-spec "    Alone: {label: Alone, kind: database}" "    \"Not a name\": {label: x}\n    a-b: {label: a-b}")
          {:keys [lost]} (si/import-spec spec {})]
      (is (some #(and (= "node" (:what %)) (= "Not a name" (:value %))) lost) (pr-str lost))
      (is (some #(and (= "node" (:what %)) (= "a-b" (:value %))) lost) (pr-str lost)))))

(deftest what-cannot-be-imported
  (let [type-of-error (fn [text] (try (si/import-spec text {}) nil (catch Exception e (:type (ex-data e)))))]
    (is (= :export/unsupported (type-of-error "type: class\ndata: {}")))
    (is (= :export/unreadable (type-of-error "- a")))
    (is (= :export/unreadable (type-of-error (str/replace state-spec "initial: browsing" "initial: nowhere"))))))
