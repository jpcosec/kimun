(ns kimun.notation.notation-test
  "Tests for `kimun.lib.notation.notation`: the `where` grammar, glyph order and
   the default glyph, link matching (exact, dotted ancestor, wildcard), nest
   as containment, `skipped`, the §11 keys of the ten builtin notations, a
   small statechart, the projection a drawing declares (rules and skipped
   links measured), hierarchy groups as containers, the mindmap root, and
   `notations`/`render-view` in a temporary project with a notation of its
   own."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.host.interface :as host]
            [kimun.graph.interface.db :as db]
            [kimun.session.interface.repl :as repl]
            [kimun.notation.notation :as n]
            [kimun.views.interface.views :as views]))

(def ^:private fixture
  "A state machine `Machine` with two substates and transitions between
   them, plus `Machine.Idle -dep.code.require-> Lib`, `Machine -documents-> Lib`, `UI.view.button` and
   `UI.panel` (the group `UI.view` is not a term)."
  (:db (repl/eval-forms host/host (db/empty-db)
                        '[(def-relation transitions_to "A state goes to another.")
                          (def-relation dep.code "Code dependency.")
                          (def-relation dep.code.require "A requires B.")
                          (def-relation documents "A documents B.")
                          (assert-prop transitions_to Machine.Idle Machine.Running)
                          (assert-prop transitions_to Machine.Running Machine.Idle)
                          (assert-prop dep.code.require Machine.Idle Lib)
                          (assert-prop documents Machine Lib)
                          (assert-prop documents UI.view.button UI)
                          (assert-prop documents UI.panel UI)]
                        {:context "t" :at {:file "t.clj" :line 1}})))

(defn- err-type [f] (:type (ex-data (try (f) (catch Exception e e)))))

(defn- notation-of
  "An ad-hoc notation from a map, checked like a project notation."
  [m]
  (n/read-notation "custom" (pr-str m) "test"))

