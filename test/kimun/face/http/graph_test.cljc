(ns kimun.face.http.graph-test
  "The graph traversals of `kimun graph` over HTTP (`/api/graph/{node,edges-from,edges-to,
   neighbors,descendants,cycles}`, 2026-12-13): the same argv the CLI takes, the same
   envelope as its answer, and a 400 for a missing path parameter."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.http.support :as sup]))

(defn- project-with-a-cycle!
  "A project whose `kimun/` declares `isa a b`, `isa b a` and `knows a c`."
  [proj]
  (fs/create-dirs (fs/path proj "kimun"))
  (spit (str (fs/path proj "kimun" "p.clj"))
        "(ns p)\n(relation isa \"A is a B.\")\n(relation knows \"A knows B.\")\n(isa a b)\n(isa b a)\n(knows a c)\n"))

(deftest the-graph-traversals-answer-over-http
  (sup/with-server project-with-a-cycle!
    (fn [base _proj]
      (let [get! (fn [path] (sup/req :get (str base path)))]
        (testing "node: what leaves it and what reaches it"
          (let [r (get! "/api/graph/node?node=a")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= "graph node" (get-in r [:json :command])))
            (is (= "a" (get-in r [:json :data :node :id])))
            (is (= 2 (count (get-in r [:json :data :out]))))
            (is (= 1 (count (get-in r [:json :data :in]))))))
        (testing "edges-from and edges-to"
          (is (= 2 (get-in (get! "/api/graph/edges-from?node=a") [:json :data :count])))
          (is (= 1 (get-in (get! "/api/graph/edges-to?node=a") [:json :data :count]))))
        (testing "neighbors, and the relation filters them"
          (is (= 3 (get-in (get! "/api/graph/neighbors?node=a") [:json :data :count])))
          (let [r (get! "/api/graph/neighbors?node=a&relation=p/knows")]
            (is (= ["c"] (mapv :node (get-in r [:json :data :neighbors]))))))
        (testing "descendants: the closure of one relation, a cycle walked once"
          (let [r (get! "/api/graph/descendants?node=a&relation=p/isa")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= ["b"] (get-in r [:json :data :descendants])))))
        (testing "cycles, with and without a limit"
          (is (= [["a" "b"]] (get-in (get! "/api/graph/cycles") [:json :data])))
          (is (= 1 (count (get-in (get! "/api/graph/cycles?limit=1") [:json :data])))))
        (testing "parent: one step backwards over a relation"
          (let [r (get! "/api/graph/parent?node=b&relation=p/isa")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= ["a"] (mapv :node (get-in r [:json :data :parents]))))))
        (testing "roots: the tops of a relation"
          (let [r (get! "/api/graph/roots?relation=p/isa")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= [] (get-in r [:json :data :roots])) "the fixture's isa is one closed cycle")))
        (testing "path, order, components and similar"
          (let [r (get! "/api/graph/path?from=a&to=c")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= ["a" "c"] (get-in r [:json :data :path]))))
          (let [r (get! "/api/graph/path?from=c&to=a&directed=true")]
            (is (= 200 (:status r)) (pr-str r))
            (is (nil? (get-in r [:json :data :path]))))
          (let [r (get! "/api/graph/order?relation=p/knows")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= [["b" "c"] ["a"]] (get-in r [:json :data :layers]))))
          (let [r (get! "/api/graph/components?relation=p/knows")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= [["a" "c"] ["b"]] (get-in r [:json :data :components]))))
          (is (= [] (get-in (get! "/api/graph/similar?node=a&relation=p/knows")
                            [:json :data :similar]))))
        (testing "find looks for a node by its text"
          (let [r (get! "/api/graph/find?q=A")]
            (is (= 200 (:status r)) (pr-str r))
            (is (= ["a"] (mapv :id (get-in r [:json :data :nodes])))))
          (is (= [] (get-in (get! "/api/graph/find?q=zzz") [:json :data :nodes])))
          (is (= 1 (get-in (get! "/api/graph/find?q=a&limit=1") [:json :data :count]))))
        (testing "a traversal of an unknown node is the command's own failure"
          (let [r (get! "/api/graph/node?node=zzz")]
            (is (= 404 (:status r)) (pr-str r))
            (is (= "graph/missing" (get-in r [:json :error :type])))))))))

(deftest a-missing-parameter-is-a-usage-failure
  (sup/with-server project-with-a-cycle!
    (fn [base _proj]
      (doseq [path ["/api/graph/node" "/api/graph/edges-from" "/api/graph/neighbors"
                    "/api/graph/descendants?node=a" "/api/graph/find" "/api/graph/parent?relation=p/isa" "/api/graph/roots"
                    "/api/graph/path?from=a" "/api/graph/similar"]]
        (let [r (sup/req :get (str base path))]
          (is (= 400 (:status r)) path)
          (is (= "serve/missing-parameter" (get-in r [:json :error :type])) path))))))

(deftest the-models-a-project-declares-are-served
  ;; `/api/models` and `/api/models/show?name=` (2026-12-13): the same answers `kimun models`
  ;; gives. The fixture project of this namespace declares no projection, so both are empty
  ;; or unknown, which is the honest answer.
  (sup/with-server project-with-a-cycle!
    (fn [base _proj]
      (let [list-r (sup/req :get (str base "/api/models"))
            show-r (sup/req :get (str base "/api/models/show?name=NoteDoc"))]
        (is (= 200 (:status list-r)) (pr-str list-r))
        (is (= "models list" (get-in list-r [:json :command])))
        (is (= 0 (get-in list-r [:json :data :count])))
        (is (= 404 (:status show-r)) "an unknown model is the exit-1 failure, and serve maps it to 404")
        (is (= "models/unknown" (get-in show-r [:json :error :type])))
        (testing "the name is required"
          (is (= 400 (:status (sup/req :get (str base "/api/models/show"))))))))))

(deftest models-check-is-served
  ;; `/api/models/check` (2026-12-13): a project with no declared model has nothing to read, so
  ;; the answer is ok with zero documents.
  (sup/with-server project-with-a-cycle!
    (fn [base _proj]
      (let [r (sup/req :get (str base "/api/models/check"))]
        (is (= 200 (:status r)) (pr-str r))
        (is (= "models check" (get-in r [:json :command])))
        (is (zero? (get-in r [:json :data :read])))))))

(deftest the-portable-node-link-is-served
  (sup/with-server project-with-a-cycle!
    (fn [base _proj]
      (let [r (sup/req :get (str base "/api/graph/export"))]
        (is (= 200 (:status r)) (pr-str r))
        (is (= "graph export" (get-in r [:json :command])))
        (is (true? (get-in r [:json :data :graph :directed]))
            (str "the node-link header travels under :graph: " (pr-str (get-in r [:json :data :graph]))))
        (is (= 3 (count (get-in r [:json :data :links]))) "isa a b, isa b a and knows a c")))))
