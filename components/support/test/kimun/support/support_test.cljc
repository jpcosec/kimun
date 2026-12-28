(ns kimun.support.support-test
  "Tests for `kimun.kernel.support.support` (Sostén, principle 7) over a temporary project
   driven through `eval`: the certainty of a node with two anchors as its file
   is edited on disk against the commit git keeps (firm, moved, loose, missing; a
   node without supports is absent), the consequences that travel two hops and stop
   at a component without a path, and re-anchoring with and without a reason, pending
   until marked as seen."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.support.support :as support]))

(def ^:private model
  (str "(ns demo.m)\n"
       "(relation apoya \"A apoya B.\")\n"
       "(relation sigue \"A sigue a B.\")\n"
       "(apoya (at \"doc.md\" [\"Doc\"] {:type :paragraph :n 1}) Decision)\n"
       "(apoya (at \"doc.md\" [\"Doc\"] {:type :paragraph :n 3}) Decision)\n"
       "(sigue Tarea Decision)\n"
       "(sigue Informe Tarea)\n"
       "(sigue Otro Aislado)\n"))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- commit! [d msg] (git! d "add" "-A") (git! d "commit" "-qm" msg))

(defn- project
  "A throwaway git repository with `doc.md` and the model committed: the stored
   fingerprint Sostén compares with (HEAD, or the pointer of `stores seen`)."
  []
  (let [dir (fs/create-temp-dir {:prefix "kimun-support-"})]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "doc.md")) "# Doc\n\nUno.\n\nDos.\n\nTres.\n")
    (spit (str (fs/path dir "kimun" "m.clj")) model)
    (git! dir "init" "-q") (git! dir "config" "user.email" "t@e") (git! dir "config" "user.name" "t")
    (commit! dir "base")
    dir))

(defn- run-eval [dir expr]
  (:envelope (command/run ["eval" "--memory" "--" expr] {} (str dir) test-sdk/base)))

(defn- run-cli [dir & argv]
  (:envelope (command/run (vec argv) {} (str dir) test-sdk/base)))

(defn- value [dir expr]
  (let [env (run-eval dir expr)]
    (is (true? (:ok env)) (pr-str (:error env)))
    (get-in env [:data :value])))

(def ^:private p1 "at:doc.md#[[\"Doc\"] {:type :paragraph, :n 1}]")
(def ^:private p3 "at:doc.md#[[\"Doc\"] {:type :paragraph, :n 3}]")