(deftest where-grammar
  (let [m {:kind "term" :types ["A"] :contains [] :initial true :blank ""}]
    (is (n/where-matches? "" m))
    (is (n/where-matches? "has(initial)" m))
    (is (not (n/where-matches? "has(final)" m)))
    (is (n/where-matches? "nonempty(types)" m))
    (is (not (n/where-matches? "nonempty(contains)" m)))
    (is (not (n/where-matches? "nonempty(blank)" m)))
    (is (n/where-matches? "kind = \"term\" and nonempty(types) and has(initial)" m))
    (is (not (n/where-matches? "kind = \"term\" and has(final)" m)))
    (is (not (n/where-matches? "kind = \"anchor\"" m)))
    (is (= :notation/invalid (err-type #(n/where-matches? "(kind = \"term\")" m))))
    (is (= :notation/invalid (err-type #(n/where-matches? "kind = \"a\" or has(x)" m)))))
  (testing "templates: missing and list fields are empty, spaces collapse"
    (is (= "«term» x" (n/render-template "«{kind}»  {missing} {types} x" {:kind "term" :types ["A"]})))))

(deftest glyph-order-default-and-no-glyph
  (let [vd (views/view-data fixture {:hierarchy "Machine"})
        glyphs [{:id "first" :shape "box" :where "kind = \"term\""}
                {:id "second" :shape "diamond" :where "kind = \"term\""}
                {:id "idle" :shape "bullseye" :where "id = \"Machine.Idle\"" :label "{title} ({type})" :keyword "«{nothing}»"}
                {:id "fallback" :shape "rounded-box"}]
        by-id #(into {} (map (juxt :id (juxt :glyph :label :keyword))) (:nodes %))]
    (is (= {"Machine" ["custom.first" "Machine" ""]
            "Machine.Idle" ["custom.first" "Machine.Idle" ""]
            "Machine.Running" ["custom.first" "Machine.Running" ""]}
           (by-id (n/resolve-view vd (notation-of {:glyphs glyphs})))))
    (is (= {"Machine" ["custom.fallback" "Machine" ""]
            "Machine.Idle" ["custom.idle" "Machine.Idle ()" ""]
            "Machine.Running" ["custom.fallback" "Machine.Running" ""]}
           (by-id (n/resolve-view vd (notation-of {:glyphs (vec (drop 2 glyphs))})))))
    (is (= :notation/no-glyph
           (err-type #(n/resolve-view vd (notation-of {:glyphs [(nth glyphs 2)]})))))))

(deftest links-exact-ancestor-wildcard-nest-and-skipped
  (let [vd (views/view-data fixture {:focus "Machine.Idle" :depth 1})
        rows #(mapv (juxt :source :target :link :draw :order :label) (:links %))]
    (testing "an ancestor link draws a descendant relation; without a wildcard the rest is skipped"
      (let [r (n/resolve-view vd (notation-of {:glyphs [{:id "g" :shape "box"}]
                                               :links [{:id "dep" :relation "dep" :label "{relation_type}"}]}))]
        (is (= [["Machine.Idle" "Lib" "custom.dep" "line" 1 "dep.code.require"]] (rows r)))
        (is (= [{:relation "t/transitions_to" :source "Machine.Idle" :target "Machine.Running"}
                {:relation "t/transitions_to" :source "Machine.Running" :target "Machine.Idle"}]
               (sort-by :source (:skipped r))))))
    (testing "the longest ancestor beats a shorter one, an exact link beats both and the wildcard is last"
      (let [r (n/resolve-view vd (notation-of {:glyphs [{:id "g" :shape "box"}]
                                               :links [{:id "any" :relation "*"}
                                                       {:id "dep" :relation "dep"}
                                                       {:id "code" :relation "dep.code"}
                                                       {:id "tr" :relation "transitions_to" :label "on"}]}))]
        (is (= {"Lib" "custom.code" "Machine.Running" "custom.tr" "Machine.Idle" "custom.tr"}
               (into {} (map (juxt :target :link)) (:links r))))
        (is (= [] (:skipped r)))
        (is (= [1 2 3] (sort (map :order (:links r)))))))
    (testing "a contains nest link turns the :parent of view entries into containment, order 0, first"
      (let [hv (views/view-data fixture {:hierarchy "Machine"})
            nest {:id "in" :relation "contains" :draw "nest"}
            line {:id "tr" :relation "transitions_to"}
            with (n/resolve-view hv (notation-of {:glyphs [{:id "g" :shape "box"}] :links [line nest]}))
            without (n/resolve-view hv (notation-of {:glyphs [{:id "g" :shape "box"}] :links [line]}))]
        (is (= [["Machine" "Machine.Idle" "custom.in" "nest" 0 ""]
                ["Machine" "Machine.Running" "custom.in" "nest" 0 ""]]
               (take 2 (rows with))))
        (is (= ["line" "line"] (map :draw (drop 2 (:links with)))))
        (is (= ["line" "line"] (map :draw (:links without))) "parents are ignored without a nest link")))))

(def ^:private section-11-keys
  "The §11 keys plus `:projection`, the rules of the drawing (principle 2),
   and `:looked`, what the view looked at (principle 8)."
  #{:spec :title :diagram_type :notation :palette :level :layout :nodes :links :fragments :skipped :legend
    :projection :looked})

(def ^:private node-keys
  #{:id :doc :title :kind :glyph :shape :function :label :label_style :keyword :compartments :markers :refs :style})

(def ^:private link-keys
  #{:source :target :relation :link :doc :draw :line :source_end :target_end :label :order :condition :data
    :source_label :target_label :color})

(deftest a-drawing-says-its-rules-and-measures-what-it-skipped
  (let [vd (views/view-data fixture {:focus "Machine.Idle" :depth 1})]
    (testing "a notation without :projection gets the contract rules; the skipped edges are counted"
      (is (= {:rules "notation-contract §4-§6 con la notación custom" :conserves :part :check :measured
              :lost {:skipped-links 2 :nodes-without-glyph 0}}
             (:projection (n/resolve-view vd (notation-of {:glyphs [{:id "g" :shape "box"}]
                                                           :links [{:id "dep" :relation "dep"}]}))))))
    (testing "a notation that declares its projection is answered with it"
      (is (= {:rules "mine" :conserves :all :check :measured :lost {:skipped-links 0 :nodes-without-glyph 0}}
             (:projection (n/resolve-view vd (notation-of {:projection {:rules "mine" :conserves :all}
                                                           :glyphs [{:id "g" :shape "box"}]
                                                           :links [{:id "any" :relation "*"}]})))))))
  (testing "every builtin notation declares its rules"
    (is (= (map #(str "notation-contract §4-§6 con la notación " %) n/builtin-ids)
           (map #(get-in (n/notation {} %) [:projection :rules]) n/builtin-ids))))
  (is (= :notation/invalid (err-type #(notation-of {:projection {:conserves :most} :glyphs [{:id "g" :shape "box"}]})))))

(deftest ten-builtin-notations-answer-section-11
  (is (= (sort n/builtin-ids) (map :id (n/catalog {}))))
  (is (= 10 (count n/builtin-ids)))
  (let [vd (views/view-data fixture {:focus "Machine.Idle" :depth 2})]
    (doseq [id n/builtin-ids
            :let [r (n/resolve-view vd (n/notation {} id))]]
      (is (= section-11-keys (set (keys r))) id)
      (is (= (:looked vd) (:looked r)) id)
      (is (= id (:notation r)))
      (is (seq (:nodes r)) id)
      (is (every? #(every? (set (keys %)) node-keys) (:nodes r)) id)
      (is (every? #(= (:id %) (:doc %)) (:nodes r)) id)
      (is (every? #(every? (set (keys %)) link-keys) (:links r)) id)
      (is (= (count (:edges vd)) (+ (count (remove #(zero? (:order %)) (:links r))) (count (:skipped r)))) id)))
  (is (= :notation/unknown (err-type #(n/notation {} "nope")))))

(deftest statechart-of-a-small-state-graph
  (let [r (n/resolve-view (views/view-data fixture {:hierarchy "Machine"}) (n/notation {} "statechart"))]
    (is (= {:diagram_type "state" :notation "statechart" :level "both" :layout {:kind "graph" :direction "LR"}
            :fragments [] :skipped []}
           (select-keys r [:diagram_type :notation :level :layout :fragments :skipped])))
    (is (= [["Machine" "statechart.composite" "rounded-container" "state" "Machine"]
            ["Machine.Idle" "statechart.state" "rounded-box" "state" "Machine.Idle"]
            ["Machine.Running" "statechart.state" "rounded-box" "state" "Machine.Running"]]
           (mapv (juxt :id :glyph :shape :function :label) (:nodes r))))
    (is (= [["Machine" "Machine.Idle" "contains" "statechart.substate" "nest" 0 nil]
            ["Machine" "Machine.Running" "contains" "statechart.substate" "nest" 0 nil]
            ["Machine.Running" "Machine.Idle" "t/transitions_to" "statechart.transition" "line" 1 "open-arrow"]
            ["Machine.Idle" "Machine.Running" "t/transitions_to" "statechart.transition" "line" 2 "open-arrow"]]
           (mapv (juxt :source :target :relation :link :draw :order #(when (= "line" (:draw %)) (:target_end %)))
                 (:links r))))
    (is (every? :doc (filter #(= "line" (:draw %)) (:links r))))))

(deftest hierarchy-groups-and-mindmap-root
  (let [r (n/resolve-view (views/view-data fixture {:hierarchy "UI"}) (n/notation {} "hierarchy"))]
    (is (= {:kind "tree" :direction "TB"} (:layout r)))
    (is (= [["group:UI.view" "hierarchy.group" "rounded-container" "view"]
            ["UI" "hierarchy.container" "rounded-container" "UI"]
            ["UI.panel" "hierarchy.node" "rounded-box" "UI.panel"]
            ["UI.view.button" "hierarchy.node" "rounded-box" "UI.view.button"]]
           (mapv (juxt :id :glyph :shape :label) (:nodes r))))
    (is (= #{["UI" "group:UI.view"] ["UI" "UI.panel"] ["group:UI.view" "UI.view.button"]}
           (set (map (juxt :source :target) (filter #(= "nest" (:draw %)) (:links r)))))))
  (let [r (n/resolve-view (views/view-data fixture {:focus "Machine.Idle"}) (n/notation {} "mindmap"))]
    (is (= {:kind "tree" :direction "LR" :root "Machine.Idle"} (:layout r)))
    (is (= ["Machine.Idle"] (map :id (filter #(= "mindmap.root" (:glyph %)) (:nodes r)))))
    (is (every? #(and (= "line" (:draw %)) (= "none" (:source_end %)) (= "none" (:target_end %))) (:links r)))
    (is (= 3 (count (:links r))))))

(deftest notations-and-render-view-in-a-project
  (let [dir (fs/create-temp-dir {:prefix "kimun-notation-"})
        run-eval (fn [expr] (:envelope (command/run ["eval" "--read-only" "--memory" "--" expr] {} (str dir) test-sdk/base)))]
    (try
      (fs/create-dirs (fs/path dir "kimun" "notations"))
      (spit (str (fs/path dir "kimun" "states.clj"))
            (str "(ns demo.states)\n"
                 "(relation transitions_to \"A state goes to another.\")\n"
                 "(transitions_to Door.Open Door.Closed)\n"
                 "(def-view door \"The door.\" {:hierarchy \"Door\"})\n"))
      (spit (str (fs/path dir "kimun" "notations" "component.edn"))
            (pr-str {:title "Mine" :glyphs [{:id "db" :shape "cylinder" :fill "database-fill"}]}))
      (let [env (run-eval "[(notations) (render-view \"door\") (render-view {:focus \"Door.Open\"} \"statechart\")]")
            [cat by-name sc] (get-in env [:data :value])]
        (is (true? (:ok env)) (pr-str (:error env)))
        (is (= 10 (count cat)))
        (is (= {:id "component" :title "Mine" :origin "project"}
               (select-keys (first (filter #(= "component" (:id %)) cat)) [:id :title :origin])))
        (is (= "hierarchy" (:notation by-name)) "a :hierarchy view defaults to hierarchy")
        (is (= "door" (:spec by-name)))
        (is (= "statechart" (:notation sc)))
        (is (= ["statechart.state" "statechart.state"] (map :glyph (:nodes sc))))
        (is (= {:mode "focus" :limit 200 :truncated false :depth 1 :direction "both" :hidden-edges 0}
               (:looked sc))
            "render-view says what it looked at, with the keys of view-data"))
      (let [env (run-eval "(render-view {:focus \"Door.Open\"})")
            node (first (get-in env [:data :value :nodes]))]
        (is (= "component.db" (:glyph node)) "a project notation replaces the builtin of the same id")
        (is (= {:fill {:light "#dbebf4" :dark "#092c42"} :source {:fill "glyph"}} (:style node))))
      (is (= "notation/unknown" (get-in (run-eval "(render-view \"door\" \"nope\")") [:error :type])))
      (spit (str (fs/path dir "kimun" "notations" "strict.edn"))
            (pr-str {:glyphs [{:id "never" :shape "box" :where "kind = \"nothing\""}]}))
      (is (= "notation/no-glyph" (get-in (run-eval "(render-view \"door\" \"strict\")") [:error :type])))
      (finally
        (fs/delete-tree dir)))))
