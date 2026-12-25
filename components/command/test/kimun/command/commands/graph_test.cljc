(ns kimun.command.commands.graph-test
  "Direct tests of `kimun.face.cli.commands.graph`: graph data/options handed to the live
   session, missing nodes, argument validation and the dispatch failure."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.graph :as graph-cmd]
            [kimun.project-session.interface :as project-session]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-rejects-unknown-or-missing-subcommands
  (let [e (graph-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type]))))
  (is (contains? (set (keys graph-cmd/commands)) "path"))
  (is (contains? (set (keys graph-cmd/commands)) "similar")))

(deftest data-trims-options-and-builds-the-graph-data-sexpr
  (let [seen (atom nil)
        g {:nodes [{:id "a/b" :kind "term"}] :edges [] :stats {:nodes 1 :edges 0}}]
    ;; the first form reads the graph; a second one, when the names are checked, the relations declared
    (with-redefs [project-session/eval-ro (fn [_ cwd sexpr & [names]]
                                            (when-not names (reset! seen [cwd sexpr]))
                                            (if names [g ["app/depends-on"]] [g]))]
      (let [e (graph-cmd/dispatch "data" [] {:relation " app/depends-on " :limit "5"} {:cwd "/p"})]
        (is (= ["/p" '(graph-data {:relation "app/depends-on" :limit 5})] @seen))
        (is (true? (:ok e)))
        (is (= "graph data" (:command e)))
        (is (= (:nodes g) (get-in e [:data :nodes])))
        (is (= (:edges g) (get-in e [:data :edges])))
        (is (= (:stats g) (get-in e [:data :stats])))
        (is (= {:relation "app/depends-on" :limit 5} (get-in e [:data :options]))))
      (with-redefs [project-session/eval-ro (fn [_ cwd sexpr] (reset! seen [cwd sexpr]) [{:nodes [] :edges []}])]
        (let [e (graph-cmd/dispatch "data" [] {} {:cwd "/p"})]
          (is (= '(graph-data) (second @seen)) "without options the call takes no map")
          (is (= {:nodes 0 :edges 0} (get-in e [:data :stats]))))))))

(deftest node-missing-is-graph-missing-exit-one
  (with-redefs [project-session/eval-ro (fn [& _] [{:nodes [{:id "a/b"}] :edges []} []])]
    (is (= :graph/missing (err-type #(graph-cmd/dispatch "node" ["nope"] {} {:cwd "/p"}))))
    (testing "the existing node answers with its node and edge lists"
      (let [e (graph-cmd/dispatch "node" ["a/b"] {} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= {:id "a/b"} (get-in e [:data :node])))
        (is (= [] (get-in e [:data :in])))))))

(deftest argument-and-option-errors-are-cli-usage
  (with-redefs [project-session/eval-ro (fn [& _] [{:nodes [] :edges []} []])]
    (is (= :cli/usage (err-type #(graph-cmd/dispatch "node" [] {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(graph-cmd/dispatch "node" ["a" "b"] {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(graph-cmd/dispatch "data" [] {:limit "0"} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(graph-cmd/dispatch "data" ["extra"] {} {:cwd "/p"}))))))
