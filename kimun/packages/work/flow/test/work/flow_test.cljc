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

(defn- step
  "Tries `event` on the task and, when the machine allows it, writes the new phase over the old one."
  [s event]
  (let [res (:value (session/eval! s (list 'scxml-transition "work.flow/TaskLifecycle" "t/task" event)))]
    (when (:allowed? res)
      (session/transact! s (vec (for [m (:mutations res) v (:values m)]
                                  {:op :assert :r (:property m) :a (ref (:node m)) :b v :context "t"
                                   :how :declared :at nil :replaces (first (:replaces m))}))))
    res))

(defn- phase [s] (:state (scxml/current-state (db s) "work.flow/TaskLifecycle" "t/task")))

(defn- evidence! [s id who verdict]
  (state! s "vocab.rdf/type" id (ref "work.flow/Evidence"))
  (state! s "vocab.dcterms/description" id "bb -e '(+ 2 2)' respondio 4")
  (state! s "vocab.prov/wasAttributedTo" id (ref who))
  (state! s "vocab.prov/value" id verdict)
  (state! s "vocab.prov/generated" "t/task" (ref id)))

(defn- violations
  "The messages of the shapes the task or its evidence break."
  [s]
  (->> (shacl/validate-shapes host/host (db s) (engine/engine) {:grammar-db (vocabulary/grammar-db)})
       :results
       (filter #(str/starts-with? (str (:focus %)) "t/"))
       (map #(str (:message %)))
       set))

(deftest a-task-goes-from-open-to-closed-and-only-with-its-evidence
  (let [s (open)]
    (is (= [] (filter #(= "work.flow/TaskLifecycle" (:machine %)) (scxml/check-machines (db s)))))
    (testing "no executor, it does not start"
      (is (= :blocked (:reason (step s "start")))))
    (state! s "work.flow/executor" "t/task" (ref "t/ana"))
    (is (:allowed? (step s "start")))
    (testing "the executor cannot be its own tester"
      (state! s "work.flow/tester" "t/task" (ref "t/ana"))
      (is (= :blocked (:reason (step s "submit"))))
      (is (some #(str/starts-with? % "F4") (violations s))))
    (let [s (doto (open) (state! "work.flow/executor" "t/task" (ref "t/ana")))]
      (step s "start")
      (state! s "work.flow/tester" "t/task" (ref "t/beto"))
      (is (:allowed? (step s "submit")))
      (testing "without evidence it does not close"
        (is (= :blocked (:reason (step s "close"))))
        (is (= "work.flow/testing" (phase s))))
      (testing "the executor's own word is not the tester's evidence"
        (evidence! s "t/e0" "t/ana" "pass")
        (is (= :blocked (:reason (step s "close")))))
      (testing "a failure sends it back, it does not close it"
        (evidence! s "t/e1" "t/beto" "fail")
        (is (= :blocked (:reason (step s "close"))))
        (is (:allowed? (step s "reject")))
        (is (= "work.flow/doing" (phase s)))
        (is (:allowed? (step s "submit"))))
      (testing "with the tester's passing evidence it closes, and stays closed"
        (evidence! s "t/e2" "t/beto" "pass")
        (is (:allowed? (step s "close")))
        (is (= "work.flow/closed" (phase s)))
        (is (= :final (:reason (step s "drop"))))
        (is (= #{} (violations s)))))))

(deftest a-task-closed-by-hand-without-evidence-is-a-violation
  (let [s (open)
        old (first (filter #(= "work.flow/phase" (:r %)) (:propositions (db s))))]
    (is (= #{} (violations s)))
    (session/transact! s [{:op :assert :r "work.flow/phase" :a (ref "t/task") :b (ref "work.flow/closed")
                           :context "t" :how :declared :at nil :replaces (:id old)}])
    (is (some #(str/starts-with? % "F5") (violations s)))
    (is (seq (scxml/check-changes (db s))) "and no transition leads there")))

(deftest a-dropped-task-says-why
  (let [s (open)]
    (is (= :blocked (:reason (step s "drop"))))
    (state! s "vocab.rdfs/comment" "t/task" "ya no hace falta")
    (is (:allowed? (step s "drop")))
    (is (= "work.flow/dropped" (phase s)))))
