(ns kimun.command.commands.fields-test
  "Direct tests of `kimun.face.cli.commands.fields`: dispatch aliases, usage errors and the
   target parser reached before any project session opens."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.fields :as fields-cmd]
            [kimun.document-fields.core :as models]
            [kimun.project-session.interface :as project-session]
            [kimun.workspace.interface :as ws]
            [kimun.test-util.interface :as ktu]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-maps-aliases-and-rejects-unknown
  (is (= #{"get" "show" "set" "create" "update"} (set (keys fields-cmd/commands))))
  (is (= (fields-cmd/commands "get") (fields-cmd/commands "show")))
  (is (= (fields-cmd/commands "set") (fields-cmd/commands "create")))
  (is (= (fields-cmd/commands "set") (fields-cmd/commands "update")))
  (let [e (fields-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type])))))

(deftest missing-arguments-are-usage-errors
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" [] {} {:cwd "/p"}))))
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" ["docs/a.md"] {} {:cwd "/p"}))))
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "set" ["docs/a.md" "x"] {} {:cwd "/p"}))))
  (testing "a docs/<path>/<field> target needs both parts"
    (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" ["docs/only"] {} {:cwd "/p"}))))))

;; Local-session tests (merged from parallel fields_test version).

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(defn- session
  "A fake project session: `with-project-session` calls `f` with it and `eval-in-session` answers
   what `set-field` reads."
  [value]
  (fn [_root _opts f] (f {:session {:fake true}})))

(deftest dispatch-answers-missing-and-unknown-subcommands
  (let [e (fields-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= "cli/usage" (get-in e [:error :type])))
    (is (= 6 (:exit e)))
    (is (= ["create" "get" "set" "show" "update"] (get-in e [:error :data :known]))))
  (is (= 6 (:exit (fields-cmd/dispatch nil [] {} {})))))

(deftest get-reads-a-field-and-accepts-the-single-arg-form
  (let [root (str (ktu/temp-dir "kimun-fields-"))
        doc (fs/path root "sub" "x.md")]
    (fs/create-dirs (fs/parent doc))
    (spit (str doc) "---\ntitle: T\n---\n# X\n")
    (with-redefs [project-session/project-root (fn [_] root)
                  project-session/with-project-session (session nil)
                  models/session-db identity
                  models/linked-projection (fn [_ _ rel] {:name (if (= rel "sub/x.md") "Note" "Other")})
                  models/raw-fields (fn [_ _] {"title" "T"})]
      (testing "DOC FIELD"
        (let [e (fields-cmd/dispatch "get" ["sub/x.md" "title"] {} {:cwd root})]
          (is (true? (:ok e)) (pr-str e))
          (is (= "fields get" (:command e)))
          (is (= {:doc "sub/x.md" :projection "Note" :model "Note" :field "title"
                  :path "title" :value "T"}
                 (:data e)))))
      (testing "the single-arg docs/…/field form"
        (let [e (fields-cmd/dispatch "show" ["docs/sub/x.md/title"] {} {:cwd root})]
          (is (true? (:ok e)) (pr-str e))
          (is (= "sub/x.md" (get-in e [:data :doc])))
          (is (= "title" (get-in e [:data :field]))))))))

(deftest get-reports-missing-projection-file-field-and-args
  (let [root (str (ktu/temp-dir "kimun-fields2-"))]
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "docs" "x.md")) "---\ntitle: T\n---\n")
    (with-redefs [project-session/project-root (fn [_] root)
                  project-session/with-project-session (session nil)
                  models/session-db identity]
      (testing "no args at all is usage"
        (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" [] {} {:cwd root}))))
        (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" ["docs/x.md"] {} {:cwd root})))))
      (with-redefs [models/linked-projection (fn [_ _ _] {:name "Note"})
                    models/raw-fields (fn [_ _] {"title" "T"})]
        (testing "a file that does not exist"
          (is (= :docs/missing
                 (err-type #(fields-cmd/dispatch "get" ["docs/nope.md" "title"] {} {:cwd root})))))
        (testing "a field the projection does not read"
          (is (= :fields/missing
                 (err-type #(fields-cmd/dispatch "get" ["docs/x.md" "nope"] {} {:cwd root}))))))
      (with-redefs [models/linked-projection (fn [_ _ _] nil)]
        (testing "a document with no linked projection"
          (is (= :docs/missing
                 (err-type #(fields-cmd/dispatch "get" ["docs/x.md" "title"] {} {:cwd root})))))))))

(deftest set-parses-the-value-and-answers-what-it-wrote
  (let [root (str (ktu/temp-dir "kimun-fields3-"))
        seen (atom nil)]
    (with-redefs [project-session/project-root (fn [_] root)
                  project-session/with-project-session (session nil)
                  ws/eval-in-session (fn [_ form]
                                       (reset! seen form)
                                       {:value {:projection "Note" :written true :content-hash "abcd"
                                                :values {"tags" "stored"}}})]
      (testing "the VALUE token goes to write-projection! as typed; the answer is what was stored"
        (let [e (fields-cmd/dispatch "set" ["docs/x.md" "tags" "{a: 1}"] {} {:cwd root})]
          (is (true? (:ok e)) (pr-str e))
          (is (= "fields set" (:command e)))
          (is (= {:doc "docs/x.md" :projection "Note" :model "Note" :field "tags" :path "tags"
                  :value "stored" :written true :content-hash "abcd"}
                 (:data e)))
          (is (= "docs/x.md" (second @seen)))
          (is (= {} (nth @seen 2)))
          (is (= {:raw {"tags" "{a: 1}"}} (nth @seen 3)))))
      (testing "the v1 aliases create/update are the same command"
        (is (true? (:ok (fields-cmd/dispatch "update" ["docs/x.md" "title" "T"] {} {:cwd root})))))
      (testing "a missing VALUE is usage"
        (is (= :cli/usage
               (err-type #(fields-cmd/dispatch "set" ["docs/x.md" "title"] {} {:cwd root}))))))))
