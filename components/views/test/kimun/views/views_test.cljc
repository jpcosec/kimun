(ns kimun.views.views-test
  "Tests for `kimun.lib.views.views`: neighbourhoods by depth, direction and
   relation, Datalog and hierarchy views, the dotted `:parent` of every node,
   truncation, what every answer says it looked at (`:looked`, with the
   reason of an empty `doc:` focus), and `def-view` declared in a temporary project."
  (:require [babashka.fs :as fs]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.session.interface.session :as session]
            [kimun.views.views :as views]
            [kimun.declaration.interface :as declare]))

(def ^:private fixture-forms
  '[(relation dep.code "Code dependency.")
    (relation dep.code.require "A requires B.")
    (relation documents "A documents B.")
    (assert-prop dep.code.require A B)
    (assert-prop dep.code B C)
    (assert-prop documents D A)
    (type-of (at "src/a.clj") UI.view.dashboard)
    (assert-prop documents (at "src/a.clj") A)
    (type-of (at "src/b.clj") Zeta)
    (type-of (at "src/b.clj") Beta.x)
    (assert-prop documents UI A)
    (assert-prop documents UI.view.button UI)])

(defn- load-forms
  "The db of a session that loads `forms` as the declaration file of context `t`,
   without the dotted-hierarchy propositions a load adds: the views under test
   are over what the forms say."
  [forms]
  (db/transact (:db (session/snapshot
                     (session/open {:sources [{:file "kimun/t.clj"
                                               :text (str/join "\n" (cons "(ns t)" (map pr-str forms)))}]})))
               host/host
               [{:op :retract-by :by-prefix "kimun dotted-hierarchy"}]))

(def ^:private fixture
  "A small db: A -dep.code.require-> B -dep.code-> C, D -documents-> A, an
   anchor typed `UI.view.dashboard` that documents A, an anchor with two
   types, and the terms `UI` and `UI.view.button`."
  (load-forms fixture-forms))

(defn- ids [res] (mapv :id (:nodes res)))

