(ns kimun.reasoner.core-test
  "Tests for `kimun.reasoner.core` and SDK `(reason)` / `(correct!)`:
   OWL RL domain inference as `:calculated`, removal on re-run after withdrawing
   support, user corrections persisted in `kimun/corrections.clj`, and error
   contracts."
  (:require [babashka.fs :as fs]
            [babashka.process :as proc]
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

;; ---------------------------------------------------------------------------
;; Explanations: every deduction says its rule and premise proposition ids

(def ^:private explain-model
  "The three minimal cases of the coordination note plus a subclass chain."
  (str "(ns demo.explain\n"
       "  (:require [vocab.rdfs :as rdfs] [vocab.owl :as owl]))\n"
       "(relation uses \"X uses Y.\")\n"
       "(relation parte-de \"A is part of B.\")\n"
       "(relation contiene \"B contains A.\")\n"
       "(rdfs/subClassOf Ayudante Autor)\n"
       "(rdfs/subClassOf Autor Ente)\n"
       "(isa x Ayudante)\n"
       "(rdfs/domain uses Autor)\n"
       "(uses x y)\n"
       "(uses z w)\n"
       "(owl/inverseOf parte-de contiene)\n"
       "(parte-de a b)\n"))

(defn- prop-by
  "The proposition of `db` with `[r a b]`, any context, or nil."
  [db r a b]
  (some #(when (and (= r (:r %)) (= a (:a %)) (= b (:b %))) %) (:propositions db)))

(defn- reasoned-props
  "The propositions of `db` in context kimun.reasoned."
  [db]
  (filter #(= "kimun.reasoned" (:context %)) (:propositions db)))

(deftest reason-explains-rule-and-premises
  (let [dir (ktu/temp-dir "kimun-reason-expl-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/model.clj")) explain-model)
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (let [r (:value (session/eval! s "(reason)"))
              db (:db (session/snapshot s))
              type-x-agent (prop-by db "vocab.rdf/type" {:term "x"} {:term "Autor"})
              type-x-ente (prop-by db "vocab.rdf/type" {:term "x"} {:term "Ente"})
              type-z-agent (prop-by db "vocab.rdf/type" {:term "z"} {:term "Autor"})
              inv (prop-by db "demo.explain/contiene" {:term "b"} {:term "a"})
              id-sub (prop-by db "vocab.rdfs/subClassOf" {:term "Ayudante"} {:term "Autor"})
              id-isa (prop-by db "isa" {:term "x"} {:term "Ayudante"})
              id-sub2 (prop-by db "vocab.rdfs/subClassOf" {:term "Autor"} {:term "Ente"})
              id-dom (prop-by db "vocab.rdfs/domain" {:term "demo.explain/uses"} {:term "Autor"})
              id-uses (prop-by db "demo.explain/uses" {:term "z"} {:term "w"})
              id-inv (prop-by db "vocab.owl/inverseOf" {:term "demo.explain/parte-de"} {:term "demo.explain/contiene"})
              id-pd (prop-by db "demo.explain/parte-de" {:term "a"} {:term "b"})]
          (is (pos? (:added r)))
          (testing "subclass: cax-sco with the two exact premises"
            (is (= "cax-sco" (:rule type-x-agent)))
            (is (= #{(:id id-sub) (:id id-isa)} (set (:premises type-x-agent))))
            (is (= 2 (count (:premises type-x-agent)))))
          (testing "domain: prp-dom with the two exact premises"
            (is (= "prp-dom" (:rule type-z-agent)))
            (is (= #{(:id id-dom) (:id id-uses)} (set (:premises type-z-agent)))))
          (testing "inverse: prp-inv1 with the two exact premises"
            (is (= "prp-inv1" (:rule inv)))
            (is (= #{(:id id-inv) (:id id-pd)} (set (:premises inv)))))
          (testing "chain: the second step follows premises to the deduced one, no circles"
            (is (= "cax-sco" (:rule type-x-ente)))
            (is (contains? (set (:premises type-x-ente)) (:id type-x-agent)))
            (is (contains? (set (:premises type-x-ente)) (:id id-sub2)))
            (let [by-id (into {} (map (juxt :id identity)) (:propositions db))]
              (doseq [p (reasoned-props db)
                      :when (:rule p)]
                (loop [front (vec (:premises p)) seen #{}]
                  (is (not (some seen front)) "no circle in the premise chain")
                  (let [next (into [] (comp (remove seen)
                                             (map #(get-in by-id [% :premises]))
                                             (mapcat seq))
                                   front)]
                    (when (seq next)
                      (recur next (into seen front)))))
                (is (every? #(contains? #{:declared :observed :proposed :calculated}
                                        (:how (get by-id %)))
                            (:premises p))
                    "every premise id is a proposition: asserted or deduced in this run"))))
          (testing "re-running recomputes the same explanations"
            (let [r2 (:value (session/eval! s "(reason)"))
                  db2 (:db (session/snapshot s))
                  t2 (prop-by db2 "vocab.rdf/type" {:term "x"} {:term "Autor"})]
              (is (= (:added r) (:added r2)))
              (is (= (:rule type-x-agent) (:rule t2)))
              (is (= (:premises type-x-agent) (:premises t2))))))
        (finally
          (session/close! s))))))

(deftest reason-explanations-come-back-when-reasoning-again-after-reopening
  (let [dir (ktu/temp-dir "kimun-reason-persist-")
        git! (fn [& args]
               (let [res (apply proc/shell {:dir (str dir) :out :string :err :string :continue true}
                                "git" args)]
                 (when-not (zero? (:exit res))
                   (throw (ex-info "git failed" {:res res})))))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/model.clj")) explain-model)
    (git! "init")
    (git! "config" "user.name" "Test")
    (git! "config" "user.email" "test@example.com")
    (git! "add" ".")
    (git! "commit" "-m" "initial")
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :engine :database}))]
      (try
        (:value (session/eval! s "(reason)"))
        (let [db (:db (session/snapshot s))
              p (prop-by db "vocab.rdf/type" {:term "x"} {:term "Autor"})]
          (is (= "cax-sco" (:rule p)))
          (is (= 2 (count (:premises p))))
          (is (some? (:id p))))
        (finally
          (session/close! s))))
    (let [s2 (:session (project-session/open-project-session (str dir) {:sdk test-sdk :engine :database}))]
      (try
        ;; :calculated propositions are session-only (transact! publishes nothing), so
        ;; after close and open they are gone until (reason) runs again — and then
        ;; the rule and premises are back, recomputed from the deductions
        (let [db2 (:db (session/snapshot s2))]
          (is (not (some #(= "kimun.reasoned" (:context %)) (:propositions db2)))
              "reasoned propositions are session-only, as before"))
        (let [r2 (:value (session/eval! s2 "(reason)"))
              db3 (:db (session/snapshot s2))
              p2 (prop-by db3 "vocab.rdf/type" {:term "x"} {:term "Autor"})]
          (is (pos? (:added r2)))
          (is (= "cax-sco" (:rule p2)))
          (is (= 2 (count (:premises p2))))
          (is (every? string? (:premises p2))))
        (finally
          (session/close! s2))))))
