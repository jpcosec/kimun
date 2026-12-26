(ns kimun.notation.spec-export-test
  "Tests for `kimun.lib.notation.spec-export`: spec and node ids, the state,
   component, class and activity specs of drawn views (each YAML checked by
   `sldb notations validate` when sldb is on PATH), `export/unsupported`,
   the way back (`export-check`: the YAML read again by
   `kimun.lib.notation.spec-read` and compared with the view), and `export-spec`
   / `export-check` / `kimun view export` in a temporary project."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clj-yaml.core :as yaml]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.session.interface.session :as session]
            [kimun.notation.notation :as n]
            [kimun.notation.spec-export :as se]
            [kimun.views.interface.views :as views]
            [kimun.notation.spec-read :as spec-read]))

(defn- load-forms
  "The db of a session that loads `forms` as the declaration file of context `t`."
  [forms]
  (:db (session/snapshot
        (session/open {:sources [{:file "kimun/t.clj"
                                  :text (str/join "\n" (cons "(ns t)" (map pr-str forms)))}]}))))

(def ^:private fixture
  "A state machine `Machine` (a term) with two substates, a component
   `App` with `App.Api -calls-> App.Store`, classes `Shape.*` whose
   inheritance closes a cycle, and an activity `Flow.*` with a decision."
  (load-forms
        '[(relation transitions_to "A state goes to another.")
          (relation documents "A documents B.")
          (relation calls "A calls B.")
          (relation inheritance "A inherits from B.")
          (relation next "A goes to B.")
          (relation branch "A branches to B.")
          (assert-prop transitions_to Machine.Idle Machine.Running)
          (assert-prop transitions_to Machine.Running Machine.Idle)
          (assert-prop documents Machine Machine.Idle)
          (assert-prop calls App.Api App.Store)
          (assert-prop documents App App.Api)
          (assert-prop inheritance Shape.Circle Shape.Base)
          (assert-prop inheritance Shape.Base Shape.Circle)
          (assert-prop next Flow.Start Flow.Check)
          (assert-prop branch Flow.Check Flow.Ok)
          (assert-prop branch Flow.Check Flow.Fail)
          (assert-prop next Flow.Ok Flow.Done)]))

(defn- drawn [spec nid]
  (n/resolve-view (views/view-data fixture spec) (n/notation {} nid)))

(defn- err-of [f] (ex-data (try (f) (catch Exception e e))))

(defn- sldb-validates!
  "Writes `text` to a temp file and asserts `sldb notations validate` exits
   0 on it; prints a warning and skips when sldb is not on PATH."
  [label text]
  (if-let [sldb (fs/which "sldb")]
    (let [dir (fs/create-temp-dir {:prefix "kimun-spec-export-"})
          f (fs/path dir (str label ".yml"))]
      (try
        (spit (str f) text)
        (let [r (process/shell {:out :string :err :string :continue true} (str sldb) "notations" "validate" (str f))]
          (is (zero? (:exit r)) (str label ": " (:err r) (:out r))))
        (finally
          (fs/delete f)
          (fs/delete dir))))
    (println "WARNING: sldb is not on PATH; skipping `sldb notations validate` for" label)))

(deftest spec-and-node-ids
  (is (= "my-view-2" (se/spec-id "My View__2!")))
  (is (= "a-b" (se/spec-id "--a..b--")))
  (is (= "kimun-view" (se/spec-id nil)))
  (is (= "kimun-view" (se/spec-id "¿?")))
  (is (= {"a.b" "a_b" "a_b" "a_b_2" "a-b" "a_b_3" "9x" "_9x"}
         (se/node-ids ["a.b" "a_b" "a-b" "9x"]))))

(deftest state-spec-validates
  (let [r (drawn {:focus "Machine.Running" :depth 2} "statechart")
        m (se/view->spec r)
        text (se/view->yaml r)]
    (is (= {"id" "kimun-view" "title" "Machine.Running" "type" "state" "version" "1"}
           (dissoc m "data")) "no view name: kimun-view, titled by the focus label")
    (testing "the diagram's initial is the top-level ancestor of the focus"
      ;; `sldb`'s committed rule (`notations validate`): the one initial a state diagram
      ;; declares is the diagram's, so it must be a first-level state. `Machine.Running`
      ;; is contained by `Machine`, so the initial is `Machine`.
      (is (= "Machine" (get-in m ["data" "initial"]))))
    (is (= {"entity" "Machine.Running"
            "initial" "Machine"
            "states" [{"id" "Machine" "label" "Machine" "contains" ["Machine_Idle" "Machine_Running"]}
                      {"id" "Machine_Idle" "label" "Machine.Idle"}
                      {"id" "Machine_Running" "label" "Machine.Running"}]
            "transitions" [{"from" "Machine_Running" "to" "Machine_Idle" "on" "transitions_to"}
                           {"from" "Machine_Idle" "to" "Machine_Running" "on" "transitions_to"}]}
           (get m "data")))
    (testing "the YAML reads back as the same map, with `on` a string key and version a string"
      (is (str/includes? text "\"on\": \"transitions_to\""))
      (is (= m (yaml/parse-string text :keywords false))))
    (sldb-validates! "state" text)))

