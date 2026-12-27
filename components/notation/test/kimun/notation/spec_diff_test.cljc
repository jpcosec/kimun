(ns kimun.notation.spec-diff-test
  "Tests for `kimun.notation.spec-diff` and the SDK `spec-diff`: a spec just
   exported differs in nothing, for the four types and a state machine, and
   what is added, removed or changed on either side is named there."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.notation.spec-diff :as sd]
            [kimun.test-sdk.interface :as test-sdk]))

(def ^:private declarations
  (str "(ns demo.shapes (:require [vocab.rdf :as rdf] [vocab.scxml :as scxml]))\n"
       "(relation calls \"A calls B.\")\n"
       "(relation inheritance \"A inherits from B.\")\n"
       "(relation next \"A goes to B.\")\n"
       "(relation branch \"A branches to B.\")\n"
       "(relation transitions_to \"A state goes to another.\")\n"
       "(calls App.Api App.Store)\n"
       "(inheritance Shape.Circle Shape.Base)\n"
       "(next Flow.Start Flow.Check)\n"
       "(branch Flow.Check Flow.Ok)\n"
       "(transitions_to Door.Open Door.Closed)\n"
       "(scxml/initial Lamp off)\n"
       "(scxml/state Lamp off)\n"
       "(scxml/state Lamp on)\n"
       "(scxml/transition off t1)\n"
       "(scxml/event t1 \"push\")\n"
       "(scxml/target t1 on)\n"
       "(rdf/type Lamp scxml/scxml)\n"))

(def ^:private views
  [["{:hierarchy \"App\"}" "component"]
   ["{:hierarchy \"Shape\"}" "uml-class"]
   ["{:hierarchy \"Flow\"}" "activity"]
   ["{:hierarchy \"Door\"}" "statechart"]
   ["{:focus \"Lamp\"}" "statechart"]])

(deftest a-spec-just-exported-differs-in-nothing
  (let [dir (fs/create-temp-dir {:prefix "kimun-spec-diff-"})
        run (fn [form] (:envelope (command/run ["eval" "--read-only" "--memory" "--" form] {} (str dir) test-sdk/base)))]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "shapes.clj")) declarations)
      (doseq [[view nid] views]
        (testing (str nid " " view)
          (let [env (run (str "(spec-diff (export-spec " view " \"" nid "\") " view " \"" nid "\")"))]
            (is (true? (:ok env)) (pr-str (:error env)))
            (is (true? (get-in env [:data :value :same?])) (pr-str (get-in env [:data :value]))))))
      (testing "a node only the spec has and a changed label are named"
        (let [env (run (str "(let [v {:hierarchy \"App\"} y (export-spec v \"component\")]"
                            " (spec-diff (clojure.string/replace y \"\\\"App.Api\\\"\" \"\\\"Gateway\\\"\") v \"component\"))"))
              value (get-in env [:data :value])]
          (is (false? (:same? value)) (pr-str env))
          (is (= ["label"] (distinct (map :field (:changed value)))) (pr-str value))))
      (testing "a spec of another type than the notation exports"
        (let [env (run "(spec-diff (export-spec {:hierarchy \"App\"} \"component\") {:hierarchy \"Door\"} \"statechart\")")]
          (is (= "export/unsupported" (get-in env [:error :type])))
          (is (str/includes? (get-in env [:error :message]) "`component`"))))
      (finally
        (fs/delete-tree dir)))))

(def ^:private state-spec
  {"id" "s" "title" "S" "type" "state" "version" "1"
   "data" {"entity" "S" "initial" "a"
           "states" [{"id" "a" "label" "A"} {"id" "b" "label" "B"}]
           "transitions" [{"from" "a" "to" "b" "event" "go" "cond" "ready"}]}})

(deftest both-directions
  (testing "the spellings sldb takes as the same"
    (is (:same? (sd/diff (assoc-in state-spec ["data" "transitions"] [{"from" "a" "to" "b" "on" "go" "guard" "ready"}])
                         state-spec))))
  (let [other (-> state-spec
                  (assoc-in ["data" "initial"] "b")
                  (assoc-in ["data" "states"] [{"id" "b" "label" "Bee"} {"id" "c" "label" "C"}])
                  (assoc-in ["data" "transitions"] [{"from" "a" "to" "b" "event" "go"}
                                                    {"from" "b" "to" "c" "event" "on"}]))
        d (sd/diff state-spec other)]
    (is (= {:nodes ["a"] :edges [] :fields [{:edge ["a" "go" "b"] :field "cond" :value "ready"}]}
           (:only-in-spec d)))
    (is (= {:nodes ["c"] :edges [["b" "on" "c"]] :fields []} (:only-in-view d)))
    (is (= [{:diagram true :field "data.initial" :spec "a" :view "b"}
            {:node "b" :field "label" :spec "B" :view "Bee"}]
           (:changed d)))
    (is (= (:only-in-spec d) (:only-in-view (sd/diff other state-spec))))))

(deftest what-is-not-a-spec
  (is (= :export/unreadable (try (sd/parse "- a") (catch Exception e (:type (ex-data e))))))
  (is (= :export/unsupported (try (sd/facts {"type" "sequence" "data" {}}) (catch Exception e (:type (ex-data e)))))))
