(ns kimun.cli.first-steps-test
  "What someone who just arrived needs: the help of the command asked about, where to
   start, what `declare read` read, and one signature for every write."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.main :as cli]
            [kimun.host.interface :as host]
            [kimun.service.in-process :as main]
            [kimun.surface.interface :as surface]
            [kimun.test-util.interface :as ktu]))

(defn- help [& argv]
  (get-in (cli/answered-here (vec argv) {} ".") [:envelope :data :usage]))

(deftest help-shows-only-what-was-asked
  (testing "a group"
    (doseq [argv [["declare" "--help"] ["declare" "-h"] ["help" "declare"]]]
      (let [text (apply help argv)]
        (is (str/includes? text "declare read") (pr-str argv))
        (is (str/includes? text "declare add") (pr-str argv))
        (is (not (str/includes? text "graph ")) (pr-str argv)))))
  (testing "a subcommand"
    (let [text (help "graph" "edges-to" "--help")]
      (is (str/includes? text "graph edges-to NODE"))
      (is (not (str/includes? text "edges-from"))))
    (is (not (str/includes? (help "declare" "read" "-h") "declare add"))))
  (testing "a group usage does not have answers the whole of it"
    (is (= surface/usage (help "nope" "--help")))
    (is (= surface/usage (help "--help"))))
  (testing "how to start"
    (is (str/includes? (help "help" "start") "declare read"))))

(def ^:private env {"USER" "tester" "KIMUN_AUTHOR" "Ana"})

;; the service binds the environment of the caller around every command; so does this
(defn- run-cli [cwd & argv]
  (:envelope (host/call-with env (str cwd) #(main/run (vec argv) env (str cwd)))))

(deftest every-group-has-its-own-help
  (let [message (get-in (run-cli (ktu/temp-dir "kimun-groups-") "nope") [:error :message])
        groups (str/split (second (str/split message #"known groups: ")) #", ")]
    (is (< 20 (count groups)) message)
    (doseq [group groups]
      (is (not= surface/usage (surface/help [group])) group))))

(deftest init-says-how-to-start
  (let [dir (ktu/temp-dir "kimun-start-")]
    (is (str/includes? (get-in (run-cli dir "init") [:error :message]) "kimun help start"))
    (is (not (str/includes? (get-in (run-cli dir "nope") [:error :message]) "kimun help start")))))

(deftest add-and-remove-sign-the-same
  (let [dir (ktu/temp-dir "kimun-actor-")
        form "(owns ana repo)"]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj")) "(ns p)\n(relation owns \"d\")\n")
    (is (true? (:ok (run-cli dir "declare" "add" "--to" "kimun/p.clj" form))))
    (is (true? (:ok (run-cli dir "declare" "remove" "--to" "kimun/p.clj" form))))
    (is (true? (:ok (run-cli dir "eval" "(write-file! \"a.md\" \"x\\n\")"))))
    (is (= ["Ana" "Ana" "Ana"]
           (map :actor (get-in (run-cli dir "history" "list") [:data :activities]))))))

(deftest declare-read-says-how-many-documents-it-read
  (let [dir (ktu/temp-dir "kimun-read-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (doseq [n ["a" "b" "bad"]] (spit (str (fs/path dir "docs" (str n ".md"))) (str "# " n "\n")))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p)\n(relation named \"d\")\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [doc] (if (= \"docs/bad.md\" (:path doc)) (throw (ex-info \"no\" {})) (named (:path doc) x))))\n"))
    (let [summary (get-in (run-cli dir "declare" "read") [:data :summary])]
      (is (= [2 1] ((juxt :documents-read :documents-failed) summary)) (pr-str summary)))))