(defn- vd [spec]
  (gq/with-db fixture #(views/view-data fixture spec {:query-fn %})))

(deftest neighbourhood-by-depth-direction-and-limit
  (is (= ["A" "B" "D" "UI" "at:src/a.clj"] (ids (vd {:focus "A" :depth 1}))))
  (is (= ["A" "B" "C" "D" "UI" "UI.view.button" "UI.view.dashboard" "at:src/a.clj"]
         (ids (vd {:focus "A" :depth 2}))))
  (is (= ["A" "B" "C"] (ids (vd {:focus "A" :depth 2 :direction :out}))))
  (is (= ["A" "D" "UI" "at:src/a.clj"] (ids (vd {:focus "term:A" :direction "in"}))))
  (testing "the limit keeps the closest nodes, then by id, and only edges between kept nodes"
    (let [res (vd {:focus "A" :depth 2 :limit 2})]
      (is (= ["A" "B"] (ids res)))
      (is (true? (:truncated res)))
      (is (= [["A" "B" "t/dep.code.require" ["dep.code" "dep"] "t"]]
             (mapv (juxt :source :target :relation :relation-ancestors :context) (:edges res))))))
  (is (false? (:truncated (vd {:focus "A"}))))
  (is (= :ref/unknown (:type (ex-data (try (vd {:focus "Nope"}) (catch Exception e e)))))))

(deftest a-doc-focus-is-the-marking-of-that-file
  (let [d (load-forms
                (into fixture-forms
                      '[(assert-prop documents (at "src/a.clj" {:defn "f"}) C)
                        (assert-prop documents (at "src/a.cljc") B)
                        (assert-prop documents E (at "src/a.cljc"))]))
        res (views/view-data d {:focus "doc:src/a.clj"})]
    (testing "every anchor whose path is exactly the document, and its neighbours at distance 1"
      (is (= ["A" "C" "UI.view.dashboard" "at:src/a.clj" "at:src/a.clj#[{:defn \"f\"}]"] (ids res)))
      (is (= "doc:src/a.clj" (get-in res [:spec :focus])))
      (is (= ["at:src/a.clj" "at:src/a.clj#[{:defn \"f\"}]"] (:focus-nodes res))))
    (testing "depth counts from the anchors"
      (is (= ["A" "B" "C" "D" "UI" "at:src/a.clj" "at:src/a.clj#[{:defn \"f\"}]"]
             (ids (views/view-data d {:focus "doc:src/a.clj" :depth 2 :relations ["documents" "dep.code"]})))))
    (testing "another path that shares the prefix is another document"
      (is (= ["B" "E" "at:src/a.cljc"] (ids (views/view-data d {:focus "doc:src/a.cljc"})))))
    (testing "a document without marking answers no nodes instead of failing"
      (is (= [] (ids (views/view-data d {:focus "doc:README.md"})))))))

(deftest every-answer-says-what-it-looked-at
  (testing "around a focus: depth, direction, limit, truncation and hidden edges"
    (is (= {:mode "focus" :depth 2 :direction "out" :limit 2 :truncated true :hidden-edges 0}
           (:looked (vd {:focus "A" :depth 2 :direction :out :limit 2}))))
    (is (= {:mode "focus" :depth 1 :direction "both" :limit 200 :truncated false :hidden-edges 0}
           (:looked (vd {:focus "A"})))))
  (testing "a query and a hierarchy say their mode and limit, nothing about depth"
    (is (= {:mode "query" :limit 200 :truncated false}
           (:looked (vd {:query "[:find ?e :where [?e :term/name \"nobody\"]]"}))))
    (is (= {:mode "hierarchy" :limit 1 :truncated true} (:looked (vd {:hierarchy "UI" :limit 1})))))
  (testing "an empty doc: focus tells «no marking» from «no such file» when it can ask"
    (let [exists? #{"README.md"}
          looked (fn [path] (:looked (views/view-data fixture {:focus (str "doc:" path)} {:exists? exists?})))]
      (is (= "sin-marcado" (:empty-reason (looked "README.md"))))
      (is (= "archivo-inexistente" (:empty-reason (looked "nope.md"))))
      (is (not (contains? (looked "src/a.clj") :empty-reason)) "a document with marking is not empty")
      (is (not (contains? (:looked (views/view-data fixture {:focus "doc:README.md"})) :empty-reason))
          "without a way to ask, it does not claim either")))
  (testing "view-data itself carries no certainty: the SDK operation annotates it (sexpr-sdk-test)"
    (let [res (vd {:focus "A"})]
      (is (not (contains? (:looked res) :certainty)))
      (is (not-any? :certainty (:nodes res))))))

(def ^:private lateral
  "The fixture plus edges between nodes at the same distance from A
   (D -> B at 1, C -> UI.view.button and UI.view.dashboard -> UI.view.button
   at 2) and one more edge at consecutive
   distances that is not on the breadth-first tree (D -> C, 1 -> 2)."
  (load-forms
    (into fixture-forms
          '[(assert-prop documents D B)
            (assert-prop documents C UI.view.button)
            (assert-prop documents UI.view.dashboard UI.view.button)
            (assert-prop documents D C)])))

