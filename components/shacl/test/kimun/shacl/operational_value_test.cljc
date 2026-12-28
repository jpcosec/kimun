(ns kimun.shacl.operational-value-test
  "G's operational value (D-G, owner 2026-12-15): a SHACL-derived index per
   (fact, context), never asserted. A shape that covers the fact and finds no
   violation is :true, a violation is :false, no covering shape is :unknown;
   the query adds no propositions."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.sdk :as shacl-sdk]
            [kimun.shacl.sdk :as types]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [shacl-sdk/group] []))

(defn- t [s] {:term s})

(deftest classification-is-pure-over-the-report
  (let [shape [{:r "vocab.rdf/type" :a (t "PersonShape") :b (t "vocab.sh/NodeShape") :context "people"}
               {:r "vocab.sh/targetClass" :a (t "PersonShape") :b (t "Person") :context "people"}
               {:r "vocab.sh/property" :a (t "PersonShape") :b (t "_b1") :context "people"}
               {:r "vocab.sh/path" :a (t "_b1") :b (t "people/age") :context "people"}]
        facts {:alice {:r "people/age" :a (t "alice") :b 30 :context "people"}
               :bob {:r "people/age" :a (t "bob") :b -3 :context "people"}
               :nick {:r "people/nick" :a (t "alice") :b "al" :context "people"}}
        types [{:r "vocab.rdf/type" :a (t "alice") :b (t "Person") :context "people"}
               {:r "vocab.rdf/type" :a (t "bob") :b (t "Person") :context "people"}]
        d {:propositions (vec (concat shape types (vals facts)))}
        report {:conforms false
                :results [{:focus "bob" :path "people/age" :severity "sh:Violation" :source-shape "PersonShape"}]}]
    (is (= :true (:value (types/operational-value-in d (:alice facts) report))))
    (is (= :false (:value (types/operational-value-in d (:bob facts) report))))
    (is (= 1 (count (:results (types/operational-value-in d (:bob facts) report)))))
    (is (= :unknown (:value (types/operational-value-in d (:nick facts) report)))
        "no shape has sh:path people/nick")
    (testing "another context's shapes do not cover the fact"
      (is (= :unknown (:value (types/operational-value-in d (:alice facts) report :context "elsewhere")))))
    (testing "a result says the context that declares its shape, also when that is not the one asked"
      (is (= ["people"] (map :shape-context (:results (types/operational-value-in d (:bob facts) report)))))
      (let [elsewhere (types/operational-value-in d (:bob facts) report :context "elsewhere")]
        (is (= {:value :unknown :shapes [] :context "elsewhere"} (dissoc elsewhere :results)))
        (is (= [{:source-shape "PersonShape" :shape-context "people" :severity "sh:Violation"}]
               (map #(select-keys % [:source-shape :shape-context :severity]) (:results elsewhere)))
            "the violation is of a rule of people, and it says so"))
      (is (= [{:focus "bob" :path "people/age" :severity "sh:Violation" :source-shape "Unknown"}]
             (:results (types/operational-value-in
                        d (:bob facts)
                        {:results [{:focus "bob" :path "people/age" :severity "sh:Violation" :source-shape "Unknown"}]}
                        :context "elsewhere")))
          "a shape no context declares has none to say"))
    (testing "a Warning does not make it false"
      (is (= :true (:value (types/operational-value-in
                            d (:bob facts)
                            {:results [{:focus "bob" :path "people/age" :severity "sh:Warning"
                                        :source-shape "PersonShape"}]})))))))

(deftest operational-value-through-the-session-with-pyshacl
  (if-not (fs/exists? (semantic/python-path))
    (is true "semantic adapter not installed here; pySHACL path skipped")
    (let [dir (ktu/temp-dir "kimun-opval-")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun/people.clj"))
            (str "(ns people (:require [vocab.sh :as sh] [vocab.rdf :as rdf]))\n"
                 "(relation age \"A has age B.\" {:kind :datatype})\n"
                 "(relation nick \"A has nick B.\" {:kind :datatype})\n"
                 "(sh/NodeShape PersonShape {sh/targetClass Person sh/property [{sh/path age sh/minInclusive 0}]})\n"
                 "(rdf/type alice Person)\n(rdf/type bob Person)\n"
                 "(age alice 30)\n(age bob -3)\n(nick alice \"al\")\n"))
      (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
        (try
          (let [d (:db (session/snapshot s))
                id-of (fn [r a] (:id (first (filter #(and (= r (:r %)) (= a (get-in % [:a :term]))) (:propositions d)))))
                before (count (:propositions d))
                ov (fn [id] (:value (:value (session/eval! s (list 'operational-value id)))))]
            (is (= :true (ov (id-of "people/age" "alice"))))
            (is (= :false (ov (id-of "people/age" "bob"))))
            (is (= :unknown (ov (id-of "people/nick" "alice"))))
            (is (= before (count (:propositions (:db (session/snapshot s)))))
                "the query adds no propositions: never asserted"))
          (finally (session/close! s)))))))
