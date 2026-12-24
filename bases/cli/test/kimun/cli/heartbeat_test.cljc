(ns kimun.cli.heartbeat-test
  "`kimun stores heartbeat` end to end: an NDJSON stream of `stores sense`
   observations (`started`, `beat`/`error`, `stopped`) that writes nothing
   and validates options before streaming."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv] (:envelope (main/run argv env cwd)))
(defn- file [p & parts] (str (apply fs/path p parts)))

(defn- project
  "A store-free project with an anchored Markdown file."
  []
  (let [p (str (ktu/temp-dir "kimun-heartbeat-"))]
    (fs/create-dirs (file p "kimun"))
    (spit (file p "login.md") "# Login\n\n## Status\n\nopen\n")
    (spit (file p "kimun" "rules.clj")
          "(ns s.rules)\n(relation supports \"s\")\n(supports claim (at \"login.md\" [\"Login\" \"Status\"] {:type :paragraph :n 1}))\n")
    p))

(defn- stream*
  "Runs `stores heartbeat` with `argv` in-process: `{:envelope e :raw stdout}`."
  [p & argv]
  (let [e (atom nil)
        out (with-out-str (reset! e (apply run p "stores" "heartbeat" argv)))]
    {:envelope @e :raw out}))

(defn- stream
  "`stream*` plus `:lines`, every stdout line parsed as JSON."
  [p & argv]
  (let [r (apply stream* p argv)]
    (assoc r :lines (mapv #(json/parse-string % true) (remove str/blank? (str/split-lines (:raw r)))))))

(deftest the-stream-is-ndjson-and-repeats-the-observation-of-sense
  (let [p (project)
        {:keys [envelope lines raw]} (stream p "--interval" "0.1" "--beats" "2")
        [started b1 b2 stopped] lines
        sensed (:data (run p "stores" "sense"))]
    (is (= ["started" "beat" "beat" "stopped"] (mapv :event lines)))
    (is (str/ends-with? raw "\n"))
    (is (= {:event "started" :interval-ms 100 :beats 2}
           (select-keys started [:event :interval-ms :beats])))
    (is (= [1 2] (mapv :beat [b1 b2])))
    (is (= (json/parse-string (json/generate-string (dissoc sensed :observed-at)) true)
           (dissoc (:data b2) :observed-at))
        "a beat carries what `stores sense` reports")
    (is (= {:event "stopped" :reason "completed" :beats 2 :errors 0}
           (select-keys stopped [:event :reason :beats :errors])))
    (testing "the envelope is returned for exit code with {:streamed true}"
      (is (true? (:ok envelope)))
      (is (= "stores heartbeat" (:command envelope)))
      (is (true? (:streamed (meta envelope)))))))

(deftest writes-nothing-to-project
  (let [p (project)]
    (stream p "--interval" "0.1" "--beats" "2")
    (is (not (fs/exists? (file p ".kimun"))) "heartbeat creates no .kimun directory")))

(deftest bad-options-fail-before-any-record
  (let [p (project)]
    (doseq [argv [["--interval" "0"] ["--interval" "soon"] ["--beats" "0"] ["--beats" "x"]]]
      (let [{:keys [envelope raw]} (apply stream* p argv)]
        (is (= ["cli/usage" 6 ""] [(get-in envelope [:error :type]) (:exit envelope) raw]) (pr-str argv))
        (is (nil? (:streamed (meta envelope))) "a pre-stream failure is printed as the usual envelope")))))
