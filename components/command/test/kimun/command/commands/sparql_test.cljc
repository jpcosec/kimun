(ns kimun.command.commands.sparql-test
  "Direct tests of `kimun.face.cli.commands.sparql`: the query from tokens or `-f FILE`,
   the usage errors, `--context`/`--limit` and the read-only answer over a real small project."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.sparql :as sparql-cmd]
            [kimun.test-util.interface :as ktu]))

(defn- project! []
  (let [root (str (ktu/temp-dir "kimun-sparql-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (spit (str (fs/path root "kimun" "app.clj"))
          (str "(ns app)\n(relation depends-on \"d\")\n(depends-on a/b c/d)\n"))
    root))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest ask-query-from-the-positional-tokens
  (let [root (project!)]
    (let [e (sparql-cmd/dispatch "ASK" ["{ ?s ?p ?o }"] {} {:cwd root})]
      (is (true? (:ok e)) (pr-str e))
      (is (= "sparql" (:command e)))
      (is (= :ask (get-in e [:data :form])))
      (is (true? (get-in e [:data :boolean])))
      (is (map? (get-in e [:data :looked]))))))

(deftest query-from-a-file-and-its-missing-file-error
  (let [root (project!)]
    (spit (str (fs/path root "q.rq")) "ASK { ?s ?p ?o }\n")
    (testing "-f FILE reads the query from the file"
      (let [e (sparql-cmd/dispatch nil [] {:file "q.rq"} {:cwd root})]
        (is (true? (:ok e)) (pr-str e))
        (is (= :ask (get-in e [:data :form])))))
    (testing "a file that is not there is :file/not-found"
      (is (= :file/not-found
             (err-type #(sparql-cmd/dispatch nil [] {:file "nope.rq"} {:cwd root})))))))

(deftest usage-errors-come-before-any-session
  (let [root (project!)]
    (is (= :cli/usage (err-type #(sparql-cmd/dispatch nil [] {} {:cwd root})))
        "no query and no -f")
    (is (= :cli/usage (err-type #(sparql-cmd/dispatch nil [" "] {} {:cwd root})))
        "blank query")
    (is (= :cli/usage (err-type #(sparql-cmd/dispatch "ASK" ["{?s ?p ?o}"] {:limit "0"} {:cwd root})))
        "--limit 0")
    (is (= :cli/usage (err-type #(sparql-cmd/dispatch "ASK" ["{?s ?p ?o}"] {:limit "abc"} {:cwd root})))
        "non-numeric --limit")))

(deftest context-and-limit-are-accepted
  (let [root (project!)]
    (let [e (sparql-cmd/dispatch "ASK" ["{ ?s ?p ?o }"]
                                 {:context "app, other" :limit 5} {:cwd root})]
      (is (true? (:ok e)) (pr-str e))
      (is (= :ask (get-in e [:data :form]))))))
