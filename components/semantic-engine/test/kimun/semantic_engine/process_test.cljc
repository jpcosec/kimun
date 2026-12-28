(ns kimun.semantic-engine.process-test
  "Tests for `kimun.semantic-engine.process` against the real Python adapter
   (`adapters/semantic/`, `bb semantic-env`): health and reuse of one process,
   parse with its error line, serialize, isomorphic over the compiler's output,
   the timeout, the restart after the process is killed and the error when the
   interpreter is missing. Without the adapter the tests are skipped with a
   message, except under CI (`$CI`), where they fail."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.semantic-engine.engine :as engine]
            [kimun.semantic-engine.process :as process]
            [kimun.rdf.interface.turtle :as t]
            [kimun.rdf.turtle-test :as tt]))

(defn- error-of
  "The ex-data of what `f` throws, or `::none`."
  [f]
  (try (f) ::none
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(defn available?
  "True when the adapter answers; prints why the caller skips when it does not
   (and fails under CI, where `bb semantic-env` must have run)."
  []
  (let [e (error-of #(engine/health (process/engine)))]
    (cond
      (not= :semantic/unavailable (:type e)) true
      (System/getenv "CI") (do (is false (str "semantic adapter unavailable under CI: " (pr-str e))) false)
      :else (do (println "SKIP semantic adapter tests:" (:python e) "missing; run `bb semantic-env`") false))))

(deftest health-and-one-reused-process
  (when (available?)
    (let [en (process/engine)
          h (engine/health en)]
      (is (= "7.6.0" (:rdflib h)))
      (doseq [k [:python :owlrl :pyshacl :pyoxigraph]]
        (is (and (string? (get h k)) (seq (get h k))) (str k)))
      (is (= (:pid h) (process/running-pid)))
      (is (= (:pid h) (:pid (engine/health (process/engine)))) "a second engine reuses the process"))))

(deftest parse-serialize-and-errors
  (when (available?)
    (let [en (process/engine)]
      (is (= {:triples 1 :graphs []} (engine/parse en "<urn:a> <urn:b> <urn:c> .\n" :nt)))
      (is (= {:triples 1 :graphs ["urn:g"]} (engine/parse en "GRAPH <urn:g> { <urn:a> <urn:b> <urn:c> . }" :trig)))
      (testing "a syntax error carries its line"
        (let [e (error-of #(engine/parse en "@prefix x: <urn:x:> .\n\nx:a x:b ;; oops\n" :turtle))]
          (is (= :semantic/parse-error (:type e)))
          (is (= 3 (:line e)))
          (is (string? (:message e)))))
      (is (= :semantic/bad-request (:type (error-of #(engine/parse en "x" :json-ld)))))
      (is (= :semantic/unknown-op (:type (error-of #(process/request! "nope" {})))))
      (testing "the process keeps serving after an error"
        (let [nq (:text (engine/serialize en "GRAPH <urn:g> { <urn:a> <urn:b> \"t\"@es . }" :trig :nquads))]
          (is (= "<urn:a> <urn:b> \"t\"@es <urn:g> ." (str/trim nq)))))
      (testing "triples extracts sorted RDF terms"
        (let [r (engine/triples en "@prefix ex: <urn:ex:> .\nex:b ex:p \"hola\"@es .\nex:a ex:p ex:c .\n" :turtle)]
          (is (= [{:s {:iri "urn:ex:a"} :p {:iri "urn:ex:p"} :o {:iri "urn:ex:c"}}
                  {:s {:iri "urn:ex:b"} :p {:iri "urn:ex:p"} :o {:literal "hola" :datatype nil :lang "es"}}]
                 (:triples r))))))))

(deftest isomorphic-round-trip-of-the-compiler
  (when (available?)
    (let [en (process/engine)
          d (tt/fixture-db)]
      (doseq [fmt [:trig :turtle]]
        (let [out (t/compile-db d {:format fmt})
              ref-out (t/compile-nquads d {:format fmt})]
          (is (= {:triples (:triples out) :graphs (if (= :trig fmt)
                                                     ["urn:kimun:context:kimun.provenance"
                                                      "urn:kimun:context:people"
                                                      "urn:kimun:context:vocab.ex"]
                                                     [])}
                 (engine/parse en (:text out) fmt)))
          (is (= {:isomorphic true :only-a [] :only-b []}
                 (engine/isomorphic en {:text (:text out) :format fmt} {:text (:text ref-out) :format :nquads}))
              (name fmt))))
      (testing "a difference is reported line by line"
        (let [out (t/compile-db d {:format :trig})
              ref-text (str/replace (:text (t/compile-nquads d {:format :trig})) "\"A likes B.\"" "\"A likes C.\"")
              r (engine/isomorphic en {:text (:text out) :format :trig} {:text ref-text :format :nquads})]
          (is (false? (:isomorphic r)))
          (is (= ["<urn:kimun:term:people%2Flikes> <http://www.w3.org/2000/01/rdf-schema#comment> \"A likes B.\" <urn:kimun:context:people> ."]
                 (:only-a r)))
          (is (= ["<urn:kimun:term:people%2Flikes> <http://www.w3.org/2000/01/rdf-schema#comment> \"A likes C.\" <urn:kimun:context:people> ."]
                 (:only-b r))))))))

(deftest timeout-stops-the-process
  (when (available?)
    (let [big (apply str (for [i (range 20000)] (str "<urn:s:" i "> <urn:p> <urn:o:" i "> .\n")))
          before (:pid (engine/health (process/engine)))
          e (error-of #(engine/parse (process/engine {:timeout-ms 1}) big :nt))]
      (is (= :semantic/timeout (:type e)))
      (is (= 1 (:timeout-ms e)))
      (is (nil? (process/running-pid)) "the process was stopped")
      (let [after (:pid (engine/health (process/engine)))]
        (is (and after (not= before after)) "the next call starts a new one")))))

(deftest restart-after-the-process-dies
  (when (available?)
    (let [en (process/engine)
          before (:pid (engine/health en))]
      (process/kill!)
      (let [e (error-of #(engine/health en))]
        (is (= :semantic/process-died (:type e)))
        (is (string? (:python e))))
      (let [after (:pid (engine/health en))]
        (is (and after (not= before after)))))))

(deftest sparql-sends-the-text-only-when-the-adapter-lacks-it
  (when (available?)
    (let [en (process/engine)
          data {:text "<urn:a> <urn:b> <urn:c> .\n" :format :nt}
          request! process/request!
          sent (atom [])
          ask (fn [data]
                (reset! sent [])
                (let [r (with-redefs [process/request! (fn [op args opts]
                                                         (swap! sent conj (contains? (:data args) :text))
                                                         (request! op args opts))]
                          (engine/sparql en data "ASK { <urn:a> <urn:b> <urn:c> }"))]
                  [(:boolean r) @sent]))]
      (engine/close en)
      (is (= [true [false true]] (ask data)) "a new process gets the text")
      (is (= [true [false]] (ask data)) "the text it holds is not sent again")
      (is (= [false [false true]] (ask (assoc data :text "<urn:a> <urn:b> <urn:d> .\n"))) "another graph is sent")
      (let [before (process/running-pid)]
        (process/kill!)
        (is (= [true [false true]] (ask data)) "a killed process gets the text again, with no error")
        (is (not= before (process/running-pid))))
      (testing "errors of the query come through"
        (is (= :semantic/query-error (:type (error-of #(engine/sparql en data "SELECT ?x WHERE {")))))
        (is (= :semantic/read-only (:type (error-of #(engine/sparql en data "CLEAR ALL")))))))))

(deftest unavailable-names-the-path-and-the-command
  (engine/close (process/engine))
  (with-redefs [process/python-path (constantly "/nonexistent/kimun-semantic/python")]
    (let [e (error-of #(engine/health (process/engine)))]
      (is (= :semantic/unavailable (:type e)))
      (is (= "/nonexistent/kimun-semantic/python" (:python e)))
      (is (= "bb semantic-env" (:create e)))
      (is (= :interpreter (:missing e)))
      (is (str/includes? (str (:adapter e)) "adapters/semantic")))))

(deftest a-missing-package-is-not-blamed-on-the-interpreter
  (engine/close (process/engine))
  (with-redefs [process/adapter-dir (constantly "/nonexistent/adapters/semantic")]
    (is (= {:type :semantic/unavailable :missing :package :adapter "/nonexistent/adapters/semantic"}
           (select-keys (error-of #(engine/health (process/engine))) [:type :missing :adapter])))))
