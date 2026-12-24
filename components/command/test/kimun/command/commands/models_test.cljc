(ns kimun.command.commands.models-test
  "Direct tests of `kimun.face.cli.commands.models`: dispatch, `models list` with/without counts
   and `models show` for a declared projection and for an unknown one."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.models :as models-cmd]
            [kimun.project-session.interface :as project-session]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-rejects-unknown-subcommands
  (let [e (models-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type])))
    (is (= ["add-field" "check" "list" "remove-field" "show"]
           (get-in e [:error :data :known]))))
  (testing "a missing subcommand is also cli/usage"
    (let [e (models-cmd/dispatch nil [] {} {})]
      (is (= "cli/usage" (get-in e [:error :type])))
      (is (= 6 (:exit e))))))

(deftest list-cmd-orders-models-and-adds-counts-only-with-the-flag
  (let [seen (atom [])
        ps [{:name 'Note :spec {:class "Note" :shape "NoteShape"
                                 :fields {:body {:key :body} :title {:key :title}}}}
            {:name 'Doc :spec {:class "Doc" :shape "DocShape" :fields {}}}]
        counts [{:projection "Note" :files 3 :read 2 :unreadable 1}]]
    (with-redefs [project-session/eval-ro (fn [_ cwd sexpr]
                                       (swap! seen conj [cwd sexpr])
                                       (if (= sexpr '(vec (projections))) [ps] [counts]))]
      (let [e (models-cmd/dispatch "list" [] {} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "models list" (:command e)))
        (is (= 2 (get-in e [:data :count])))
        (is (= ["Doc" "Note"] (mapv (comp str :name) (get-in e [:data :models]))))
        (is (not (contains? (:data e) :counts)))
        (is (= ["body" "title"] (get-in e [:data :models 1 :fields]))))
      (reset! seen [])
      (let [e (models-cmd/dispatch "list" [] {:counts true} {:cwd "/p"})]
        (is (= 2 (count @seen)) "with --counts it also reads projection-report")
        (is (= true (get-in e [:data :counts])))
        (let [note (first (filter #(= 'Note (:name %)) (get-in e [:data :models])))]
          (is (= 3 (:documents note)))
          (is (= 2 (:read note)))
          (is (= 1 (:unreadable note))))))))

(deftest show-cmd-finds-one-projection-and-fails-unknown-or-bad-args
  (with-redefs [project-session/eval-ro (fn [_ _ sexpr]
                                     (if (= sexpr '(vec (projections)))
                                       [[{:name 'Note :spec {:template "T"}}]]
                                       [{:class "Note" :shape "NoteShape" :fields {}}]))]
    (let [e (models-cmd/dispatch "show" ["Note"] {} {:cwd "/p"})]
      (is (true? (:ok e)))
      (is (= "models show" (:command e)))
      (is (= "Note" (get-in e [:data :class])))
      (is (= "T" (get-in e [:data :template]))))
    (let [e (models-cmd/dispatch "show" ["Missing"] {} {:cwd "/p"})]
      (is (false? (:ok e)))
      (is (= 1 (:exit e)))
      (is (= "models/unknown" (get-in e [:error :type])))
      (is (= ["Note"] (get-in e [:error :data :known]))))
    (is (= :cli/usage (err-type #(models-cmd/dispatch "show" [] {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(models-cmd/dispatch "show" ["A" "B"] {} {:cwd "/p"}))))))
