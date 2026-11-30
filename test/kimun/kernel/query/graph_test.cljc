(ns kimun.kernel.query.graph-test
  "Tests for `kimun.kernel.query.graph` and storeless `kimun graph` commands
   running over governed propositions and Kimun's own `kimun/architecture.clj`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.lib.analysis.analysis :as a]
            [kimun.legacy.graph.store :as gs]
            [kimun.kernel.ports.default :as host]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.query.graph :as graph-db]
            [kimun.test-util :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv]
  (:envelope (main/run (vec argv) env (str cwd))))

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
    (is (= ["Service"] (get-in (gs/node g "svc.web") [:facets :types])))
    (is (= "docs/api.md" (get-in (gs/node g "at:docs/api.md#[[\"Auth\"]]") [:semantics :path])))))

(deftest cli-graph-runs-over-governed-declarations-and-repo-architecture
  (testing "storeless project with kimun/*.clj auto-selects declaration graph"
    (let [dir (ktu/temp-dir "kimun-graph-decl-")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "deps.clj"))
            "(ns app.deps)\n(relation depends-on \"A depends on B\")\n(depends-on api auth)\n(depends-on auth db)\n")
      (let [cyc (run dir "graph" "cycles")
            pth (run dir "graph" "path" "api" "db" "--directed")]
        (is (true? (:ok cyc)) (pr-str cyc))
        (is (= 0 (get-in cyc [:data :count])))
        (is (true? (:ok pth)) (pr-str pth))
        (is (= ["api" "auth" "db"] (get-in pth [:data :path]))))))
  (testing "repo root kimun/architecture.clj yields zero dependency cycles"
    (let [cyc (run "." "graph" "cycles" "--declarations")
          lst (run "." "graph" "list" "--declarations")]
      (is (true? (:ok cyc)) (pr-str cyc))
      (is (= 0 (get-in cyc [:data :count])) "internal Kimun namespaces form an acyclic DAG")
      (is (> (get-in lst [:data :count]) 50)))))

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
