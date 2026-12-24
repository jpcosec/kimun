(ns kimun.reasoner.core-test
  "Tests for `kimun.reasoner.core` and SDK `(reason)` / `(correct!)`:
   OWL RL domain inference as `:calculated`, removal on re-run after withdrawing
   support, user corrections persisted in `kimun/corrections.clj`, and error
   contracts."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.contributor.interface.sdk :as contributor-sdk]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.vocabulary.interface.sdk :as vocabulary-sdk]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [contributor-sdk/group vocabulary-sdk/group] []))

(defn- eval-cli [dir expr]
  (:envelope (command/run ["eval" "--format" "json" "--" expr] {} (str dir) test-sdk/base)))

(deftest owlrl-reason-adds-removes-and-respects-corrections
  (let [dir (ktu/temp-dir "kimun-reason-")
        dom-file (fs/path dir "kimun/model.clj")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str dom-file)
          (str "(ns demo.model\n"
               "  (:require [vocab.rdfs :as rdfs]))\n"
               "(relation writes \"A writes B.\")\n"
               "(rdfs/domain writes Author)\n"
               "(writes ana book)\n"))
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (testing "rdfs:domain + use deduces (vocab.rdf/type ana Author) as :calculated"
          (let [r (:value (session/eval! s "(reason)"))
                ps (filter #(= "kimun.reasoned" (:context %))
                           (:propositions (:db (session/snapshot s))))
                type-p (first (filter #(and (= "vocab.rdf/type" (:r %))
                                            (= {:term "ana"} (:a %))
                                            (= {:term "Author"} (:b %)))
                                      ps))]
            (is (str/starts-with? (str (:engine r)) "owlrl "))
            (is (pos? (:added r)))
            (is (zero? (:removed r)))
            (is (some? type-p))
            (is (= :calculated (:how type-p)))
            (is (= (:engine r) (:by type-p)))

            (testing "correct! declares (correction prop:<id> reason) and blocks re-assertion"
              (let [cr (:value (session/eval! s (str "(correct! " (pr-str (:id type-p)) " \"not an author\" {:by \"jp\"})")))
                    corr-text (slurp (str (fs/path dir "kimun/corrections.clj")))]
                (is (= (:id type-p) (:corrected cr)))
                (is (str/includes? corr-text "(relation correction "))
                (is (str/includes? corr-text (str "(correction prop:" (:id type-p) " \"not an author\")"))))
              (let [r2 (:value (session/eval! s "(reason)"))
                    after-ps (filter #(= "kimun.reasoned" (:context %))
                                     (:propositions (:db (session/snapshot s))))]
                (is (>= (:corrected-skipped r2) 1))
                (is (not (some #(= (:id type-p) (:id %)) after-ps)))))))

        (testing "removing rdfs:domain and re-running removes inferred facts"
          (spit (str dom-file)
                (str "(ns demo.model)\n"
                     "(relation writes \"A writes B.\")\n"
                     "(writes ana book)\n"))
          (when (fs/regular-file? (fs/path dir "kimun/corrections.clj"))
            (fs/delete (fs/path dir "kimun/corrections.clj")))
          (let [s2 (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
            (try
              (let [r (:value (session/eval! s2 "(reason)"))]
                (is (= 0 (:added r))))
              (finally (session/close! s2)))))
        (finally
          (session/close! s))))))

(deftest reason-remove-cycle-and-correct-error-contracts
  (let [dir (ktu/temp-dir "kimun-reason-rm-")
        dom-file (fs/path dir "kimun/model.clj")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str dom-file)
          (str "(ns demo.model\n"
               "  (:require [vocab.rdfs :as rdfs]))\n"
               "(relation writes \"A writes B.\")\n"
               "(rdfs/domain writes Author)\n"
               "(writes ana book)\n"))
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (let [r1 (:value (session/eval! s "(reason)"))
              declared-p (first (filter #(and (= :declared (:how %))
                                              (= "demo.model/writes" (:r %)))
                                        (:propositions (:db (session/snapshot s)))))]
          (is (pos? (:added r1)))
          (testing "retract on re-run after deleting rdfs/domain"
            ;; Overwrite on disk and reload while keeping prior owlrl propositions
            (let [prior (filter #(= :calculated (:how %))
                                (:propositions (:db (session/snapshot s))))
                  ops (mapv #(-> % (dissoc :id :also-at) (assoc :op :assert)) prior)
                  new-src "(ns demo.model\n  (:require [vocab.rdfs :as rdfs]))\n(relation writes \"A writes B.\")\n(writes ana book)\n"]
              (spit (str dom-file) new-src)
              (session/reload! s {:sources [{:file "kimun/model.clj" :text new-src}]})
              (session/transact! s ops)
              (let [r2 (:value (session/eval! s "(reason)"))
                    inferred-type? (some #(and (= "kimun.reasoned" (:context %))
                                               (= "vocab.rdf/type" (:r %))
                                               (= {:term "ana"} (:a %))
                                               (= {:term "Author"} (:b %)))
                                         (:propositions (:db (session/snapshot s))))]
                (is (= (:added r1) (:removed r2)))
                (is (not inferred-type?)))))
          (testing "correct! error contracts"
            (doseq [[expr expected] [["(correct! \"id\" \"   \")" :action/no-reason]
                                     ["(correct! \"does-not-exist\" \"why\")" :action/unknown-proposal]
                                     [(str "(correct! " (pr-str (:id declared-p)) " \"why\")") :action/not-calculated]]]
              (let [err (try (session/eval! s expr) nil
                             (catch clojure.lang.ExceptionInfo e (ex-data e)))]
                (is (= expected (:type err)) expr)))))
        (finally (session/close! s))))
    (testing "CLI eval integration returns valid JSON envelope"
      (let [env (eval-cli dir "(reason)")]
        (is (true? (:ok env)))
        (is (str/starts-with? (str (get-in env [:data :value :engine])) "owlrl "))))))