(deftest component-spec-validates
  (let [r (drawn {:hierarchy "App"} "component")
        m (se/view->spec r {:view "App Parts" :doc "The app."})]
    (is (= ["app-parts" "The app." "component"] [(m "id") (m "title") (m "type")]))
    (is (= {"nodes" {"App" {"label" "App" "kind" "core" "contains" ["App_Api" "App_Store"]}
                     "App_Api" {"label" "App.Api" "kind" "core"}
                     "App_Store" {"label" "App.Store" "kind" "core"}}
            "edges" [{"from" "App_Api" "to" "App_Store" "relation" "calls"}
                     {"from" "App" "to" "App_Api" "relation" "documents"}]}
           (get m "data")))
    (sldb-validates! "component" (se/view->yaml r))))

(deftest class-and-activity-specs-validate
  (let [r (drawn {:hierarchy "Shape"} "uml-class")
        m (se/view->spec r)]
    (is (= {"classes" {"Shape_Base" {"kind" "class" "label" "Shape.Base"}
                       "Shape_Circle" {"kind" "class" "label" "Shape.Circle"}}
            "relations" [{"from" "Shape_Circle" "to" "Shape_Base" "relation" "inheritance"}
                         {"from" "Shape_Base" "to" "Shape_Circle" "relation" "association" "label" "inheritance"}]}
           (get m "data")) "the inheritance that closes a cycle becomes an association")
    (sldb-validates! "class" (se/view->yaml r)))
  (let [r (drawn {:hierarchy "Flow"} "activity")
        m (se/view->spec r)]
    (is (= {"start" "Flow_Start"
            "end" "end"
            "steps" {"Flow_Check" {"label" "Flow.Check" "kind" "decision"
                                   "branches" {"branch" "Flow_Ok" "branch 2" "Flow_Fail"}}
                     "Flow_Done" {"label" "Flow.Done" "kind" "action" "next" "end"}
                     "Flow_Fail" {"label" "Flow.Fail" "kind" "action" "next" "end"}
                     "Flow_Ok" {"label" "Flow.Ok" "kind" "action" "next" "Flow_Done"}
                     "Flow_Start" {"label" "Flow.Start" "kind" "action" "next" "Flow_Check"}}}
           (get m "data")))
    (sldb-validates! "activity" (se/view->yaml r))))

