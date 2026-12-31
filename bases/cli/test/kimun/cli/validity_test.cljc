(ns kimun.cli.validity-test
  "Validity counts (JP, 2026-12-29: «the date indexes contexts: this rule is deprecated, it
   was valid while we used such a library, it is valid until such a date, it was
   overwritten by this new rule»). The cases of the prototype of the methodology
   (runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/metodologia.clj) that
   are about validity, 1d to 1f and 3a to 3e, on two projects kimun reads: what is not in
   force on the date asked is left out before the rules judge, a rule that is not in force
   does not judge, and every answer says what was left out and why. When a statement was
   said is the publication where kimun saw it, so the dates asked here are instants taken
   between the publications of the test. Nothing is deleted, and not in force is never
   false."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.envelope.interface :as envelope]
            [kimun.host.interface :as host]
            [kimun.out.interface.out :as out]
            [kimun.project-session.interface :as project-session]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def ^:private sources "docs/v2/tests/agente-nuevo/proyecto")

(def ^:dynamic *p* nil)

(defn- run-in [dir argv]
  (let [env (into {} (System/getenv))]
    (host/call-with env (str dir) #(main/run (vec argv) env (str dir)))))

(defn- run [& argv] (:envelope (run-in *p* argv)))

(defn- text [& argv] (let [{:keys [envelope fmt]} (run-in *p* (conj (vec argv) "--format" "text"))] (out/emit envelope fmt)))

(defn- value [form] (let [e (run "eval" form)] (when-not (:ok e) (throw (ex-info "eval failed" e))) (get-in e [:data :value])))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)}
                 "git" "-c" "user.name=t" "-c" "user.email=t@e" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- publish!
  "Commits what the project has and has kimun read it: one more publication. Returns an
   instant after it, and before whatever comes next."
  [message]
  (git! *p* "add" "-A")
  (git! *p* "commit" "-qm" message "--allow-empty")
  (value "(summary)")
  (Thread/sleep 30)
  (let [t (str (java.time.Instant/now))]
    (Thread/sleep 30)
    t))

(defn- with-project
  "Runs `f` in a new git project made by `(prepare dir)`, and deletes it and its database."
  [prepare f]
  (let [p (str (fs/real-path (ktu/temp-dir "kimun-validity-")))]
    (try
      (git! p "init" "-q" "-b" "main")
      (prepare p)
      (binding [*p* p] (f))
      (finally
        (fs/delete-tree (project-session/database-dir p))
        (fs/delete-tree p)))))

(defn- add [form & more]
  (let [e (apply run "declare" "add" "--to" "kimun/vigencia.clj" "--by" "jp" form more)]
    (is (true? (get-in e [:data :added])) (str form " -> " (pr-str (:error e))))
    e))

(defn- take-back [form]
  (let [e (run "declare" "remove" "--to" "kimun/vigencia.clj" form)]
    (is (true? (get-in e [:data :removed])) (str form " -> " (pr-str (or (:error e) (:data e)))))))

