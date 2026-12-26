(ns work.flow-test
  "`work/flow`: the package keeps its contract, a task goes from open to closed through its machine, and
   without the evidence of its tester it does not close, neither by the machine nor written by hand."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.package-contract.interface :as contracts]
            [kimun.scxml.interface :as scxml]
            [kimun.semantic-engine.interface.semantic-engine :as engine]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.vocabulary.interface.vocabulary :as vocabulary]))

(def root "kimun/packages/work/flow")
(def file (str root "/src/work/flow.clj"))

(deftest ring-1-contract-test
  (let [manifest (edn/read-string (slurp (str (fs/path root "pkg.edn"))))
        res (contracts/verify-ring1-package {:manifest manifest :sources [{:file file :text (slurp file)}]})]
    (is (true? (:ok res)) (pr-str (:findings res)))))

(def task-src
  "(ns t (:require [vocab.dcterms :as dcterms] [vocab.prov :as prov] [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [work.flow :as flow]))
   (rdf/type t/task flow/Task)
   (dcterms/title t/task \"Sumar\")
   (dcterms/description t/task \"la suma de 2 y 2 da 4\")
   (flow/phase t/task flow/open)")

(defn- open []
  (session/open {:host host/host :sources [{:file file :text (slurp file)} {:file "t/task.clj" :text task-src}]}))

(defn- db [s] (:db (session/snapshot s)))

(defn- ref [t] {:term t})

(defn- state! [s r a b]
  (session/transact! s [{:op :assert :r r :a (ref a) :b b :context "t" :how :declared :at nil}]))

(defn- replace! [s r a b]
  (let [old (first (filter #(and (= r (:r %)) (= a (:term (:a %)))) (scxml/standing (db s))))]
    (session/transact! s [{:op :assert :r r :a (ref a) :b b :context "t" :how :declared :at nil :replaces (:id old)}])))

(defn- results
  "What SHACL says of the graph of the session."
  [s]
  (:results (shacl/validate-shapes host/host (db s) (engine/engine) {:grammar-db (vocabulary/grammar-db)})))

(defn- violations
  "The ids (F1, F2…) of the rules the task or its evidence break."
  [s]
  (into (sorted-set)
        (comp (filter #(str/starts-with? (str (:focus %)) "t/"))
              (map #(re-find #"^F\d+" (str (:message %)))))
        (results s)))

(defn- step
  "Tries `event` on the task and, when the machine allows it, writes the new phase over the old one."
  [s event]
  (let [res (scxml/transition (db s) "work.flow/TaskLifecycle" "t/task" event {:shape-results #(results s)})]
    (when (:allowed? res)
      (session/transact! s (vec (for [m (:mutations res) v (:values m)]
                                  {:op :assert :r (:property m) :a (ref (:node m)) :b v :context "t"
                                   :how :declared :at nil :replaces (first (:replaces m))}))))
    res))

(defn- refused
  "The rules that hold `event` back: what the task owes, when the machine does not take it."
  [s event]
  (let [res (step s event)]
    (if (:allowed? res) :taken (violations s))))

(defn- phase [s] (:state (scxml/current-state (db s) "work.flow/TaskLifecycle" "t/task")))

(defn- evidence! [s id who verdict]
  (state! s "vocab.rdf/type" id (ref "work.flow/Evidence"))
  (state! s "vocab.dcterms/description" id "bb -e '(+ 2 2)' respondio 4")
  (state! s "vocab.prov/wasAttributedTo" id (ref who))
  (state! s "vocab.prov/value" id verdict)
  (state! s "vocab.prov/generated" "t/task" (ref id)))

(defn- invalidate! [s & ids]
  (doseq [id ids] (state! s "vocab.prov/wasInvalidatedBy" id (ref "t/task"))))

(defn- in-testing
  "A task of ana, tested by beto, already submitted."
  []
  (let [s (open)]
    (state! s "work.flow/executor" "t/task" (ref "t/ana"))
    (step s "start")
    (state! s "work.flow/tester" "t/task" (ref "t/beto"))
    (step s "submit")
    s))

(deftest a-task-goes-from-open-to-closed-and-only-with-its-evidence
  (let [s (open)]
    (is (= [] (filter #(= "work.flow/TaskLifecycle" (:machine %)) (scxml/check-machines (db s)))))
    (testing "no executor, it does not start"
      (is (= #{"F7"} (refused s "start"))))
    (state! s "work.flow/executor" "t/task" (ref "t/ana"))
    (is (= :taken (refused s "start")))
    (testing "without tester it is not submitted, and the executor cannot be it"
      (is (= #{"F8"} (refused s "submit")))
      (state! s "work.flow/tester" "t/task" (ref "t/ana"))
      (is (= #{"F4"} (refused s "submit"))))
    (replace! s "work.flow/tester" "t/task" (ref "t/beto"))
    (is (= :taken (refused s "submit")))
    (testing "without evidence it does not close"
      (is (= #{"F5"} (refused s "close")))
      (is (= "work.flow/testing" (phase s))))
    (testing "the executor's own word is not the tester's evidence"
      (evidence! s "t/e0" "t/ana" "pass")
      (is (= #{"F5"} (refused s "close"))))
    (testing "a failure does not close it, and after the rejection nothing old counts"
      (evidence! s "t/e1" "t/beto" "fail")
      (is (= #{"F10" "F5"} (refused s "close")))
      (is (= :taken (refused s "reject")))
      (is (= #{"F9"} (refused s "submit")))
      (invalidate! s "t/e0" "t/e1")
      (is (= :taken (refused s "submit"))))
    (testing "with a new passing evidence of the tester it closes, and stays closed"
      (is (= #{"F5"} (refused s "close")))
      (evidence! s "t/e2" "t/beto" "pass")
      (is (= :taken (refused s "close")))
      (is (= "work.flow/closed" (phase s)))
      (is (= :final (:reason (step s "drop"))))
      (is (= #{} (violations s))))))

(deftest a-pass-from-before-a-rejection-does-not-close
  (let [s (in-testing)]
    (evidence! s "t/e1" "t/beto" "pass")
    (is (= :taken (refused s "reject")) "rejecting asks for nothing")
    (is (= #{"F9"} (refused s "submit")))
    (invalidate! s "t/e1")
    (is (= :taken (refused s "submit")))
    (is (= #{"F5"} (refused s "close")))
    (is (= "work.flow/testing" (phase s)))
    (evidence! s "t/e2" "t/beto" "pass")
    (is (= :taken (refused s "close")))))

(deftest a-pass-of-a-replaced-tester-does-not-close
  (let [s (in-testing)]
    (evidence! s "t/e1" "t/beto" "pass")
    (replace! s "work.flow/tester" "t/task" (ref "t/carla"))
    (is (= #{"F5"} (refused s "close")))
    (evidence! s "t/e2" "t/carla" "pass")
    (is (= :taken (refused s "close")))))

(deftest a-task-closed-by-hand-without-evidence-is-a-violation
  (let [s (open)]
    (state! s "work.flow/executor" "t/task" (ref "t/ana"))
    (state! s "work.flow/tester" "t/task" (ref "t/beto"))
    (is (= #{} (violations s)))
    (replace! s "work.flow/phase" "t/task" (ref "work.flow/closed"))
    (is (= #{"F5"} (violations s)))))

(deftest a-dropped-task-says-why
  (let [s (open)]
    (is (= :taken (refused s "drop")))
    (is (= "work.flow/dropped" (phase s)))
    (is (= #{"F11"} (violations s)))
    (state! s "vocab.rdfs/comment" "t/task" "ya no hace falta")
    (is (= #{} (violations s)))))
