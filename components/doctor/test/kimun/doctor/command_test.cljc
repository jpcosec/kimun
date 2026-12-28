(ns kimun.doctor.command-test
  "`kimun check` with no name, as a command: the exit 3 on errors or --strict + repairable,
   the exit 7 when the installation lacks what a part needs, the options and cwd it hands to
   the diagnosis, and the text it is read as."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.doctor.base :as base]
            [kimun.doctor.command :as cmd]
            [kimun.out.interface.out :as out]))

(def ^:private zero {:error 0 :repairable 0 :expected 0 :total 0})

(defn- report
  "A report of the base with `findings`, as `base/check` returns it."
  [findings & {:as more}]
  (let [n (fn [sev fs] (count (filter #(= sev (:severity %)) fs)))
        counts (fn [fs] {:error (n :error fs) :repairable (n :repairable fs) :expected (n :expected fs) :total (count fs)})
        findings (mapv #(assoc % :part (base/part-of %)) findings)]
    (merge {:root "/proj" :project? true :ok? (zero? (n :error findings))
            :verdict (cond (pos? (n :error findings)) "error" (pos? (n :repairable findings)) "repairable" :else "ok")
            :summary (assoc (counts findings) :groups (counts findings))
            :parts (into {} (for [[p] base/parts] [p (counts (filter #(= p (:part %)) findings))]))
            :unchecked []
            :by-severity (group-by :severity findings)
            :findings findings}
           more)))

(def ^:private violation
  {:severity :error :category :shapes :code "shapes/Violation" :doc "api" :detail "class S, field f: expected sh:maxCount 1"})
(def ^:private moved
  {:severity :repairable :category :anchors :code "anchors/moved" :doc "a.md" :detail "anchor certainty of `x` is :moved" :repair "kimun stores changed"})
(def ^:private no-include
  {:severity :expected :category :include :code "include/absent" :doc nil :detail "no kimun.include.edn at project root"})

(deftest check-with-no-name-takes-no-context
  (is (= :cli/usage (try (cmd/check {:context "qa"} {}) nil
                         (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))))

(deftest any-error-fails-with-three
  (with-redefs [base/check (fn [_ _] (report [violation no-include]))]
    (let [e (cmd/check {} {})]
      (is (false? (:ok e)))
      (is (= "check/failed" (get-in e [:error :type])))
      (is (= 3 (:exit e)))
      (is (= 1 (get-in e [:error :data :summary :error])))
      (is (= "kimun check found 1 error(s) from 1 cause(s) and 0 repairable issue(s)" (get-in e [:error :message]))))))

(deftest strict-fails-on-repairable-but-not-by-default
  (with-redefs [base/check (fn [_ _] (report [moved]))]
    (is (true? (:ok (cmd/check {} {}))))
    (let [e (cmd/check {:strict true} {})]
      (is (false? (:ok e)))
      (is (= 3 (:exit e)))
      (is (= 1 (get-in e [:error :data :summary :repairable]))))
    (testing "--only is not a strictness switch"
      (is (true? (:ok (cmd/check {:only "repairable"} {})))))))

(deftest options-and-cwd-reach-the-diagnosis-and-the-answer-is-its-report
  (let [seen (atom nil)
        rep (report [])]
    (with-redefs [base/check (fn [cwd opts] (reset! seen [cwd opts]) rep)]
      (let [e (cmd/check {:only "error" :full true} {:cwd "/proj"})]
        (is (= ["/proj" {:only "error" :full true}] @seen))
        (is (true? (:ok e)))
        (is (= "check" (:command e)))
        (is (= rep (dissoc (:data e) :report))))
      (cmd/check {} {})
      (is (= "." (first @seen)) "without a cwd the diagnosis runs on `.`"))))

(deftest a-part-the-installation-cannot-judge-is-seven-and-names-doctor
  (let [lacking [{:part :rules :why "the semantic adapter has no interpreter at /no/python" :see "kimun doctor"}]]
    (with-redefs [base/check (fn [_ _] (report [no-include] :unchecked lacking))]
      (let [e (cmd/check {} {})]
        (is (= "check/unavailable" (get-in e [:error :type])))
        (is (= 7 (:exit e)) "not the 3 of a rule that does not hold")
        (is (str/includes? (get-in e [:error :message]) "kimun doctor"))
        (is (= lacking (get-in e [:error :data :unchecked])))
        (is (re-find #"(?m)^rules — .*\n  not checked: .*/no/python.*kimun doctor" (out/emit e "text")))))
    (testing "an error of the base is still 3, and the part not judged is still said"
      (with-redefs [base/check (fn [_ _] (report [(assoc moved :severity :error)] :unchecked lacking))]
        (let [e (cmd/check {} {})]
          (is (= 3 (:exit e)))
          (is (str/includes? (out/emit e "text") "not checked")))))))

(deftest the-text-groups-the-findings-by-part
  (with-redefs [base/check (fn [_ _] (report [violation moved no-include]))]
    (let [e (cmd/check {} {})
          text (out/emit e "text")
          at #(str/index-of text %)]
      (is (str/starts-with? text "✗ check/failed"))
      (is (< (at "structure — can the base be read?") (at "include/absent")
             (at "backing — does what is said still have its source?") (at "anchors/moved")
             (at "rules — does what is said hold?") (at "shapes/Violation")))
      (is (str/includes? text "every rule, with the facts of all contexts together"))
      (is (str/includes? text "repair: kimun stores changed"))
      (is (str/includes? text "kimun doctor") "it says what it does not look at")))
  (testing "nothing to attend to"
    (with-redefs [base/check (fn [_ _] (report []))]
      (let [text (out/emit (cmd/check {} {}) "text")]
        (is (str/includes? text "nothing to attend to"))
        (is (= 3 (count (re-seq #"(?m)^  nothing found$" text)))))))
  (testing "a directory with no declarations says so"
    (with-redefs [base/check (fn [_ _] (report [] :project? false))]
      (is (str/includes? (out/emit (cmd/check {} {}) "text") "no declarations")))))
