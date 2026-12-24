(ns kimun.contributor.core-test
  "Tests for model contributions through the SDK (`contribute!`,
   `ask-contributor!` over `kimun.contributor.core/stub-contributor`, the threshold
   policy of the task: p >= 0.9 accept, p >= 0.5 propose, else discard), the
   contribution log `kimun/contributions.edn` that survives `reload!`,
   `replace-proposal`, `contribution-log`, the proposals of a `:propose` hook
   persisted the same way, and the errors: read-only, bad contribution, bad
   log, ambiguous policy."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.contributor.interface.contributor :as contributor]
            [kimun.contributor.core :as contrib]))

(def ^:private model
  (str "(ns demo.m)\n"
       "(relation revisa \"A hay que revisarlo por B.\")\n"
       "(revisa Decision \"base\")\n"))

(def ^:private policy
  (str "(ns demo.politica)\n"
       "^{:by \"jp\"} (def-hook umbral \"Acepta con p >= 0.9, propone con p >= 0.5, descarta el resto.\"\n"
       "  {:on #{:contribution} :effect :decide :scope :calculate\n"
       "   :run (fn [ctx] (let [p (or (:probability (:subject ctx)) 0)]\n"
       "                    (cond (>= p 0.9) {:decision :accept :reason \"p >= 0.9\"}\n"
       "                          (>= p 0.5) {:decision :propose :reason \"0.5 <= p < 0.9\"}\n"
       "                          :else {:decision :discard :reason \"p < 0.5\"})))})\n"))

(def ^:private proposer
  (str "(ns demo.h)\n"
       "(relation sugiere \"A sugiere B.\")\n"
       "^{:by \"jp\"} (def-hook propone \"Propone a mano.\"\n"
       "  {:on #{:manual} :effect :propose :scope :calculate\n"
       "   :run (fn [ctx] {:propositions [['sugiere 'Decision \"leer\"]] :why \"a mano\"})})\n"))