(defn- id-of
  "The id of the statement of relation `r` in context `c` whose B is the term `b`."
  [r c b]
  (:id (first (filter #(= b (get-in % [:b :term])) (value (str "(q {:r " (pr-str r) " :context " (pr-str c) "})"))))))

(defn- never-true-or-false [report]
  (is (not (re-find #"(?i)\bis (true|false)\b|\b(true|false)\b(?!\)| +jp)" (str/replace report "not in force is not false" "")))
      "in force or not in force: never true or false"))

;; ---------------------------------------------------------------------------
;; Example 1: the payments API in QA. The README says OAuth and the configuration says
;; SAML; the rule of QA admits one mode. (Production is left out of this project: which
;; contexts go in when judging is not what this cut changes.)

(deftest a-fact-replaced-or-expired-is-left-out-and-the-answer-says-why
  (with-project
    (fn [p]
      (fs/copy-tree (str (fs/path sources "r1")) p {:replace-existing true})
      (fs/copy-tree (str (fs/path sources "r2")) p {:replace-existing true})
      (fs/delete (fs/path p "kimun" "produccion.clj")))
    (fn []
      (publish! "qa: the README says OAuth, the configuration says SAML")
      (let [oauth (id-of "despliegue/modo-de-autenticacion" "qa" "OAuth")
            saml (id-of "despliegue/modo-de-autenticacion" "qa" "SAML")
            check (fn [& more] (apply run "check" "api-de-pagos" "--context" "qa" more))
            violated? (fn [e] (= :check/violated (keyword (get-in e [:error :type]))))
            data (fn [e] (or (:data e) (get-in e [:error :data])))
            fact (fn [e id] (first (filter #(= id (:id %)) (:facts (data e)))))]
        (is (every? string? [oauth saml]))
        (testing "with no validity written every answer is the one of before: the clash, and nothing about validity"
          (let [e (check)]
            (is (violated? e))
            (is (= 3 (envelope/exit-code e)))
            (is (not (contains? (data e) :not-in-force)))
            (is (not (contains? (data e) :report)))
            (is (= #{:engine :conforms :results} (set (keys (value "(validate-shapes)")))))
            (is (false? (:conforms (value "(validate-shapes)"))))
            (is (= {:as-of nil :count 0 :rules [] :statements []} (dissoc (value "(not-in-force)") :at)))
            (is (not-any? :not-in-force (value "(q {:context \"qa\"})")))
            (is (not (contains? (:data (run "declare" "about" "api-de-pagos")) :not-in-force)))
            (is (not (contains? (:data (run "check")) :not-in-force)))))
        (testing "1e. «holds until» a date that has not come: asked today the clash is there"
          (add (str "(prov/invalidatedAtTime prop:" (subs oauth 0 12) " #xsd/dateTime \"2031-01-01T00:00:00Z\")")
               "--context" "vigencia" "--require" "vocab.prov" "--require" "vocab.dcterms" "--require" "vocab.owl" "--require" "vocab.kimun")
          (is (violated? (check)))
          (is (not (contains? (data (check)) :not-in-force))))
        (testing "1f. asked as it will be once that date has come: what the README says is left out and there is no clash"
          (let [e (check "--as-of" "2031-01-02")
                left (:not-in-force (data e))]
            (is (true? (:ok e)) (pr-str (:error e)))
            (is (= "2031-01-02" (:as-of left)))
            (is (= [oauth] (map :id (:statements left))))
            (is (= :valid-until (keyword (get-in left [:statements 0 :why :reason]))))
            (is (= "jp" (get-in left [:statements 0 :why :by])))
            (is (= :not-in-force (keyword (:value (fact e oauth)))))
            (is (= :true (keyword (:value (fact e saml)))))
            (is (true? (:conforms (value "(validate-shapes {:as-of \"2031-01-02\"})"))))
            (is (false? (:conforms (value "(validate-shapes {:as-of \"2030-12-31\"})"))))))
        (let [before (publish! "valid until 2031")]
          (testing "declare add writes the id whole from its start, and says so"
            (let [e (add (str "(dcterms/isReplacedBy prop:" (subs oauth 0 12) " prop:" (subs saml 0 8) ")"))]
              (is (= [{:given (subs oauth 0 12) :id oauth} {:given (subs saml 0 8) :id saml}] (get-in e [:data :expanded])))
              (is (str/includes? (slurp (str (fs/path *p* "kimun" "vigencia.clj"))) (str "(dcterms/isReplacedBy prop:" oauth " prop:" saml ")")))
              (is (= [] (get-in (run "declare" "about" "--proposition" oauth) [:data :properties :shortened])))))
          (testing "and refuses a start that names no statement, writing nothing"
            (let [was (slurp (str (fs/path *p* "kimun" "vigencia.clj")))
                  e (run "declare" "add" "--to" "kimun/vigencia.clj" "--by" "jp" "(owl/deprecated prop:0123456789ab true)")]
              (is (= :proposition/names-none (keyword (get-in e [:error :type]))))
              (is (str/includes? (get-in e [:error :message]) "`prop:0123456789ab` names no statement the project says now"))
              (is (= was (slurp (str (fs/path *p* "kimun" "vigencia.clj")))))
              (is (= :proposition/short-id
                     (keyword (get-in (run "declare" "add" "--to" "kimun/vigencia.clj" "--by" "jp" "(owl/deprecated prop:0123 true)") [:error :type]))))))
          (testing "1d. what the README says was overwritten by what the configuration says: there is no clash, and the answer says which statement was left out, by which property, who wrote it and since which publication"
            (publish! "replaced")
            (let [e (check)
                  left (:not-in-force (data e))
                  why (get-in left [:statements 0 :why])
                  report (text "check" "api-de-pagos" "--context" "qa")]
              (is (true? (:ok e)) (pr-str (:error e)))
              (is (= 0 (envelope/exit-code e)))
              (is (= 1 (:count left)))
              (is (= [oauth] (map :id (:statements left))))
              (is (= "(despliegue/modo-de-autenticacion api-de-pagos OAuth)" (get-in left [:statements 0 :statement])))
              (is (= {:reason :replaced-by :property "vocab.dcterms/isReplacedBy" :by "jp" :replaced-by saml}
                     (update (select-keys why [:reason :property :by :replaced-by]) :reason keyword)))
              (is (= "kimun/vigencia.clj" (get-in why [:declared-at :file])))
              (is (= 3 (get-in why [:since :n])) "the publication where kimun saw the property")
              (is (= :not-in-force (keyword (:value (fact e oauth)))))
              (is (= :true (keyword (:value (fact e saml)))))
              (is (= report (:report (data e))))
              (is (re-find #"(?m)^not in force today \(1 left out: still said, not counted when judging; not in force is not false\):$" report))
              (is (re-find #"(?m)^  \(despliegue/modo-de-autenticacion api-de-pagos OAuth\) [0-9a-f]{12} — replaced by [0-9a-f]{12} \(vocab\.dcterms/isReplacedBy\), which is in force; written by jp at kimun/vigencia\.clj:\d+, said since publication 3 \(commit [0-9a-f]{7}\) \([0-9a-f]{12}\)$" report))
              (is (re-find #"(?m)^  [0-9a-f]{12}  \(despliegue/modo-de-autenticacion api-de-pagos OAuth\)  not in force, so not judged — replaced by" report))
              (never-true-or-false report)))
          (testing "every form that judges answers the same, and none loses the statement in silence"
            (let [v (value "(validate-shapes)")
                  ov (value (str "(operational-value \"prop:" oauth "\")"))
                  all (run "check")]
              (is (true? (:conforms v)))
              (is (= [oauth] (map :id (get-in v [:not-in-force :statements]))))
              (is (= 1 (get-in v [:not-in-force :count])))
              (is (= :not-in-force (keyword (:value ov))))
              (is (= :replaced-by (keyword (get-in ov [:not-in-force :reason]))))
              (is (str/starts-with? (:because ov) "replaced by "))
              (is (true? (:ok all)) (pr-str (:error all)))
              (is (= [oauth] (map :id (get-in all [:data :not-in-force :statements]))))
              (is (re-find #"(?m)^rules — .*\n  nothing found\n  not in force today \(1 left out" (get-in all [:data :report])))))
          (testing "it is still said: q answers it, marked, and so do about and sharing"
            (let [rows (value "(q {:r \"despliegue/modo-de-autenticacion\" :context \"qa\"})")
                  about (run "declare" "about" "--proposition" (subs oauth 0 12))
                  sharing (run "declare" "sharing" "context=qa" "how=observed")]
              (is (= #{oauth saml} (set (map :id rows))))
              (is (= {oauth :replaced-by saml nil} (into {} (map (juxt :id #(some-> % :not-in-force :reason keyword))) rows)))
              (is (= [oauth] (map :id (get-in about [:data :not-in-force :statements]))))
              (is (= :firm (keyword (get-in about [:data :certainty :state]))) "its backing is where it was")
              (is (re-find #"(?m)^in force    no: replaced by [0-9a-f]{12}" (get-in about [:data :report])))
              (is (str/includes? (get-in about [:data :report]) "it is still said, with its sources; it is not counted when kimun judges. Not in force is not false"))
              (is (contains? (set (map :id (get-in sharing [:data :results]))) oauth))
              (is (= [oauth] (map :id (get-in sharing [:data :not-in-force :statements]))))
              (is (re-find #"(?m)^  id +context +read from +declared at +in force +statement$" (get-in sharing [:data :report])))
              (is (re-find (re-pattern (str "(?m)^  " (subs oauth 0 12) " .* no +\\(despliegue/modo-de-autenticacion api-de-pagos OAuth\\)$")) (get-in sharing [:data :report])))))
          (testing "asked as it was before kimun saw that property: the clash was there"
            (let [e (check "--as-of" before)]
              (is (violated? e))
              (is (= 3 (envelope/exit-code e)))
              (is (= before (get-in (data e) [:not-in-force :as-of])))
              (is (= [] (get-in (data e) [:not-in-force :statements])))
              (is (= 1 (get-in (data e) [:not-in-force :not-yet-said :count])) "the property itself, which kimun saw later")
              (is (false? (:conforms (value (str "(validate-shapes {:as-of " (pr-str before) "})")))))
              (is (= :false (keyword (:value (value (str "(operational-value \"prop:" oauth "\" {:as-of " (pr-str before) "})"))))))
              (is (= 3 (envelope/exit-code (run "check" "--as-of" before))))))
          (testing "if the new one falls, the old one is back"
            (add (str "(owl/deprecated prop:" saml " true)"))
            (let [e (check)]
              (is (true? (:ok e)) (pr-str (:error e)))
              (is (= [saml] (map :id (get-in (data e) [:not-in-force :statements]))))
              (is (= :true (keyword (:value (fact e oauth)))))))
          (testing "a date that is none is a usage error, and one before any publication leaves everything out and says so"
            (is (= 6 (envelope/exit-code (check "--as-of" "ayer"))))
            (is (= 6 (envelope/exit-code (run "check" "--as-of" "ayer"))))
            (is (= 6 (envelope/exit-code (run "declare" "sharing" "context=qa" "--as-of" "ayer"))))
            (let [e (check "--as-of" "2020-01-01")]
              (is (true? (:ok e)))
              (is (pos? (get-in (data e) [:not-in-force :not-yet-said :count])))
              (is (str/includes? (:report (data e)) "not said yet on that date")))))))))

;; ---------------------------------------------------------------------------
;; Example 3: «dates are formatted with moment», an old rule of the frontend, and a
;; component that later uses another library.

(def ^:private frontend
  (str "(ns frontend\n"
       "  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.sh :as sh]))\n\n"
       "(relation usa \"A usa la librería de fechas B.\" {:kind :object})\n"
       "(rdf/type frontend/Componente rdfs/Class)\n"
       "(rdf/type calendario frontend/Componente)\n"
       "(usa frontend moment)\n\n"
       ";; Las fechas se formatean con moment: un componente no usa una librería de fechas propia.\n"
       "(sh/NodeShape frontend/FechasConMoment\n"
       "  {sh/targetClass frontend/Componente\n"
       "   sh/property [{sh/path frontend/usa sh/maxCount 0}]})\n"))

(deftest a-rule-that-is-not-in-force-does-not-judge
  (with-project
    (fn [p]
      (fs/create-dirs (fs/path p "kimun"))
      (spit (str (fs/path p "kimun" "frontend.clj")) frontend))
    (fn []
      (let [t1 (publish! "the rule, and moment")
            _ (spit (str (fs/path *p* "kimun" "frontend.clj")) (str frontend "(usa calendario date-fns)\n"))
            t2 (publish! "the calendar uses date-fns")
            rule (:id (first (filter #(= "frontend/FechasConMoment" (get-in % [:a :term])) (value "(q {:r \"vocab.rdf/type\" :context \"frontend\"})"))))
            moment (id-of "frontend/usa" "frontend" "moment")
            datefns (id-of "frontend/usa" "frontend" "date-fns")
            check (fn [& more] (apply run "check" "calendario" "--context" "frontend" more))
            violated? (fn [e] (= :check/violated (keyword (get-in e [:error :type]))))
            data (fn [e] (or (:data e) (get-in e [:error :data])))
            rules-out (fn [e] (map (juxt :rule #(keyword (get-in % [:why :reason]))) (get-in (data e) [:not-in-force :rules])))
            requires ["--context" "vigencia" "--require" "vocab.prov" "--require" "vocab.owl" "--require" "vocab.kimun"]]
        (is (every? string? [rule moment datefns]))
        (testing "3a. no index of validity: the component clashes with the old rule"
          (is (violated? (check)))
          (is (= 3 (envelope/exit-code (run "check"))))
          (is (not (contains? (data (check)) :not-in-force))))
        (testing "3e. deprecated, with no date: the rule does not judge, and the answer says the rule is not in force and why"
          (let [form (str "(owl/deprecated prop:" (subs rule 0 12) " true)")]
            (apply add form requires)
            (let [e (check)
                  report (text "check" "calendario" "--context" "frontend")
                  all (run "check")]
              (is (true? (:ok e)) (pr-str (:error e)))
              (is (= [["frontend/FechasConMoment" :deprecated]] (rules-out e)))
              (is (= :unknown (keyword (:value (first (filter #(= datefns (:id %)) (:facts (data e))))))))
              (is (re-find #"(?m)^  rule frontend/FechasConMoment [0-9a-f]{12} — deprecated \(vocab\.owl/deprecated true\); written by jp at kimun/vigencia\.clj:\d+, in no publication yet \([0-9a-f]{12}\)$" report))
              (is (str/includes? report "unknown: no rule in force covers it"))
              (never-true-or-false report)
              (is (true? (:ok all)) (pr-str (:error all)))
              (is (= ["frontend/FechasConMoment"] (map :rule (get-in all [:data :not-in-force :rules]))))
              (is (true? (:conforms (value "(validate-shapes)"))) (pr-str (value "(validate-shapes)")))
              (is (= ["frontend/FechasConMoment"]
                     (map :rule (:rules-not-in-force (value (str "(operational-value \"prop:" datefns "\")"))))))
              (is (= [rule] (map :id (:rules (value "(not-in-force)"))))))
            (testing "the rule is still said, and taking the property back brings it back"
              (is (= [rule] (map :id (filter :not-in-force (value "(q {:context \"frontend\"})")))))
              (take-back (str "(owl/deprecated prop:" rule " true)"))
              (is (violated? (check))))))
        (testing "3c. «holds until» a date that has passed: asked today, the rule does not judge"
          (add (str "(prov/invalidatedAtTime prop:" rule " #xsd/dateTime " (pr-str t2) ")"))
          (let [e (check)]
            (is (true? (:ok e)) (pr-str (:error e)))
            (is (= [["frontend/FechasConMoment" :valid-until]] (rules-out e)))
            (is (= t2 (get-in (data e) [:not-in-force :rules 0 :why :until])))))
        (testing "3d. asked as it was before the component used the other library: the rule was in force and there was no clash"
          (publish! "until")
          (let [e (check "--as-of" t1)]
            (is (true? (:ok e)) (pr-str (:error e)))
            (is (= [] (rules-out e)) "the rule judged then")
            (is (contains? (set (get-in (data e) [:not-in-force :not-yet-said :ids])) datefns) "and kimun had not seen the component use date-fns")
            (is (= :not-in-force (keyword (:value (first (filter #(= datefns (:id %)) (:facts (data e))))))))
            (is (true? (:conforms (value (str "(validate-shapes {:as-of " (pr-str t1) "})")))))))
        (testing "3b. «valid while we use moment», and moment stopped being used: the rule does not judge, and the answer says what it depended on"
          (take-back (str "(prov/invalidatedAtTime prop:" rule " #xsd/dateTime " (pr-str t2) ")"))
          (is (violated? (check)))
          (add (str "(kimun/validWhile prop:" (subs rule 0 12) " prop:" (subs moment 0 12) ")"))
          (is (violated? (check)) "while moment is in force, so is the rule")
          (add (str "(prov/invalidatedAtTime prop:" (subs moment 0 12) " #xsd/dateTime " (pr-str t2) ")"))
          (let [e (check)
                why (get-in (data e) [:not-in-force :rules 0 :why])]
            (is (true? (:ok e)) (pr-str (:error e)))
            (is (= [["frontend/FechasConMoment" :valid-while]] (rules-out e)))
            (is (= moment (:while why)))
            (is (= :valid-until (keyword (get-in why [:because :reason]))))
            (is (= [moment] (map :id (get-in (data e) [:not-in-force :statements]))))
            (is (re-find #"it held while [0-9a-f]{12} did \(vocab\.kimun/validWhile\), and that one is not in force: it held until " (:report (data e))))))
        (testing "a validity written about a name is not read, and the answer says so and names the statement"
          (add "(owl/deprecated frontend/FechasConMoment true)")
          (let [unread (:unread (value "(not-in-force)"))]
            (is (= 1 (count unread)))
            (is (str/includes? (:why (first unread)) (str "the rule frontend/FechasConMoment is the statement prop:" rule)))))))))

(deftest q-and-declare-about-with-standing-answer-only-what-stands
  (with-project
    (fn [p]
      (fs/copy-tree (str (fs/path sources "r1")) p {:replace-existing true})
      (fs/copy-tree (str (fs/path sources "r2")) p {:replace-existing true})
      (fs/delete (fs/path p "kimun" "produccion.clj")))
    (fn []
      (publish! "qa: the README says OAuth, the configuration says SAML")
      (let [oauth (id-of "despliegue/modo-de-autenticacion" "qa" "OAuth")
            saml (id-of "despliegue/modo-de-autenticacion" "qa" "SAML")
            q (fn [form] (value form))
            results-ids (fn [data] (set (map (comp :id :proposition) (:results data))))
            about (fn [& more] (get-in (apply run "declare" "about" "api-de-pagos" more) [:data]))
            add-qa (fn [form] (let [e (run "declare" "add" "--to" "kimun/qa.clj" "--by" "jp" form)]
                                (is (true? (get-in e [:data :added])) (str form " -> " (pr-str (:error e)))) e))]
        (is (every? string? [oauth saml]))
        (testing "without the option the answers are the ones of today"
          (is (= #{oauth saml} (set (map :id (q "(q {:r \"despliegue/modo-de-autenticacion\" :context \"qa\"})")))))
          (is (contains? (results-ids (about)) oauth))
          (is (not (contains? (about) :not-in-force))))
        (testing "a :replaces leaves the old fact out of q and of declare about --standing, and the answer says why and what replaces it"
          (add-qa (str "^{:replaces \"" oauth "\"} (despliegue/modo-de-autenticacion api-de-pagos twofa)"))
          (let [twofa (id-of "despliegue/modo-de-autenticacion" "qa" "twofa")
                rows (q "(q {:r \"despliegue/modo-de-autenticacion\" :context \"qa\" :standing true})")
                data (about "--standing")
                left (:not-in-force data)]
            (is (= #{saml twofa} (set (map :id rows))))
            (is (not (contains? (results-ids data) oauth)))
            (is (contains? (results-ids data) saml))
            (is (= 1 (:count left)))
            (is (= [oauth] (map :id (:statements left))))
            (is (= :replaced (keyword (get-in left [:statements 0 :why :reason]))))
            (is (= twofa (get-in left [:statements 0 :why :replaced-by])))
            (is (= (count (:results data)) (get-in data [:summary :results])))))
        (testing "a deprecated fact is out too: one notion of standing"
          (add (str "(owl/deprecated prop:" saml " true)") "--context" "vigencia"
               "--require" "vocab.owl" "--require" "vocab.dcterms" "--require" "vocab.prov" "--require" "vocab.kimun")
          (let [rows (q "(q {:r \"despliegue/modo-de-autenticacion\" :context \"qa\" :standing true})")
                data (about "--standing")
                left (:not-in-force data)]
            (is (= #{(id-of "despliegue/modo-de-autenticacion" "qa" "twofa")} (set (map :id rows))))
            (is (= 2 (:count left)))
            (is (= #{oauth saml} (set (map :id (:statements left)))))
            (is (= #{:replaced :deprecated} (set (map (comp :reason :why) (:statements left)))))))
        (testing "asked by proposition with --standing, the out one is named in :not-in-force"
          (let [data (get-in (run "declare" "about" "--proposition" (subs oauth 0 12) "--standing") [:data])
                left (:not-in-force data)]
            (is (= [oauth] (map :id (:statements left))))
            (is (= :replaced (keyword (get-in left [:statements 0 :why :reason]))))))))))
