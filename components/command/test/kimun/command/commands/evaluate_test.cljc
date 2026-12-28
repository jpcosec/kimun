(ns kimun.command.commands.evaluate-test
  "The anchored evaluator's verbs over a temp project: symbols resolve by exact
   name, unique local name or declared title (ambiguous exit 2, missing exit 1 with
   suggestions), then related/rel/common reuse the graph traversals; the retired
   stubs name their replacement."
  (:require [babashka.fs :as fs]
            [babashka.process]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.test-util.interface :as ktu]))

(defn- run [dir & argv] (:envelope (command/run (vec argv) {"USER" "tester"} (str dir) test-sdk/base)))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-eval-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p (:require [vocab.dcterms :as dcterms]))\n"
               "(relation uses \"A uses B.\")\n"
               "(uses gateway auth)\n(uses gateway cache)\n(uses worker cache)\n"
               "(dcterms/title gateway \"Puerta de entrada\")\n"
               "(isa ui.a Thing)\n(isa ui.b Thing)\n"))
    dir))

(deftest symbols-resolve-and-verbs-reuse-the-graph
  (let [dir (project)]
    (testing "related: by exact name"
      (let [e (run dir "related" "gateway")]
        (is (true? (:ok e)) (pr-str e))
        (is (= #{"auth" "cache"} (set (remove #(clojure.string/starts-with? % "lit:") (map :node (get-in e [:data :neighbors]))))))))
    (testing "a declared title resolves too"
      (is (= "gateway" (get-in (run dir "related" "Puerta de entrada") [:data :term]))))
    (testing "rel and common"
      (is (= ["p/uses"] (mapv :relation (get-in (run dir "rel" "gateway" "cache") [:data :relations]))))
      (is (= ["cache"] (get-in (run dir "common" "gateway" "worker") [:data :common]))))
    (testing "missing is exit 1 with suggestions; never guessed"
      (let [e (run dir "related" "gatewy")]
        (is (= 1 (:exit e)) (pr-str e))
        (is (= "eval/missing" (get-in e [:error :type])))))
    (testing "check answers the facts about A and A's anchor states"
      (spit (str (fs/path dir "docs.md")) "# Gateway\n\nThe entry point.\n")
      (spit (str (fs/path dir "kimun" "a.clj")) "(ns a)\n(relation documented-in \"d\")\n(documented-in gateway (at \"docs.md\"))\n")
      (let [e (run dir "check" "gateway")]
        (is (true? (:ok e)) (pr-str e))
        (is (seq (get-in e [:data :facts])))
        (is (= ["docs.md"] (mapv #(get-in % [:anchor :path]) (get-in e [:data :anchors]))))))
    (testing "next on a term without a state machine is missing"
      (is (= 1 (:exit (run dir "next" "gateway")))))
    (testing "the retired stubs name their replacement"
      (doseq [v ["anchors" "derive"]]
        (let [e (run dir v)]
          (is (= 6 (:exit e)))
          (is (re-find #"was retired; use" (get-in e [:error :message]))))))))

;; Facts read in one context and shapes declared in another: only --context judges
;; the facts against those shapes.
(deftest check-judges-the-facts-against-the-shapes-of-another-context
  (if-not (fs/exists? (semantic/python-path))
    (is true "semantic adapter not installed here; pySHACL path skipped")
    (let [dir (ktu/temp-dir "kimun-eval-context-")
          data (str (fs/path dir "kimun" "datos.clj"))
          facts (fn [age]
                  (str "(ns datos (:require [vocab.rdf :as rdf]))\n"
                       "(relation age \"A has age B.\" {:kind :datatype})\n"
                       "(rdf/type bob Person)\n(age bob " age ")\n"))
          ;; a fact that breaks a shape is the failure check/violated (3) with the same data
          facts-of (fn [e] (if (:ok e) (get-in e [:data :facts]) (get-in e [:error :data :facts])))
          check (fn [& argv] (apply run dir "check" "bob" argv))
          age-value (fn [& argv]
                      (let [e (apply check argv)]
                        (is (or (:ok e) (= "check/violated" (get-in e [:error :type]))) (pr-str e))
                        (some #(when (= "datos/age" (:r %)) (name (:value %))) (facts-of e))))]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "formas.clj"))
            (str "(ns formas (:require [vocab.sh :as sh] [datos :as d]))\n"
                 "(sh/NodeShape PersonShape {sh/targetClass Person sh/property [{sh/path d/age sh/minInclusive 0}]})\n"))
      (spit data (facts -3))
      (is (= "unknown" (age-value)))
      (is (true? (:ok (check))) "no shape covers it: nothing is broken")
      (is (= "false" (age-value "--context" "formas")))
      (testing "a violation exits with 3, as doctor, and says the shape and what the engine said"
        (let [e (check "--context" "formas")]
          (is (= 3 (:exit e)))
          (is (= "check/violated" (get-in e [:error :type])))
          (is (re-find #"1 of \d+ facts about `bob` break a rule of context formas \(PersonShape\), judged with the facts of every context together: Value is not >= " (get-in e [:error :message])))
          (is (= "bob" (get-in e [:error :data :term])))))
      (spit data (facts 3))
      (is (= "true" (age-value "--context" "formas")))
      (is (true? (:ok (check "--context" "formas")))))))

(defn- git! [dir & args]
  (let [r (apply babashka.process/shell {:dir (str dir) :out :string :err :string :continue true} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git: " (:err r)) {:args args})))))

(deftest next-shows-and-advances-a-state-machine-revertibly
  (let [dir (ktu/temp-dir "kimun-eval-next-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "lifecycle.clj"))
          (slurp "components/scxml/test/kimun/scxml/item_lifecycle.clj"))
    (git! dir "init" "-q") (git! dir "config" "user.email" "t@e") (git! dir "config" "user.name" "t")
    (git! dir "add" "-A") (git! dir "commit" "-qm" "base")
    (testing "next shows the state and the events it accepts"
      (let [e (run dir "next" "lifecycle/item-a")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "lifecycle/active" (get-in e [:data :state])))
        (is (some #{"submit"} (get-in e [:data :events])))))
    (testing "--advance takes the transition through the activity log"
      (let [e (run dir "next" "lifecycle/item-a" "--advance" "--event" "submit")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "lifecycle/review" (get-in e [:data :to]))))
      (is (= "lifecycle/review" (get-in (run dir "next" "lifecycle/item-a") [:data :state]))))
    (testing "history revert undoes the advance"
      (let [acts (get-in (run dir "history" "list") [:data :activities])
            last-group (:id (last acts))]
        (is (seq acts))
        (doseq [a (reverse acts)] (run dir "history" "revert" (:id a)))
        (is (= "lifecycle/active" (get-in (run dir "next" "lifecycle/item-a") [:data :state])))))))

(deftest next-refuses-to-advance-a-subject-that-violates-its-shapes
  (if-not (fs/exists? (semantic/python-path))
    (is true "semantic adapter not installed here; pySHACL path skipped")
    (let [dir (ktu/temp-dir "kimun-eval-guard-")
          file (str (fs/path dir "kimun" "piezas.clj"))
          base (str "(ns piezas (:require [vocab.rdf :as rdf] [vocab.sh :as sh] [vocab.scxml :as scxml]))\n"
                    "(relation estado \"State of A.\" {:kind :object})\n"
                    "(relation evidencia \"Evidence of A.\" {:kind :datatype})\n"
                    "(sh/NodeShape TieneEvidencia {sh/targetClass Pieza sh/property [{sh/path evidencia sh/minCount 1}]})\n"
                    "(rdf/type Vida scxml/scxml)\n(sh/targetClass Vida Pieza)\n(sh/path Vida estado)\n"
                    "(scxml/initial Vida pendiente)\n(scxml/state Vida pendiente)\n(scxml/final Vida hecha)\n"
                    "(scxml/transition pendiente t-implement)\n(scxml/event t-implement \"implement\")\n"
                    "(scxml/cond t-implement \"conforms\")\n(scxml/target t-implement hecha)\n"
                    "(rdf/type x Pieza)\n(estado x pendiente)\n")
          advance #(run dir "next" "x" "--advance" "--event" "implement")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit file base)
      (git! dir "init" "-q") (git! dir "config" "user.email" "t@e") (git! dir "config" "user.name" "t")
      (git! dir "add" "-A") (git! dir "commit" "-qm" "base")
      (let [e (advance)]
        (is (= 3 (:exit e)) (pr-str e))
        (is (= [{:transition "t-implement" :why {:nonconforming ["TieneEvidencia"]}}]
               (get-in e [:error :data :blocked]))))
      (is (= "pendiente" (get-in (run dir "next" "x") [:data :state])) "nothing was written")
      (spit file (str base "(evidencia x \"test verde\")\n"))
      (let [e (advance)]
        (is (true? (:ok e)) (pr-str e))
        (is (= "hecha" (get-in e [:data :to])))))))
