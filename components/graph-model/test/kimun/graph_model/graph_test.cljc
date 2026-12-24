(ns kimun.graph-model.graph-test
  "Tests for `kimun.lib.views.graph` and storeless `kimun graph` commands
   running over governed propositions and Kimun's own `kimun/architecture.clj`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.graph-analysis.interface.graph-analysis :as a]
            [kimun.host.interface :as host]
            [kimun.graph.interface.db :as db]
            [kimun.graph-model.graph :as graph-db]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv]
  (:envelope (command/run (vec argv) env (str cwd) test-sdk/base)))

(deftest db-and-propositions-project-to-graph-analyses
  (let [d (db/transact (db/empty-db) host/host
                       [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                        {:op :def-type :name "Service" :spec {:kind :code}}
                        {:op :assert :r "depends-on" :a 'svc.web :b 'svc.api}
                        {:op :assert :r "depends-on" :a 'svc.api :b 'db.core}
                        {:op :assert :r "depends-on" :a 'svc.api :b {:anchor {:path "docs/api.md" :locator [["Auth"]]}}}
                        {:op :bind-type :target 'svc.web :type "Service"}])
        g (graph-db/db->graph d)]
    (is (empty? (a/cycles g)))
    (is (= ["svc.web" "svc.api" "db.core"]
           (a/path-between g "svc.web" "db.core" :directed true)))
    (is (= ["Service"] (get-in (get-in g [:nodes "svc.web"]) [:facets :types])))
    (is (= "docs/api.md" (get-in (get-in g [:nodes "at:docs/api.md#[[\"Auth\"]]"]) [:semantics :path])))))

(deftest a-proposition-named-as-a-term-is-a-node-that-reifies-its-triple
  ;; docs/v2/05-estado.md: a proposition named `prop:<id>` is a node of the graph (`:proposition`)
  ;; and, as in the RDF projection, it says what triple it reifies: subject, predicate, object
  (let [rdefs [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
               {:op :def-relation :relation "about-prop" :doc "A is about B"}]
        d (db/transact (db/empty-db) host/host
                       (conj rdefs {:op :assert :r "depends-on" :a 'svc.web :b 'svc.api}))
        pid (:id (first (db/q d {:r "depends-on"})))
        d2 (db/transact d host/host [{:op :assert :r "about-prop" :a {:proposition pid} :b 'Architecture}])
        g (graph-db/db->graph d2)
        pnode (str "prop:" pid)
        out (into #{} (keep (fn [e] (when (= pnode (:from e)) [(:type e) (:to e)])) (:edges g)))]
    (is (= "proposition" (get-in g [:nodes pnode :type])))
    (is (= #{{:term "svc.web"} {:term "svc.api"}} (into #{} (keep (fn [[rel to]] (when (#{"vocab.rdf/subject" "vocab.rdf/object"} rel) {:term to}))) out)))
    (is (contains? out ["vocab.rdf/predicate" "depends-on"])
        "the predicate node is the relation term, as the projection names it")
    (is (contains? out ["about-prop" "Architecture"]) "and what is said about the proposition stays too")))

(deftest cli-graph-runs-over-governed-declarations-and-repo-architecture
  (testing "storeless project with kimun/*.clj evaluates graph-data without cycles"
    (let [dir (ktu/temp-dir "kimun-graph-decl-")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "deps.clj"))
            "(ns app.deps)\n(relation depends-on \"A depends on B\")\n(depends-on api auth)\n(depends-on auth db)\n")
      (let [res (run dir "eval" "--read-only" "--" "(graph-data)")]
        (is (true? (:ok res)) (pr-str res))
        (is (>= (count (get-in res [:data :value :edges])) 2)))))
  (testing "repo root kimun/architecture.clj yields zero dependency cycles"
    (let [res (run "." "eval" "--read-only" "--" "(graph-data {:limit 100})")]
      (is (true? (:ok res)) (pr-str res))
      (is (> (count (get-in res [:data :value :nodes])) 50)))))

(deftest about-proposition-id-in-cli
  (let [dir (ktu/temp-dir "kimun-about-prop-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "a.clj"))
          "(ns p.a)\n(relation isa \"is a\")\n(relation reviews \"reviews\")\n(def p1 (isa app Service))\n(reviews alice p1)\n")
    (let [rd (run dir "declare" "read")
          pid (get-in rd [:data :files 0 :propositions 0 :id])
          ab (run dir "declare" "about" "--proposition" pid)]
      (is (true? (:ok ab)) (pr-str ab))
      (is (= pid (get-in ab [:data :proposition])))
      (is (= pid (get-in ab [:data :proposition-record :id])))
      (is (= 1 (count (get-in ab [:data :results]))))
      (is (= 6 (:exit (run dir "declare" "about" "--proposition" pid "--exact")))))))