(deftest certainty-follows-the-anchors-and-consequences-the-relations
  (let [dir (project)
        doc (str (fs/path dir "doc.md"))]
    (try
      (testing "both supports the same as at HEAD: firm; nodes without supports are absent"
        (is (= {"Decision" :firm} (value dir "(certainty)")))
        (is (nil? (value dir "(certainty \"Tarea\")")))
        (is (= [] (value dir "(consequences)")) "nothing moved, nothing to carry"))
      (testing "the anchored paragraph edited, the other the same: moved (it changed, it is still found)"
        (spit doc "# Doc\n\nUno.\n\nDos.\n\nTres, editado.\n")
        (is (= {:ref "Decision" :state :moved
                :supports [{:ref p1 :status :resolved} {:ref p3 :status :changed}]}
               (value dir "(certainty \"Decision\")")))
        (is (= [{:from "Decision" :state :moved :reaches ["Informe" "Tarea"]}] (value dir "(consequences)"))
            "two hops away, never into the component Otro-Aislado, never into the anchors")
        (is (= [] (value dir "(consequences \"Otro\")"))))
      (testing "both edited: loose"
        (spit doc "# Doc\n\nUno, editado.\n\nDos.\n\nTres, editado.\n")
        (is (= {"Decision" :loose} (value dir "(certainty)"))))
      (testing "not found now is missing, whatever its file did"
        (spit doc "# Otro\n\nNuevo.\n")
        (is (= #{:missing} (set (map :status (:supports (value dir "(certainty \"Decision\")")))))))
      (finally
        (fs/delete-tree dir)))))

(deftest reanchor-needs-a-reason-and-is-firm-once-seen
  (let [dir (project)
        m (str (fs/path dir "kimun" "m.clj"))]
    (try
      (is (true? (:ok (run-cli dir "stores" "seen" "--set" "HEAD"))))
      (spit (str (fs/path dir "doc.md")) "# Doc\n\nUno, editado.\n\nDos.\n\nTres, editado.\n")
      (is (= {"Decision" :loose} (value dir "(certainty)")))
      (let [no-reason (run-eval dir (pr-str (list 'reanchor! {:node "Decision" :at "at:doc.md#[[\"Doc\"] {:type :paragraph :n 2}]" :reason " " :by "jp"})))]
        (is (= "support/no-reason" (get-in no-reason [:error :type])) (pr-str no-reason))
        (is (= model (slurp m)) "nothing is written without a reason"))
      (let [r1 (value dir (pr-str (list 'reanchor! {:node "Decision" :at "at:doc.md#[[\"Doc\"] {:type :paragraph :n 2}]"
                                                    :reason "el texto se movió" :by "jp"})))
            text (slurp m)]
        (is (true? (:added r1)))
        (is (str/starts-with? text model) "the old declarations stay written")
        (is (re-find #"\n\^\{:by \"jp\" :at \"[^\"]+\" :reason \"el texto se movió\" :replaces \"[0-9a-f]+\"\} \(apoya \(at \"doc\.md\" \[\"Doc\"\] \{:type :paragraph, :n 2\}\) Decision\)\n$" text)
            (pr-str text))
        (is (= [["el texto se movió" (:replaces r1)]] (mapv (juxt :reason :replaces) (:propositions r1))))
        (let [{:keys [state supports pending]} (value dir "(certainty \"Decision\")")
              lost (some #(when (= :changed (:status %)) (:ref %)) supports)]
          (is (= [:moved 2 nil] [state (count supports) pending]) "the replaced anchor no longer counts; the other still changed")
          ;; Re-anchored to the whole section, whose text differs from the seen commit.
          (value dir (pr-str (list 'reanchor! {:node "Decision" :at "at:doc.md#[[\"Doc\"]]"
                                               :reason "ahora es toda la sección" :by "jp" :old lost})))))
      (let [c (value dir "(certainty \"Decision\")")]
        (is (= [:moved true] [(:state c) (:pending c)]) "changed only because the new anchor is not seen yet: pending")
        (is (= [{:ref "at:doc.md#[[\"Doc\"]]" :status :changed :pending true}] (filterv :pending (:supports c)))))
      (commit! dir "texto nuevo")
      (is (true? (:pending (value dir "(certainty \"Decision\")"))) "a commit the pointer has not seen changes nothing")
      (is (true? (:ok (run-cli dir "stores" "seen" "--set" "HEAD"))))
      (is (= {"Decision" :firm} (value dir "(certainty)")) "marked as seen: firm")
      (finally
        (fs/delete-tree dir)))))

(deftest a-zone-counts-the-nodes-a-query-returns
  (let [dir (project)]
    (try
      (spit (str (fs/path dir "doc.md")) "# Doc\n\nUno, editado.\n\nDos.\n\nTres, editado.\n")
      (let [vd (value dir "(view-data {:focus \"Decision\" :depth 1})")]
        (is (= {:firm 0 :moved 0 :loose 1 :none 3} (get-in vd [:looked :certainty])))
        (is (= {"Decision" :loose} (into {} (keep #(when (:certainty %) [(:id %) (:certainty %)])) (:nodes vd)))))
      (is (= {:firm 1 :moved 0 :loose 0 :none 2} (support/zone {"a" :firm} ["a" "b" "c"])))
      (finally
        (fs/delete-tree dir)))))

(deftest since-when-a-support-and-a-statement-are-said
  (let [pub (fn [n] {:n n :commit (str "c" n)})
        history {"s" {:id "s" :statement "(dice A B)" :said-now true :said-since (pub 2)
                      :history [{:publication (pub 2) :said true :sources ["a.md"]}]}
                 "j1" {:id "j1" :said-now true :said-since (pub 3)}
                 "gone" {:id "gone" :statement "(dice A C)" :context "qa" :said-now false :said-since (pub 1)
                         :last-said (pub 2) :stopped-at (pub 3)
                         :history [{:publication (pub 1) :said true :sources ["a.md"]} {:publication (pub 3) :said false}]}
                 "j2" {:id "j2" :said-now false :said-since (pub 1) :stopped-at (pub 2)}}]
    (testing "a support is dated by the proposition that joins it, when the last publication says it"
      (is (= [{:proposition "j1" :since (pub 3)} {:proposition "j2"} {:proposition "nuevo"}]
             (support/dated-supports [{:proposition "j1"} {:proposition "j2"} {:proposition "nuevo"}] history)))
      (is (= [{:proposition "j1"}] (support/dated-supports [{:proposition "j1"}] {}))))
    (testing "a statement that stands: its own since, and the one of each support"
      (is (= {:ref "prop:s" :state :firm :statement "(dice A B)" :said-since (pub 2)
              :supports [{:ref "at:a.md" :status :resolved :since (pub 3)} {:ref "at:b.md" :status :resolved}]}
             (support/dated-certainty {:ref "prop:s" :state :firm
                                       :supports [{:ref "at:a.md" :status :resolved} {:ref "at:b.md" :status :resolved}]}
                                      "s" {"at:a.md" "j1" "at:b.md" "j2"} history))))
    (testing "one not said now: where it stopped, never said, or no database to ask"
      (is (= {:ref "prop:gone" :state :not-said :statement "(dice A C)" :context "qa" :said-since (pub 1)
              :last-said (pub 2) :stopped-at (pub 3) :history (:history (history "gone"))}
             (support/unsaid "prop:gone" "gone" history)))
      (is (= {:ref "prop:x" :state :never-said} (support/unsaid "prop:x" "x" history)))
      (is (= {:ref "prop:x" :state :not-said :history :unavailable} (support/unsaid "prop:x" "x" nil))))
    (testing "the files changed after the last publication, which still says it"
      (is (= {:state :not-said :said-since (pub 2) :last-said (pub 2) :stopped-at :unpublished}
             (select-keys (support/unsaid "prop:s" "s" history) [:state :said-since :last-said :stopped-at]))))))

(deftest what-would-be-left-if-a-source-went-silent
  ;; a count over the supports: no rule runs and nothing says whether a statement is so
  (let [rows [{:of "prop:saml" :file "README.md" :part [["QA"]] :status :resolved}
              {:of "prop:saml" :file "config/qa.yaml" :part [] :status :resolved}
              {:of "prop:solo" :file "README.md" :part [["Prod"]] :status :resolved}
              {:of "prop:roto" :file "README.md" :part [["QA"]] :status :resolved}
              {:of "prop:roto" :file "otro.md" :part [] :status :missing}
              {:of "prop:ajeno" :file "config/qa.yaml" :part [] :status :resolved}
              {:file "README.md" :part [] :status :resolved}]
        readme #(= "README.md" (:file %))]
    (testing "one answer per node the source backs, and none for the others"
      (is (= [["prop:roto" :still-backed :moved :loose]
              ["prop:saml" :still-backed :firm :firm]
              ["prop:solo" :without-backing :firm nil]]
             (map (juxt :of :answer :state-now :state-without) (support/without rows readme)))))
    (testing "what the source gives and what is left, row by row"
      (let [saml (second (support/without rows readme))]
        (is (= ["README.md"] (map :file (:silenced saml))))
        (is (= ["config/qa.yaml"] (map :file (:remaining saml))))))
    (testing "a part of the file is a narrower source"
      (is (= ["prop:roto" "prop:saml"]
             (map :of (support/without rows #(and (readme %) (= [["QA"]] (:part %))))))))
    (testing "a source that backs nothing answers nothing"
      (is (= [] (support/without rows #(= "nada.md" (:file %))))))))

(deftest supports-are-told-down-to-the-source
  (let [dir (project)]
    (try
      (testing "each with its file, its part, its lines from 1 and what they say; in memory, no publication"
        (is (= [{:of "Decision" :file "doc.md" :part [["Doc"] {:type :paragraph :n 1}] :lines [3 3] :text "Uno."
                 :status :resolved :ref p1}
                {:of "Decision" :file "doc.md" :part [["Doc"] {:type :paragraph :n 3}] :lines [7 7] :text "Tres."
                 :status :resolved :ref p3}]
               (mapv #(dissoc % :proposition :declared-at) (value dir "(backing {:node \"Decision\"})"))))
        (is (= (value dir "(backing)") (value dir "(backing {:path \"doc.md\"})")))
        (is (= [] (value dir "(backing {:path \"otro.md\"})")))
        (is (= [] (value dir "(backing {:node \"Tarea\"})")))
        (is (every? #(and (string? (:proposition %)) (= "kimun/m.clj" (get-in % [:declared-at :file])))
                    (value dir "(backing)"))))
      (testing "a part edited is told as it is now; one not found has no lines and no text"
        (spit (str (fs/path dir "doc.md")) "# Doc\n\nUno.\n\nDos.\n")
        (is (= [[:resolved [3 3] "Uno."] [:missing nil nil]]
               (mapv (juxt :status :lines :text) (value dir "(backing {:node \"Decision\"})")))))
      (testing "the whole file is all its lines, and a long text is cut and says so"
        (spit (str (fs/path dir "largo.md")) (str (apply str (repeat 300 "palabras ")) "\nfin\n"))
        (spit (str (fs/path dir "kimun" "m.clj")) (str model "(apoya (at \"largo.md\") Informe)\n"))
        (let [[row] (value dir "(backing {:node \"Informe\"})")]
          (is (= [[] [1 2] 2000 true] [(:part row) (:lines row) (count (:text row)) (:text-cut row)]))))
      (testing "a statement no source says, asked in memory, is not nil"
        (is (= {:ref "prop:abcdef" :state :not-said :history :unavailable} (value dir "(certainty \"prop:abcdef\")"))))
      (finally
        (fs/delete-tree dir)))))