(deftest focus-keeps-traversal-edges-unless-all
  (let [pairs (fn [res] (set (map (juxt :source :target) (:edges res))))
        tree (views/view-data lateral {:focus "A" :depth 2})
        all (views/view-data lateral {:focus "A" :depth 2 :edges "all"})]
    (is (= (ids tree) (ids all)) "the edge mode does not change the nodes")
    (is (contains? (pairs tree) ["D" "C"]) "consecutive distances, off the BFS tree, stays")
    (is (= 3 (:hidden-edges tree)))
    (is (= #{["D" "B"] ["C" "UI.view.button"] ["UI.view.dashboard" "UI.view.button"]}
           (set/difference (pairs all) (pairs tree))))
    (is (= 0 (:hidden-edges all)))
    (is (= (pairs tree) (pairs (views/view-data lateral {:focus "A" :depth 2 :edges "tree"}))))
    (testing "query and hierarchy views keep every edge and carry no count"
      (let [h (views/view-data lateral {:hierarchy "UI"})]
        (is (not (contains? h :hidden-edges)))
        (is (= #{["UI.view.button" "UI"] ["UI.view.dashboard" "UI.view.button"]} (pairs h)))))))

(deftest drawing-a-notation-keeps-every-edge-by-default
  (let [pairs (fn [res] (set (map (juxt :source :target) (:edges res))))]
    (testing "the caller chooses the default; an explicit :edges still wins"
      (is (= (pairs (views/view-data lateral {:focus "A" :depth 2 :edges "all"}))
             (pairs (views/view-data lateral {:focus "A" :depth 2} {:default-edges "all"}))))
      (is (= 0 (:hidden-edges (views/view-data lateral {:focus "A" :depth 2} {:default-edges "all"}))))
      (is (= 3 (:hidden-edges (views/view-data lateral {:focus "A" :depth 2 :edges "tree"} {:default-edges "all"}))))))
  (let [dir (fs/create-temp-dir {:prefix "kimun-views-draw-"})
        run-eval (fn [expr] (:envelope (command/run ["eval" "--read-only" "--memory" "--" expr] {} (str dir) test-sdk/base)))]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "states.clj"))
            (str "(ns demo.states)\n"
                 "(relation transitions_to \"A moves to B.\")\n"
                 "(transitions_to Draft Review)\n"
                 "(transitions_to Draft Published)\n"
                 "(transitions_to Review Published)\n"))
      (testing "render-view draws the edge between two states at the same distance from the focus"
        (let [env (run-eval "(render-view {:focus \"Draft\" :depth 1} \"statechart\")")
              links (get-in env [:data :value :links])]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (some #(and (= "Review" (:source %)) (= "Published" (:target %))) links)
              (pr-str (map (juxt :source :target) links)))))
      (testing "the explorer still hides it"
        (let [env (run-eval "(view-data {:focus \"Draft\" :depth 1})")]
          (is (= 1 (get-in env [:data :value :hidden-edges])))))
      (finally
        (fs/delete-tree dir)))))

(deftest relation-filters-accept-descendants-and-qualified-names
  (is (= ["A" "B" "C"] (ids (vd {:focus "A" :depth 2 :relations ["dep.code"]}))))
  (is (= ["A" "B"] (ids (vd {:focus "A" :depth 2 :relations ["dep.code.require"]}))))
  (is (= ["A" "B" "C"] (ids (vd {:focus "A" :depth 2 :relations ["t/dep.code"]}))))
  (is (= ["A" "D" "UI" "UI.view.button" "at:src/a.clj"] (ids (vd {:focus "A" :depth 2 :relations ["documents"]}))))
  (is (= ["A" "at:src/a.clj"] (ids (vd {:focus "A" :types ["UI.view"]}))))
  (is (every? #(= "t/documents" (:relation %)) (:edges (vd {:focus "A" :relations ["documents"]})))))

(deftest datalog-query-takes-node-ids-and-keeps-raw-rows
  (let [res (vd {:query "[:find ?n ?r :where [?p :prop/r ?r] [?p :prop/a ?e] [?e :term/name ?n]]"})]
    (is (= ["A" "B" "D" "UI" "UI.view.button"] (ids res)))
    (is (some #{["B" "t/dep.code"]} (:rows res)))
    (is (= #{"t/dep.code" "t/dep.code.require" "t/documents"} (set (map second (:rows res)))))
    (is (= #{["A" "B"] ["D" "A"] ["UI" "A"] ["UI.view.button" "UI"]}
           (set (map (juxt :source :target) (:edges res)))))
    (is (= ["A" "B" "D" "UI" "UI.view.button"]
           (ids (vd {:query '[:find ?n ?r :where [?p :prop/r ?r] [?p :prop/a ?e] [?e :term/name ?n]]}))))))

(deftest hierarchy-and-dotted-parents-with-groups
  (let [res (vd {:hierarchy "UI"})]
    (is (= ["UI" "UI.view.button" "UI.view.dashboard"] (ids res)))
    (is (= {"UI" nil "UI.view.button" "group:UI.view" "UI.view.dashboard" "group:UI.view"}
           (into {} (map (juxt :id :parent)) (:nodes res))))
    (is (= [{:id "group:UI.view" :label "view" :parent "UI" :how "calculated"}] (:groups res))
        "a group stands for a dotted name: calculated (principle 6, «Nombres con puntos»)")
    (is (= {"UI" nil "UI.view.button" "calculated" "UI.view.dashboard" "calculated"}
           (into {} (map (juxt :id :parent-how)) (:nodes res)))
        "a parent taken from the dots of the name is calculated"))
  (testing "a non-term hangs from its first bound type in alphabetical order"
    (let [a (vd {:focus "at:src/a.clj" :depth 0})
          b (vd {:focus "at:src/b.clj" :depth 0})]
      (is (= ["group:UI.view.dashboard"] (map :parent (:nodes a))))
      (is (= [{:id "group:UI" :label "UI" :parent nil :how "calculated"}
              {:id "group:UI.view" :label "view" :parent "group:UI" :how "calculated"}
              {:id "group:UI.view.dashboard" :label "dashboard" :parent "group:UI.view" :how "calculated"}]
             (:groups a)))
      (is (= [{:id "at:src/b.clj" :kind "anchor" :label "src/b.clj" :types ["Beta.x" "Zeta"]
               :parent "group:Beta.x" :parent-how nil :origin :source}]
             (:nodes b))
          "a parent taken from a bound type does not come from the dots of the node's own name")
      (is (= ["group:Beta" "group:Beta.x"] (mapv :id (:groups b))))))
  (testing "the parent is the node itself when the type is in the result"
    (is (= "UI.view.dashboard"
           (:parent (first (filter #(= "at:src/a.clj" (:id %))
                                   (:nodes (vd {:focus "at:src/a.clj" :depth 1})))))))))

(deftest edges-say-who-said-them-and-dotted-ancestors-are-calculated
  (let [db (db/transact fixture host/host
                        [{:op :assert :r "documents" :a 'C :b 'A :context "t" :by "jp" :at {:file "t.clj" :line 9}}
                         {:op :assert :r "documents" :a 'C :b 'D :context "t" :how :observed :by "reading kimun/t.clj:4"}])
        by-pair (into {} (map (juxt (juxt :source :target) identity))
                      (:edges (views/view-data db {:focus "A" :depth 1 :edges "all"})))
        obs (first (:edges (views/view-data db {:focus "D" :depth 1 :relations ["documents"] :direction :in})))]
    (is (= {:how "declared" :by "jp"} (select-keys (get by-pair ["C" "A"]) [:how :by])))
    (is (= {:how "declared" :by nil} (select-keys (get by-pair ["D" "A"]) [:how :by])) "declared without author")
    (is (= {:how "observed" :by "reading kimun/t.clj:4"} (select-keys obs [:how :by])))
    (is (= {:relation-ancestors ["dep.code" "dep"] :ancestors-how "calculated"}
           (select-keys (get by-pair ["A" "B"]) [:relation-ancestors :ancestors-how])))
    (is (not (contains? (get by-pair ["D" "A"]) :ancestors-how)) "a name without dots has no calculated ancestors")))

(deftest invalid-specs-raise-view-invalid
  (doseq [spec [{} {:focus "A" :query "[:find ?x]"} {:focus ""} {:hierarchy "UI" :depth -1}
                {:focus "A" :direction :up} {:focus "A" :relations "dep"} [:focus "A"]
                {:focus "A" :edges "some"} {:focus "A" :edges :all}]]
    (is (= :view/invalid (:type (ex-data (try (vd spec) (catch Exception e e))))) (pr-str spec)))
  (is (= :view/unknown (:type (ex-data (try (vd "nope") (catch Exception e e)))))))

(deftest def-view-declared-in-a-project
  (let [dir (fs/create-temp-dir {:prefix "kimun-views-"})
        views-file (str (fs/path dir "kimun" "views.clj"))
        text (str "(ns demo.views)\n"
                  "(relation uses \"A uses B.\")\n"
                  "(uses A B)\n"
                  "(uses B C)\n"
                  "(def-view deps \"What A depends on.\" {:focus \"A\" :depth 2 :direction :out})\n")
        run-eval (fn [expr] (:envelope (command/run ["eval" "--read-only" "--memory" "--" expr] {} (str dir) test-sdk/base)))]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit views-file text)
      (let [env (run-eval "[(views) (view-data \"deps\") (resolve-ref \"view:deps\") (view-data {:view \"deps\"})]")
            [vs data r by-map] (get-in env [:data :value])]
        (is (true? (:ok env)) (pr-str (:error env)))
        (is (= [{:name "deps" :doc "What A depends on." :context "demo.views"
                 :spec {:focus "A" :depth 2 :direction :out}}]
               (mapv #(select-keys % [:name :doc :context :spec]) vs)))
        (is (= ["A" "B" "C"] (ids data)))
        (is (= "deps" (:view data)))
        (is (= ["A" "B" "C"] (ids by-map)))
        (is (= {:ref "view:deps" :kind :view :exists true :origin :own :doc "What A depends on."}
               (select-keys r [:ref :kind :exists :origin :doc]))))
      (is (= ["deps"] (keys (:views (first (declare/read-project [{:file "kimun/views.clj" :text text}])))))
          "the declaration reader knows def-view too")
      (let [env (run-eval "(resolve-ref \"view:nope\")")]
        (is (= "ref/unknown" (get-in env [:error :type]))))
      (spit views-file (str text "(def-view bad \"Two selectors.\" {:focus \"A\" :hierarchy \"A\"})\n"))
      (let [env (run-eval "(views)")]
        (is (= "view/invalid" (get-in env [:error :type])) (pr-str (:error env))))
      (finally
        (fs/delete-tree dir)))))

(deftest a-standing-query-view-answers-only-what-stands
  (let [t (fn [x] {:term (str x)})
        fase-id (fn [b] (canon/digest host/host {:r "t/fase" :a (t "t1") :b (t b) :context "t"}))
        text (str "(ns t)\n(relation fase \"A esta en B.\")\n"
                  "(fase t1 abierta)\n"
                  "^{:replaces \"" (fase-id "abierta") "\"} (fase t1 cerrada)\n")
        s (session/open {:host host/host :sources [{:file "d.clj" :text text}]})
        db (:db (session/snapshot s))
        opts {:query-fn (session/query-fn s)
              :standing-fn (session/standing-fn s)}
        q "[:find ?b :where [?p :prop/r \"t/fase\"] [?p :prop/a-id \"term:t1\"] [?p :prop/b-id ?b]]"
        plain (views/view-data db {:query q} opts)
        standing (views/view-data db {:query q :standing true} opts)
        left (:not-in-force standing)]
    (testing "without :standing the answer is the one of today: no :not-in-force"
      (is (= [["term:abierta"] ["term:cerrada"]] (:rows plain)))
      (is (not (contains? plain :not-in-force))))
    (testing "with :standing the Datalog runs over what stands and the answer says what was left out and why"
      (is (= [["term:cerrada"]] (:rows standing)))
      (is (= 1 (:count left)))
      (is (= [(fase-id "abierta")] (mapv :id (:statements left))))
      (is (= :replaced (keyword (get-in left [:statements 0 :why :reason]))))
      (is (= (fase-id "cerrada") (get-in left [:statements 0 :why :replaced-by]))))
    (testing "a :standing spec without the standing selection of the session fails"
      (is (= :view/invalid
             (:type (ex-data (try (views/view-data db {:query q :standing true}
                                                   {:query-fn (session/query-fn s)})
                                  (catch Exception e e)))))))
    (session/close! s)))

(deftest kernel-repl-def-view-and-views
  (let [d (load-forms
                 (into fixture-forms
                       '[(def-view near-a "Around A." {:focus "A"})
                                   (def-view ui "The UI terms." {:hierarchy "UI"})]))]
    (is (= [["near-a" "Around A." "t"] ["ui" "The UI terms." "t"]]
           (mapv (juxt :name :doc :context) (:value (session/eval! (session/open {:hydrated-db d}) '(views))))))
    (is (= ["UI" "UI.view.button" "UI.view.dashboard"] (ids (views/view-data d "ui"))))
    (is (= :view/invalid
           (:type (ex-data (try (session/eval! (session/open {:hydrated-db d}) '(def-view x "" {:focus "A"}))
                                (catch Exception e e))))))))
