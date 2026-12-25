(ns kimun.action.contributions-test
  "Tests for the contribution policy (`kimun.kernel.action.hooks/decide`, the
   `:contribution` trigger and the `:decide` effect) and the pure contribution
   log (`kimun.kernel.action.contributions`): checking a contribution, the
   deterministic log text, reading a bad log and which proposals are pending."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.action.contributions :as contributions]
            [kimun.action.hooks :as hooks]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.contributor.interface.contributor :as contributor]
            [kimun.host.interface :as host]))

(defn- answering-over
  "The `:query-fn` of the Datalog over `d`."
  [d]
  (fn [query & inputs]
    (gq/with-db d #(apply % query inputs))))

(defn- policy-op
  "A `:def-hook` op of a contribution policy named `n` with `spec` merged."
  [n spec & [by]]
  {:op :def-hook :name n :doc (str "Policy " n ".") :context "demo"
   :at {:file "kimun/demo.clj" :line 1} :by by
   :spec (merge {:on #{:contribution} :effect :decide :scope :calculate :run (fn [_] {})} spec)})

(defn- sample-db
  "A db with relations `demo/explica` and `vocab.x/igual` and `ops`."
  [& ops]
  (db/transact (db/empty-db) host/host
               (into [{:op :def-relation :relation "explica" :doc "A explica B." :context "demo"}
                      {:op :def-relation :relation "igual" :doc "A es igual a B." :context "vocab.x"}
                      {:op :assert :r "demo/explica" :a {:term "a"} :b {:term "b"} :context "demo"}]
                     ops)))

(def ^:private aporte
  {:r "explica" :a 'a :b "el texto" :by "jev 0.3" :why "lo dice el texto" :probability 0.7})

(defn- err-of [f]
  (try (f) nil (catch Exception e (ex-data e))))

(defn- thresholds
  "The example threshold policy as an executor: p >= 0.9 accept, p >= 0.5
   propose, else discard."
  [hook ctx]
  (let [p (get-in ctx [:subject :probability] 0)]
    (cond (>= p 0.9) {:decision :accept :reason (str "p " p " >= 0.9")}
          (>= p 0.5) {:decision :propose :reason (str "p " p " >= 0.5")}
          :else {:decision :discard :reason (str "p " p " < 0.5")})))

(deftest a-decide-hook-is-a-contribution-policy
  (testing ":decide needs :on #{:contribution} and :scope :calculate; :contribution fires only :decide"
    (is (some? (sample-db (policy-op "p" {}))))
    (is (= :action/invalid-hook (:type (err-of #(sample-db (policy-op "p" {:on #{:manual}}))))))
    (is (= :action/invalid-hook (:type (err-of #(sample-db (policy-op "p" {:on #{:contribution :manual}}))))))
    (is (= :action/invalid-hook (:type (err-of #(sample-db (policy-op "p" {:effect :calculate}))))))
    (is (= :action/out-of-scope (:type (err-of #(sample-db (policy-op "p" {:scope :write-inside})))))))
  (testing "two policies are ambiguous"
    (let [d (sample-db (policy-op "p1" {}) (policy-op "p2" {}))]
      (is (= {:type :action/ambiguous-policy :hooks ["p1" "p2"]} (err-of #(hooks/check-policy! d))))
      (is (= :action/ambiguous-policy (:type (err-of #(hooks/decide d aporte {:execute thresholds}))))))))

(deftest the-policy-decides-and-without-one-everything-waits
  (let [c (contributions/check (sample-db) aporte)]
    (testing "no policy: :propose"
      (is (= {:decision :propose :reason "no contribution policy is declared" :decided-by hooks/no-policy}
             (hooks/decide (sample-db) c {:execute thresholds}))))
    (testing "the threshold policy, its code gets the contribution as subject"
      (let [calls (atom [])
            d (sample-db (policy-op "umbral" {} "jp"))
            exec (fn [h ctx] (swap! calls conj ctx) (thresholds h ctx))]
        (is (= {:decision :propose :reason "p 0.7 >= 0.5" :decided-by "hook umbral (declared by jp)"}
               (hooks/decide d c {:execute exec})))
        (is (= [:contribution c] ((juxt :event :subject) (first @calls))))
        (is (= :accept (:decision (hooks/decide d (assoc c :probability 0.95) {:execute thresholds}))))
        (is (= :discard (:decision (hooks/decide d (assoc c :probability 0.1) {:execute thresholds}))))))
    (testing "a :when that answers nothing, or fails, leaves it :propose without running the code"
      (let [ran (atom 0)
            exec (fn [h ctx] (swap! ran inc) {:decision :accept :reason "si"})
            empty-d (sample-db (policy-op "p" {:when '[:find ?p :where [?p :prop/r "nada/nada"]]}))
            bad-d (sample-db (policy-op "p" {:when '[:find ?p :where (bogus ?p)]}))
            ok-d (sample-db (policy-op "p" {:when '[:find ?p :where [?p :prop/r "demo/explica"]]}))]
        (is (= :propose (:decision (hooks/decide empty-d c {:execute exec :query-fn (answering-over empty-d)}))))
        (is (= :propose (:decision (hooks/decide bad-d c {:execute exec :query-fn (answering-over bad-d)}))))
        (is (str/includes? (:reason (hooks/decide bad-d c {:execute exec :query-fn (answering-over bad-d)})) "failed"))
        (is (= 0 @ran))
        (is (= :accept (:decision (hooks/decide ok-d c {:execute exec :query-fn (answering-over ok-d)}))))))
    (testing "any other answer is action/bad-result"
      (doseq [bad [nil {} {:decision :maybe :reason "x"} {:decision :accept} {:decision :accept :reason " "}
                   {:decision :accept :reason "x" :extra 1} [:accept]]]
        (is (= :action/bad-result
               (:type (err-of #(hooks/decide (sample-db (policy-op "p" {})) c {:execute (fn [_ _] bad)}))))
            (pr-str bad))))))

(deftest a-contribution-is-checked
  (let [d (sample-db)]
    (is (= {:r "demo/explica" :a {:term "a"} :b "el texto" :by "jev 0.3" :why "lo dice el texto" :probability 0.7}
           (contributions/check d aporte)))
    (is (= "vocab.x/igual" (:r (contributions/check d (assoc aporte :r "vocab.x/igual")))))
    (testing "without :probability the key is absent"
      (is (not (contains? (contributions/check d (dissoc aporte :probability)) :probability))))
    (testing "bad fields are action/bad-contribution with the field"
      (doseq [[k v] [[:by "jev"] [:by ""] [:by 3] [:why " "] [:why nil] [:probability 1.5]
                     [:probability -0.1] [:probability "0.5"] [:a (Object.)] [:extra 1]]]
        (is (= [:action/bad-contribution k]
               ((juxt :type :field) (err-of #(contributions/check d (assoc aporte k v)))))
            (pr-str [k v]))))
    (testing "an undeclared relation is action/bad-result"
      (is (= [:action/bad-result :r] ((juxt :type :field) (err-of #(contributions/check d (assoc aporte :r "inventa")))))))))

(deftest the-log-prints-one-event-per-line-and-reads-back
  (let [e1 (contributions/event :proposed {:id "i1" :r "demo/explica" :a {:term "a"} :b "x" :context "demo"
                                           :by "jev 0.3" :why "w" :probability 0.7 :author-kind :model
                                           :at "2026-11-30T10:00:00Z" :decided-by "hook p (declared by jp)"
                                           :reason "r" :replacement nil})
        e2 (contributions/event :dismissed {:id "i1" :by "ana" :reason "no" :at "2026-11-30T10:01:00Z"})
        text (contributions/render [e1 e2])]
    (is (not (contains? e1 :replacement)) "no nil keys")
    (is (= "[]\n" (contributions/render [])))
    (is (= 4 (count (str/split-lines text))))
    (is (str/starts-with? (second (str/split-lines text)) "{:a {:term \"a\"}, :at "))
    (is (= text (contributions/render (contributions/read-log text "kimun/contributions.edn"))) "same bytes")
    (is (= [] (contributions/read-log nil "f")))
    (testing "an unreadable log is action/bad-log with the line"
      (is (= {:type :action/bad-log :file "f" :line 3}
             (err-of #(contributions/read-log (str "[\n" (pr-str e1) "\n{:event :proposed :id\n]\n") "f"))))
      (is (= :action/bad-log (:type (err-of #(contributions/read-log "{:a 1}" "f")))))
      (is (= {:type :action/bad-log :file "f" :line 2}
             (err-of #(contributions/read-log "[\n{:event :nope :id \"x\"}\n]\n" "f")))))))

(deftest pending-proposals-from-the-log
  (let [p (fn [id by] {:event :proposed :id id :by by :r "r" :a "a" :b "b" :why "w"})
        evs [(p "1" "jev 0.3") (p "2" "hook h (declared by jp)") (p "1" "clef 1.0")
             {:event :auto-accepted :id "3" :by "jev 0.3"}
             {:event :dismissed :id "2" :by "ana" :reason "no"}
             (p "4" "jev 0.3") {:event :replaced :id "4" :by "ana" :replacement "5"}]]
    (is (= [{:id "1" :by "jev 0.3" :r "r" :a "a" :b "b" :why "w"}] (contributions/pending evs))
        "proposed twice: one proposal, its first author")
    (is (= [["1" "jev 0.3"] ["2" "hook h (declared by jp)"] ["4" "jev 0.3"]]
           (mapv (juxt :id :by) (contributions/pending (into (vec (take 3 evs)) [(p "2" "otro") (p "4" "jev 0.3")]))))
        "in the order first proposed, each with its first author")
    (is (= [["1" "jev 0.3"] ["2" "otro"]]
           (mapv (juxt :id :by) (contributions/pending (conj (vec (take 5 evs)) (p "2" "otro")))))
        "proposed again after a dismissal: pending again, by its new author")
    (is (= :action/unknown-proposal (:type (err-of #(contributions/proposal evs "2")))))
    (is (= ["1" "3" "4" "4"] (mapv :id (contributions/for-author evs "jev 0.3")))
        "its events and the decisions about what it proposed")))

(deftest the-contributor-request-is-checked
  (is (= {:task :noul :question "q"} (contributor/check-request {:task :noul :question "q"})))
  (doseq [bad [nil {:task :other :question "q"} {:task :choice} {:task :choice :question "q" :options '(1)}
               {:task :score :question "q" :state []} {:task :score :question "q" :url "x"}]]
    (is (= :action/bad-request (:type (err-of #(contributor/check-request bad)))) (pr-str bad))))