(deftest export-check-reads-the-yaml-back-and-lists-what-it-lost
  (testing "a small statechart comes back with its states, substates and transitions"
    (let [{:keys [yaml projection]} (se/export-check (drawn {:hierarchy "Machine"} "statechart") {} spec-read/read-spec)]
      (is (str/includes? yaml "\"type\": \"state\""))
      (is (= {:rules "specIR state desde la notación statechart" :conserves :part :check :roundtrip
              :lost {:nodes [] :edges [] :skipped [["Machine" "t/documents" "Machine.Idle"]]}}
             projection) "`documents` is not a relation a statechart draws")))
  (testing "the repeated branch keys of an activity (`branch 2`) still name the relation"
    (is (= {:nodes [] :edges [] :skipped []}
           (get-in (se/export-check (drawn {:hierarchy "Flow"} "activity") {} spec-read/read-spec)
                   [:projection :lost]))))
  (testing "an inheritance turned association keeps its name as the label, and comes back"
    (is (= {:nodes [] :edges [] :skipped []}
           (get-in (se/export-check (drawn {:hierarchy "Shape"} "uml-class") {} spec-read/read-spec)
                   [:projection :lost]))))
  (testing "a class diagram has no containment: the nest links are listed as lost"
    (let [d (load-forms
                  '[(relation inheritance "A inherits from B.")
                    (relation documents "A documents B.")
                    (assert-prop inheritance Shape.Circle Shape.Base)
                    (assert-prop documents Shape Shape.Circle)])
          r (n/resolve-view (views/view-data d {:hierarchy "Shape"}) (n/notation {} "uml-class"))]
      (is (= {:nodes [] :edges [["Shape" "contains" "Shape.Base"] ["Shape" "contains" "Shape.Circle"]]
              :skipped [["Shape" "t/documents" "Shape.Circle"]]}
             (get-in (se/export-check r {} spec-read/read-spec) [:projection :lost])))
      (testing "and a node the spec does not name is lost too"
        (is (= ["Shape"] (:nodes (se/lost r (update (spec-read/read-spec (se/view->yaml r)) :nodes disj "Shape"))))))))
  (is (= :export/unreadable (:type (err-of #(spec-read/read-spec "- just\n- a list\n"))))))

(deftest a-relation-drawn-as-a-nest-is-kept-as-containment
  (let [r (drawn {:hierarchy "App"} "component")
        ;; a project notation may nest by its own relation, as `hasPart`
        renamed (update r :links (partial mapv #(cond-> % (= "nest" (:draw %)) (assoc :relation "t/hasPart" :relation_type "hasPart"))))]
    (is (some #(= "hasPart" (:relation_type %)) (:links renamed)))
    (is (= [] (:edges (se/lost renamed (spec-read/read-spec (se/view->yaml renamed))))))))

(deftest export-check-lists-the-relations-the-notation-did-not-draw
  (let [d (load-forms
           '[(relation submit "Sends it.")
             (relation approve "Accepts it.")
             (submit Draft Sent)
             (approve Sent Done)])
        checked (se/export-check (n/resolve-view (views/view-data d {:hierarchy "Draft"} {:default-edges "all"})
                                                 (n/notation {} "statechart"))
                                 {} spec-read/read-spec)]
    (testing "a view without relations of the graph loses nothing"
      (is (nil? (:loss checked)))
      (is (= {:nodes [] :edges [] :skipped []} (:lost checked)))
      (is (= checked (se/refuse-total-loss! checked))))))

(deftest a-relation-the-notation-does-not-draw-is-a-loss
  (let [dir (fs/create-temp-dir {:prefix "kimun-spec-export-"})
        run (fn [& argv] (:envelope (command/run (vec argv) {} (str dir) test-sdk/base)))
        machine "{:hierarchy \"Order\"}"
        dropped [["Order.Draft" "demo.order/approve" "Order.Done"] ["Order.Draft" "demo.order/submit" "Order.Sent"]]]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "order.clj"))
            (str "(ns demo.order)\n"
                 "(relation submit \"Sends it.\")\n"
                 "(relation approve \"Accepts it.\")\n"
                 "(relation transitions_to \"A state goes to another.\")\n"
                 "(submit Order.Draft Order.Sent)\n"
                 "(approve Order.Draft Order.Done)\n"
                 "(transitions_to Door.Open Door.Closed)\n"
                 "(submit Door.Closed Door.Open)\n"
                 "(submit Lamp.Off Lamp.On)\n"
                 "(approve Lamp.On Lamp.Off)\n"))
      (testing "export-check names the relations that never reached the spec, and does not fail"
        (let [env (run "eval" "--read-only" "--memory" "--" (str "(export-check " machine " \"statechart\")"))
              v (get-in env [:data :value])]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= dropped (sort (:skipped (:lost (:projection v))))))
          (is (true? (:total? (:loss v))))
          (is (some #(str/includes? % "keeps none of the relations") (:warnings env)))))
      (testing "view export fails, though the containment of the names is in the spec, and writes nothing"
        (let [env (run "view" "export" "--view" machine "--notation" "statechart" "--out" "order.yml" "--memory")]
          (is (= "export/all-relations-lost" (get-in env [:error :type])))
          (is (= 3 (:exit env)))
          (is (= dropped (sort (get-in env [:error :data :lost :skipped]))))
          (is (not (fs/exists? (fs/path dir "order.yml"))))))
      (testing "export-spec refuses it too"
        (is (= "export/all-relations-lost"
               (get-in (run "eval" "--read-only" "--memory" "--" (str "(export-spec " machine " \"statechart\")"))
                       [:error :type]))))
      (testing "losing only some is a warning, and the spec is one sldb accepts"
        (let [env (run "view" "export" "--view" "{:hierarchy \"Door\"}" "--notation" "statechart" "--memory")]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= [["Door.Closed" "demo.order/submit" "Door.Open"]] (get-in env [:data :projection :lost :skipped])))
          (is (some #(str/includes? % "`demo.order/submit`") (:warnings env)))))
      (testing "without losses there is no warning, and sldb accepts the spec"
        (let [env (run "view" "export" "--view" "{:hierarchy \"Lamp\"}" "--notation" "component" "--memory")]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= [] (:warnings env)))
          (sldb-validates! "lamp" (get-in env [:data :yaml]))))
      (finally
        (fs/delete-tree dir)))))

(deftest unsupported-notation
  (is (= {:type :export/unsupported :notation "mindmap"}
         (select-keys (err-of #(se/view->spec (drawn {:hierarchy "App"} "mindmap"))) [:type :notation]))))

(deftest export-spec-and-view-export-in-a-project
  (let [dir (fs/create-temp-dir {:prefix "kimun-spec-export-"})
        run (fn [& argv] (:envelope (command/run (vec argv) {} (str dir) test-sdk/base)))]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "states.clj"))
            (str "(ns demo.states)\n"
                 "(relation transitions_to \"A state goes to another.\")\n"
                 "(transitions_to Door.Open Door.Closed)\n"
                 "(def-view door \"The door.\" {:hierarchy \"Door\"})\n"
                 "(relation inheritance \"A class extends another.\")\n"
                 "(inheritance Shape.Circle Shape.Base)\n"
                 "(relation documents \"A whole documents a part.\")\n"
                 "(documents Shape Shape.Circle)\n"))
      (let [env (run "view" "export" "--view" "door" "--notation" "statechart" "--out" "out/door.yml" "--memory")
            out (fs/path dir "out" "door.yml")]
        (is (true? (:ok env)) (pr-str (:error env)))
        (is (= "out/door.yml" (get-in env [:data :out])))
        (testing "the CLI checks the way back, as the SDK `export-check` does"
          (is (= {:rules "specIR state desde la notación statechart" :conserves :part :check :roundtrip
                  :lost {:nodes [] :edges [] :skipped []}}
                 (get-in env [:data :projection]))))
        (let [m (yaml/parse-string (slurp (str out)) :keywords false)]
          (is (= ["door" "The door." "state"] [(m "id") (m "title") (m "type")]))
          (is (= [["Door_Open" "Door_Closed" "transitions_to"]]
                 (map (juxt #(% "from") #(% "to") #(% "on")) (get-in m ["data" "transitions"])))))
        (sldb-validates! "door" (slurp (str out))))
      (testing "an EDN spec, without --out, answers the YAML; the SDK gives the same string"
        (let [env (run "view" "export" "--view" "{:focus \"Door.Open\"}" "--notation" "component" "--memory")
              sdk (run "eval" "--read-only" "--memory" "--" "(export-spec {:focus \"Door.Open\"} \"component\")")]
          (is (str/starts-with? (get-in env [:data :yaml]) "\"id\": \"kimun-view\"\n\"title\": \"Door.Open\"\n"))
          (is (= (get-in env [:data :yaml]) (get-in sdk [:data :value])))
          (is (= :roundtrip (get-in env [:data :projection :check])))))
      (testing "what did not come back is listed in the CLI envelope"
        (is (= {:nodes [] :edges [["Shape" "contains" "Shape.Base"] ["Shape" "contains" "Shape.Circle"]]
                :skipped [["Shape" "demo.states/documents" "Shape.Circle"]]}
               (get-in (run "view" "export" "--view" "{:hierarchy \"Shape\"}" "--notation" "uml-class" "--memory")
                       [:data :projection :lost]))))
      (testing "export-check in the SDK gives the YAML and what came back"
        (let [v (get-in (run "eval" "--read-only" "--memory" "--" "(export-check \"door\" \"statechart\")") [:data :value])]
          (is (str/starts-with? (:yaml v) "\"id\": \"door\"\n"))
          (is (= {:rules "specIR state desde la notación statechart" :conserves :part :check :roundtrip
                  :lost {:nodes [] :edges [] :skipped []}}
                 (:projection v)))))
      (is (= "path/forbidden"
             (get-in (run "view" "export" "--view" "door" "--notation" "statechart" "--out" "../x.yml" "--memory")
                     [:error :type])))
      (is (not (fs/exists? (fs/path (fs/parent dir) "x.yml"))))
      (is (= "export/unsupported"
             (get-in (run "view" "export" "--view" "door" "--notation" "mindmap" "--memory") [:error :type])))
      (finally
        (fs/delete-tree dir)))))
