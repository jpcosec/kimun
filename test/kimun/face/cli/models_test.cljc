(ns kimun.face.cli.models-test
  "`kimun models list` and `kimun models show NAME`: the `(def-projection …)` models a project
   declares, and the rules of one. The fixture project of the projection tests declares NoteDoc."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.test-util :as ktu]))

(defn- fixture-project
  "A copy of `test/fixtures/projection` in a temporary directory (it declares NoteDoc)."
  []
  (let [tmp (fs/create-temp-dir {:prefix "kimun-models-cli-"})]
    (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
    (str tmp)))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(deftest models-list-names-what-the-project-declares
  (let [dir (fixture-project)
        e (run-cli dir "models" "list" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "models list" (:command e)))
    (is (= 1 (get-in e [:data :count])))
    (let [m (first (get-in e [:data :models]))]
      (is (= "NoteDoc" (:name m)))
      (is (= "note.model/Note" (:class m)))
      (is (= "note.model/NoteShape" (:shape m)))
      (is (some #{"body"} (:fields m)) "the fields the projection reads"))))

(deftest models-show-answers-the-rules-of-one
  (let [dir (fixture-project)]
    (testing "a declared model: class, shape, template and its rules"
      (let [e (run-cli dir "models" "show" "NoteDoc" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "NoteDoc" (get-in e [:data :projection])))
        (is (= "note.model/Note" (get-in e [:data :class])))
        (is (seq (get-in e [:data :rules])))))
    (testing "an unknown name is models/unknown with exit 1"
      (let [e (run-cli dir "models" "show" "Nope" "--format" "json")]
        (is (false? (:ok e)))
        (is (= "models/unknown" (get-in e [:error :type])))
        (is (= 1 (:exit e)))
        (is (= ["NoteDoc"] (get-in e [:error :data :known])))))
    (testing "no name and an unknown subcommand are cli/usage with exit 6"
      (let [e (run-cli dir "models" "show" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e))))
      (let [e (run-cli dir "models" "nope" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= ["list" "show"] (get-in e [:error :data :known])))))))