(def ^:private stub-aportes
  [{:r "revisa" :a 'Decision :b "alto" :by "jev 0.3" :why "muy probable" :probability 0.95}
   {:r "revisa" :a 'Decision :b "medio" :by "jev 0.3" :why "probable" :probability 0.7}
   {:r "revisa" :a 'Decision :b "bajo" :by "jev 0.3" :why "poco probable" :probability 0.2}])

(defn- project!
  "A temporary project with `files` `{rel text}`; returns its dir."
  [files]
  (let [dir (fs/create-temp-dir {:prefix "kimun-contrib-"})]
    (doseq [[rel text] files]
      (fs/create-dirs (fs/parent (fs/path dir rel)))
      (spit (str (fs/path dir rel)) text))
    dir))

(defn- runner [dir]
  (let [run-eval (fn [& args] (:envelope (command/run (into ["eval" "--memory"] args) {} (str dir) test-sdk/base)))]
    {:run-eval run-eval
     :value (fn [expr] (let [env (run-eval "--" expr)]
                         (is (true? (:ok env)) (pr-str (:error env)))
                         (get-in env [:data :value])))}))

(deftest a-stub-contributor-through-the-threshold-policy
  (let [dir (project! {"kimun/m.clj" model "kimun/politica.clj" policy})
        stub-dir (fs/create-temp-dir {:prefix "kimun-stub-"})
        stub-file (str (fs/path stub-dir "aportes.edn"))
        {:keys [run-eval value]} (runner dir)
        log-file (str (fs/path dir "kimun" "contributions.edn"))
        decl-file (str (fs/path dir "kimun" "contributions.clj"))]
    (try
      (spit stub-file (pr-str stub-aportes))
      (contrib/register! "stub" (contrib/stub-contributor stub-file))
      (testing "the stub answers its fixed contributions, the request checked"
        (is (= stub-aportes (contributor/contribute (contrib/stub-contributor stub-file) {:task :noul :question "q"})))
        (is (= "action/bad-request" (get-in (run-eval "--" "(ask-contributor! \"stub\" {:task :nada :question \"q\"})") [:error :type])))
        (is (= "action/unknown-contributor" (get-in (run-eval "--" "(ask-contributor! \"otro\" {:task :noul :question \"q\"})") [:error :type]))))
      (testing "read-only blocks contributing"
        (is (= "eval/read-only" (get-in (run-eval "--read-only" "--" "(ask-contributor! \"stub\" {:task :noul :question \"q\"})") [:error :type])))
        (is (not (fs/exists? log-file))))
      (testing "three contributions, three paths"
        (let [res (value "(ask-contributor! \"stub\" {:task :noul :question \"¿Qué revisar en Decision?\"})")]
          (is (= [:accept :propose :discard] (mapv :decision res)))
          (is (every? #(= "hook umbral (declared by jp)" (:decided-by %)) res))
          (is (= ["p >= 0.9" "0.5 <= p < 0.9" "p < 0.5"] (mapv :reason res)))))
      (testing "accepted alone: declared by the model, with its reason and probability, requiring the relation's context"
        (let [text (slurp decl-file)]
          (is (str/starts-with? text "(ns kimun.contributions (:require [demo.m]))\n"))
          (is (re-find #"\^\{:by \"jev 0\.3\" :at \"[^\"]+\" :reason \"muy probable\" :probability 0\.95\} \(demo\.m/revisa Decision \"alto\"\)\n" text) text))
        (is (= [["alto" :declared "jev 0.3"]]
               (value "(mapv (juxt :b :how :by) (filter #(= \"alto\" (:b %)) (q {:r \"demo.m/revisa\"})))")))
        (is (= [] (value "(q {:r \"demo.m/revisa\" :b \"bajo\"})")) "the discarded one is not in the graph"))
      (testing "the log: one event per line, in order, no nil keys"
        (let [evs (edn/read-string (slurp log-file))]
          (is (= [:auto-accepted :proposed :auto-discarded] (mapv :event evs)))
          (is (= 5 (count (str/split-lines (slurp log-file)))))
          (is (every? #(= :model (:author-kind %)) evs))
          (is (= [0.95 0.7 0.2] (mapv :probability evs)))
          (is (every? #(= "kimun.contributions" (:context %)) evs))
          (is (not-any? (fn [e] (some nil? (vals e))) evs))))
      (testing "the pending proposal survives reload! (and a new session)"
        (let [[before after] (value "(let [a (proposals) _ (reload!) b (proposals)] [a b])")
              fresh (value "(proposals)")]
          (is (= before after fresh))
          (is (= [{:r "demo.m/revisa" :a {:term "Decision"} :b "medio" :context "kimun.contributions"
                   :by "jev 0.3" :why "probable" :probability 0.7 :author-kind :model}]
                 (mapv #(dissoc % :id) fresh)))))
      (testing "the same (r a b) twice: one proposal, its first author, two events"
        (let [res (value "(contribute! {:r \"demo.m/revisa\" :a 'Decision :b \"medio\" :by \"clef 1.2\" :why \"tambien\" :probability 0.6})")
              [ps evs] (value "[(proposals) (contribution-log)]")]
          (is (= :propose (:decision res)))
          (is (= [(:id res)] (mapv :id ps)))
          (is (= "jev 0.3" (:by (first ps))))
          (is (= ["jev 0.3" "clef 1.2"] (mapv :by (filter #(= :proposed (:event %)) evs))))))
      (testing "a person replaces it: the correction is declared and the event says by what"
        (let [r (value "(replace-proposal (:id (first (proposals))) {:r \"revisa\" :a 'Decision :b \"el medio\"} \"era el medio\" {:by \"ana\"})")
              [ps evs mine] (value "[(proposals) (contribution-log) (contribution-log {:by \"jev 0.3\"})]")
              replaced (last evs)]
          (is (= [] ps))
          (is (= [:replaced "ana" "era el medio" (:replacement r)] ((juxt :event :by :reason :replacement) replaced)))
          (is (= (:replaced r) (:id replaced)))
          (is (= (:replacement r)
                 (:id (first (value "(q {:r \"demo.m/revisa\" :b \"el medio\"})"))))
              ":replacement is the id of the declared proposition")
          (is (re-find #"\^\{:by \"ana\" :at \"[^\"]+\" :reason \"era el medio\"\} \(demo\.m/revisa Decision \"el medio\"\)\n" (slurp decl-file)))
          (is (= [:auto-accepted :proposed :auto-discarded :replaced] (mapv :event mine))
              "the log of a model: its events and what a person decided about them")))
      (testing "bad contributions"
        (is (= ["action/bad-contribution" :by]
               ((juxt :type (comp :field :data)) (:error (run-eval "--" "(contribute! {:r \"revisa\" :a 'X :b 1 :by \"jev\" :why \"w\"})")))))
        (is (= ["action/bad-contribution" :probability]
               ((juxt :type (comp :field :data)) (:error (run-eval "--" "(contribute! {:r \"revisa\" :a 'X :b 1 :by \"jev 1\" :why \"w\" :probability 2})")))))
        (is (= "action/bad-result" (get-in (run-eval "--" "(contribute! {:r \"inventada\" :a 'X :b 1 :by \"jev 1\" :why \"w\"})") [:error :type]))))
      (finally
        (contrib/unregister! "stub")
        (fs/delete stub-file)
        (fs/delete stub-dir)
        (fs/delete-tree dir)))))

(deftest without-a-policy-everything-waits-and-two-policies-do-not-load
  (let [dir (project! {"kimun/m.clj" model})
        {:keys [run-eval value]} (runner dir)]
    (try
      (is (= {:decision :propose :reason "no contribution policy is declared"
              :decided-by "no policy (kimun default: propose)"}
             (dissoc (value "(contribute! {:r \"revisa\" :a 'Decision :b \"x\" :by \"jev 0.3\" :why \"w\"})") :id)))
      (is (= [[:proposed false]] (mapv (juxt :event #(contains? % :probability)) (value "(contribution-log)")))
          "no probability: no key")
      (spit (str (fs/path dir "kimun" "p1.clj")) (str/replace policy "demo.politica" "demo.p1"))
      (spit (str (fs/path dir "kimun" "p2.clj")) (-> policy (str/replace "demo.politica" "demo.p2") (str/replace "umbral" "otra")))
      (is (= "action/ambiguous-policy" (get-in (run-eval "--" "(summary)") [:error :type])))
      (fs/delete (fs/path dir "kimun" "p2.clj"))
      (testing "an unreadable log: action/bad-log with the line; the session loads"
        (spit (str (fs/path dir "kimun" "contributions.edn")) "[\n{:event :proposed :id \"x\"}\n{:event\n]\n")
        (is (= ["action/bad-log" 3] ((juxt :type (comp :line :data)) (:error (run-eval "--" "(proposals)")))))
        (is (map? (value "(summary)"))))
      (finally
        (fs/delete-tree dir)))))

(deftest hook-proposals-persist-and-are-accepted-or-dismissed
  (let [dir (project! {"kimun/m.clj" model "kimun/h.clj" proposer})
        {:keys [value]} (runner dir)]
    (try
      (value "(run-hook \"propone\")")
      (value "(run-hook \"propone\")")
      (let [[p :as ps] (value "(proposals)")]
        (is (= [["demo.h/sugiere" "leer" "hook propone (declared by jp)" "a mano" :hook]]
               (mapv (juxt :r :b :by :why :author-kind) ps))
            "a new session still sees it; firing again does not repeat it")
        (is (= 1 (count (value "(contribution-log)"))))
        (let [a (value (str "(accept-proposal \"" (:id p) "\" {:by \"ana\"})"))]
          (is (= [(:id p) "ana" "kimun/h.clj"] ((juxt :accepted :by :file) a)) "declared in the hook's file"))
        (is (= [] (value "(proposals)")))
        (is (= [:proposed :accepted] (mapv :event (value "(contribution-log)")))))
      (value "(do (write-file! \"kimun/h.clj\" (clojure.string/replace (:content (read-file \"kimun/h.clj\")) \"\\\"leer\\\"\" \"\\\"releer\\\"\")) nil)")
      (value "(run-hook \"propone\")")
      (let [[p] (value "(proposals)")]
        (is (= {:dismissed (:id p) :by "ana" :reason "no hace falta"}
               (value (str "(dismiss-proposal \"" (:id p) "\" \"no hace falta\" {:by \"ana\"})"))))
        (is (= [] (value "(proposals)")))
        (is (= [:dismissed "no hace falta"] ((juxt :event :reason) (last (value "(contribution-log)"))))))
      (finally
        (fs/delete-tree dir)))))
