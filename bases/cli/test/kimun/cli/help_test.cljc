(ns kimun.cli.help-test
  "The help, read as someone who just arrived reads it: every command the first screen
   names runs on the project of the test of the new agent
   (docs/v2/tests/agente-nuevo/proyecto), the example of every group runs, the forms of eval
   are listed one per line, and what a command line that fails prints and exits with."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.cli.main :as cli]
            [kimun.envelope.interface :as envelope]
            [kimun.host.interface :as host]
            [kimun.out.interface.out :as out]
            [kimun.project-session.interface :as project-session]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.service.in-process :as main]
            [kimun.surface.interface :as surface]
            [kimun.test-util.interface :as ktu]))

(def ^:private sources "docs/v2/tests/agente-nuevo/proyecto")

(def ^:dynamic *p* nil)

(defn- run-in [dir argv]
  (let [env (into {} (System/getenv))]
    (host/call-with env (str dir) #(main/run (vec argv) env (str dir)))))

(defn- run [& argv] (:envelope (run-in *p* argv)))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)}
                 "git" "-c" "user.name=t" "-c" "user.email=t@e" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- revision!
  "Applies revision `n` of the project to `p`, commits it and has kimun read it."
  [p n]
  (fs/copy-tree (str (fs/path sources (str "r" n))) p {:replace-existing true})
  (git! p "add" "-A")
  (git! p "commit" "-qm" (str "r" n))
  (let [r (:envelope (run-in p ["eval" "(summary)"]))]
    (when-not (:ok r) (throw (ex-info "kimun could not read the project" r)))))

(use-fixtures :once
  (fn [f]
    (let [p (str (fs/real-path (ktu/temp-dir "kimun-help-")))]
      (try
        (git! p "init" "-q" "-b" "main")
        (doseq [n [1 2 3]] (revision! p n))
        (binding [*p* p] (f))
        (finally
          (fs/delete-tree (project-session/database-dir p))
          (fs/delete-tree p))))))

(defn- words
  "The arguments of command line `s` as a shell splits them: spaces apart, '…' whole."
  [s]
  (mapv (fn [[_ quoted bare]] (or quoted bare)) (re-seq #"'([^']*)'|(\S+)" s)))

(defn- commands
  "The command lines `text` writes between backticks, without `kimun`."
  [text]
  (map second (re-seq #"`kimun ([^`]+)`" text)))

(defn- fact-id
  "The id of the statement «the API authenticates with SAML in QA»."
  []
  (:id (first (get-in (run "eval" "(q {:r \"despliegue/modo-de-autenticacion\" :context \"qa\"})") [:data :value]))))

(defn- with-names
  "Command line `s` with the capitals of the help replaced by names of the project."
  [s id]
  (reduce (fn [s [capital value]] (str/replace s (re-pattern (str "(?<![A-Za-z])" capital "(?![A-Za-z])")) value))
          s
          {"NAME" "api-de-pagos" "REL" "despliegue/modo-de-autenticacion" "C" "qa" "ID" id
           "PUB" "2" "FROM" "1" "TO" "2" "WORDS" "pagos" "PATTERN" "SAML" "TEXT" "pagos" "GROUP" "declare"}))

(def ^:private writes
  "The commands of the first screen that write: named there, not run here."
  #{"declare add" "declare remove" "history revert"})

(defn- ran?
  "True when `envelope` is the answer of a command that ran: ok, or the diagnosis of
   `check`, which fails when the project has a finding (this one has: the rule of QA is
   judged with the facts of every context)."
  [envelope]
  (or (:ok envelope) (contains? #{"check/failed" "check/violated"} (get-in envelope [:error :type]))))

(deftest every-command-of-the-first-screen-runs
  (let [id (fact-id)
        named (commands surface/usage)]
    (is (string? id))
    (is (< 20 (count named)) "the first screen names its commands between backticks")
    (doseq [line named
            :when (not (some #(str/starts-with? line %) writes))
            :let [argv (words (with-names line id))
                  e (apply run argv)]]
      (is (ran? e) (str line " -> " (pr-str argv) " " (pr-str (:error e)))))
    (testing "and they answer what the line says"
      (is (= #{"qa" "produccion"}
             (set (map (comp :context :proposition)
                       (get-in (run "declare" "about" "--path" "README.md") [:data :results])))))
      (is (= 3 (get-in (run "publications") [:data :count])))
      (is (false? (get-in (run "stores" "changed" "--since" "HEAD") [:data :dirty])))
      (is (= 2 (count (get-in (run "declare" "about" "--proposition" id) [:data :results]))) "one backing per source")
      (is (= 2 (count (get-in (run "eval" (str "(certainty \"prop:" id "\")")) [:data :value :supports]))))
      (is (contains? (get-in (run "eval" "(validate-shapes)") [:data :value]) :conforms))
      (is (str/includes? (get-in (run "eval" "(export-rdf {:format :trig :contexts [\"qa\"]})") [:data :value :text])
                         "urn:kimun:context:qa")))))

(deftest the-two-diagnoses-are-on-the-first-screen-each-saying-what-it-looks-at
  ;; JP, 2026-12-29: doctor mixed diagnosing the installation with diagnosing the knowledge
  ;; base. Someone who does not know kimun finds one command for each on the first screen.
  (testing "the first screen names both, what each looks at and what it does not"
    (is (re-find #"(?m)^  check the installation +`kimun doctor`   in any directory: .*It does not read what the project says" surface/usage))
    (is (re-find #"(?m)^  check the knowledge base +`kimun check`   .*structure.*backing.*rules.*It does not look at the installation" surface/usage))
    (is (not (re-find #"`kimun doctor`   the whole project" surface/usage))))
  (testing "the help of each says the same, and check still says its rules mix the contexts"
    (is (re-find #"(?m)^kimun doctor — the installation, in any directory.*It does not read what the project says: `kimun check`" (surface/help ["doctor"])))
    (is (re-find #"(?m)^kimun check — the knowledge base.*It does not look at the installation: `kimun doctor`" (surface/help ["check"])))
    (is (str/includes? (surface/help ["check"]) "judged with the facts of all contexts together"))
    (is (str/includes? (surface/help ["check"]) "A rule of context C is judged with the facts of every context together"))
    (is (re-find #"(?m)^  check A \[--context C\]" (surface/help ["check"])) "check NAME is still there"))
  (testing "doctor, on the example: the installation is complete and a project is here"
    (let [{e :envelope} (run-in *p* ["doctor" "--format" "text"])
          text (out/emit e "text")]
      (is (true? (:ok e)) (pr-str (:error e)))
      (is (= 0 (envelope/exit-code e)))
      (is (= "complete" (get-in e [:data :verdict])))
      (is (= {:here? true :root *p* :declarations 3 :git nil} (update (get-in e [:data :project]) :git #(when (not= *p* %) %))))
      (is (str/includes? text "the installation is complete; a project is here"))
      (is (not (re-find #"shapes/|qa/ModoUnico" text)) "nothing of what the project says")))
  (testing "check, on the example: the findings doctor gave, each under its part"
    (let [{e :envelope} (run-in *p* ["check" "--format" "text"])
          found (get-in e [:error :data :findings])
          text (out/emit e "text")]
      (is (= "check/failed" (get-in e [:error :type])))
      (is (= 3 (envelope/exit-code e)))
      (is (= [["shapes/Violation" :error :rules "api-de-pagos"] ["include/absent" :expected :structure nil]]
             (map (juxt :code (comp keyword name :severity) (comp keyword name :part) :doc) found)))
      (is (= "class despliegue/Servicio, field despliegue/modo-de-autenticacion: expected sh:maxCount 1 (shape qa/ModoUnico): 1 case, e.g. api-de-pagos"
             (:detail (first found))))
      (is (= [] (get-in e [:error :data :unchecked])))
      (is (re-find #"(?s)structure — .*include/absent.*backing — .*nothing found.*rules — .*shapes/Violation  api-de-pagos" text))))
  (testing "in a directory with nothing, doctor says there is no project and check finds nothing"
    (let [nothing (str (fs/real-path (ktu/temp-dir "kimun-help-empty-")))
          doctor (:envelope (run-in nothing ["doctor"]))
          check (:envelope (run-in nothing ["check"]))]
      (is (true? (:ok doctor)) (pr-str (:error doctor)))
      (is (false? (get-in doctor [:data :project :here?])))
      (is (str/includes? (get-in doctor [:data :report]) "the installation is complete; there is no project here"))
      (is (true? (:ok check)))
      (is (false? (get-in check [:data :project?])))
      (is (= ["include/no-git"] (map :code (get-in check [:data :findings]))))
      (fs/delete-tree (project-session/database-dir nothing)))))

(deftest the-battery-of-languages-is-a-task-of-the-first-screen
  ;; the question of the test of the new agent: «run the battery of tests of the languages
  ;; and say what happens and what is missing» (runs/agente-nuevo/2026-12-28-segunda-corrida.md, 16)
  (testing "the first screen names the command where one looks for it, and no longer as missing"
    (is (some #(= "languages" %) (commands surface/usage)))
    (is (re-find #"(?m)^  test the formal languages +`kimun languages`" surface/usage))
    (is (not (re-find #"battery|languages"
                      (first (str/split (subs surface/usage (str/index-of surface/usage "not yet")) #"\n\n")))))
    (is (some #{"languages"} (main/group-names))))
  (let [{:keys [envelope fmt]} (run-in *p* ["languages" "--format" "text"])
        rows (get-in envelope [:data :rows])
        text (out/emit envelope fmt)]
    (testing "it runs in any project and answers the ten languages by the three levels"
      (is (true? (:ok envelope)) (pr-str (:error envelope)))
      (is (= 0 (envelope/exit-code envelope)))
      (is (= 30 (count rows)))
      (is (= ["RDF" "SKOS" "SPARQL" "SHACL" "OWL RL" "SCXML" "Prolog" "ELIZA" "Lisp" "SHRDLU"]
             (distinct (map :language rows))))
      (is (every? #{"passed" "failed" "cantTell" "inapplicable" "untested"} (map :result rows)))
      (is (= 9 (count (filter #(contains? % :checks) rows))) "RDF, SKOS, SHACL and OWL RL levels 1 and 2, SPARQL level 3")
      (is (every? #(not (str/blank? (:why %))) rows)))
    (testing "as text it is the report alone: what is measured, the table and what is missing"
      (is (= "text" fmt))
      (is (= text (get-in envelope [:data :report])))
      (is (str/starts-with? text "kimun languages — the battery of formal languages"))
      (doseq [said ["level 1 represents" "level 3 runs alike" "untested      no case runs in this version"
                    "DELEGATED means that today kimun sends the case to the reference implementation"
                    "language level          result        what happened, or what is missing"
                    "Missing first: "]]
        (is (str/includes? text said) said))
      (testing "nothing is cut, and nothing sends the reader to a file or a plan he does not have"
        ;; runs/agente-nuevo/2026-12-28-cuarta-corrida.md, 7
        (is (not (str/includes? text "…")))
        (is (not (re-find #"desk/|docs/|\.md\b|kimun\.[a-z-]+\.[a-z]|plan nodes?|\b[A-Z]\d\b(?!\])" text)))
        (is (every? #(= (count (:needs %)) (count (:missing-first %))) rows))
        (is (every? #(not (re-find #"^[A-Z]\d+$" %)) (mapcat :missing-first rows)) "each node of the plan is said in words")
        (let [failed (first (filter #(= "failed" (:result %)) rows))]
          (is failed)
          (doseq [c (remove :ok (:checks failed))]
            (is (str/includes? (str/replace text #"\s+" " ") (str/replace (str (:found c)) #"\s+" " "))
                "what a failed check found is in the text, whole"))))
      (is (re-find #"(?m)^SHACL +3 runs alike +untested .*" text))
      (is (re-find #"(?m)^summary: \d+ passed · \d+ failed · \d+ cantTell · 1 inapplicable · 20 untested \(of 30 rows\)$" text)))
    (testing "the same from eval, and one language alone"
      (is (= (map (juxt :language :level) rows)
             (map (juxt :language :level) (get-in (run "eval" "(language-battery)") [:data :value :rows]))))
      (is (= ["SPARQL"] (distinct (map :language (get-in (run "languages" "sparql") [:data :rows]))))))
    (testing "a language it does not have is a usage error that lists the ones it has"
      (let [e (run "languages" "cobol")]
        (is (= 6 (envelope/exit-code e)))
        (is (str/includes? (get-in e [:error :message]) "RDF, SKOS, SPARQL, SHACL, OWL RL, SCXML, Prolog, ELIZA, Lisp, SHRDLU"))))))

(deftest the-example-of-every-group-runs
  (let [groups (cons "start" (main/group-names))
        examples (for [group groups
                       :let [line (second (re-find #"(?m)^example: kimun (.+)$" (surface/help ["help" group])))]
                       :when line]
                   [group line])]
    (is (< 15 (count examples)))
    (doseq [[group line] examples
            :let [argv (words line)
                  e (if (= "resident" group)
                      ;; the client answers `resident` itself
                      (:envelope (cli/answered-here argv {"KIMUN_RESIDENT_DIR" (str (ktu/temp-dir "kimun-help-resident-"))} *p*))
                      (apply run argv))]]
      (is (= group (if (= "start" group) "start" (first argv))) "the example is of its group")
      (is (ran? e) (str group ": " line " -> " (pr-str (:error e)))))
    (testing "a group without one says why"
      (doseq [group groups
              :let [text (surface/help ["help" group])]
              :when (not (or (re-find #"(?m)^example: " text) (str/includes? text " — retired: ")))]
        (is (str/includes? text "\nno example that runs anywhere: ") group)))))

(deftest the-forms-of-eval-are-listed-one-per-line
  (let [help (fn [& argv] (let [{:keys [envelope fmt]} (run-in *p* (into ["help" "forms"] argv))]
                            (is (= "text" fmt))
                            (get-in envelope [:data :usage])))
        whole (help)
        lines (str/split-lines whole)]
    (testing "all of them, by category, with what each does"
      (is (some #(re-matches #"\d+ forms; categories: kernel \d+ · .*semantic \d+.*" %) lines))
      (doseq [form ["(validate-shapes)" "(certainty)" "(anchors)" "(export-rdf)" "(q pattern & inputs)" "(publications)"]]
        (is (some #(str/starts-with? % (str "  " form)) lines) form))
      (is (< 100 (count lines)) "one form per line")
      (is (every? #(< (count %) 420) lines) "and no line is the whole catalog"))
    (testing "a category"
      (let [text (help "publications")]
        (is (str/includes? text "3 forms for `publications`:"))
        (is (str/includes? text "      e.g. (publication 2 {:context \"qa\"})"))
        (is (not (str/includes? text "(validate-shapes)")))))
    (testing "a word"
      (let [text (help "rdf")]
        (is (str/includes? text "  (export-rdf) | (export-rdf {:format :turtle|:trig :contexts [ctx ...]})"))
        (is (not (str/includes? text "  (grep pattern)")))))
    (testing "a word no form mentions"
      (is (str/includes? (help "zzzqqq") "no form of eval is in a category `zzzqqq` or mentions it")))
    (testing "the same, as data, in eval"
      (let [value #(get-in (run "eval" %) [:data :value])]
        (is (= ["publications" "publication" "publication-diff"] (map :name (:sdk (value "(sdk-catalog \"publications\")")))))
        (is (= [] (:repl (value "(sdk-catalog \"publications\")"))))
        (is (some #{"export-rdf"} (map :name (:sdk (value "(sdk-catalog \"rdf\")")))))
        (is (< 80 (count (:sdk (value "(sdk-catalog)")))))))
    (testing "the help of eval and the first screen say how to ask for them"
      (is (str/includes? (surface/help ["eval"]) "`kimun help forms WORD`"))
      (is (str/includes? surface/usage "kimun help forms [WORD]")))))

(deftest a-command-that-fails-says-so-in-its-exit-code-and-in-the-format-asked
  (testing "`vocab check` in a project that compiles no vocabulary fails with 1"
    (doseq [argv [["vocab" "check"] ["vocab" "check" "--format" "text"] ["vocab" "check" "sh"]]]
      (let [{:keys [envelope fmt]} (run-in *p* argv)]
        (is (false? (:ok envelope)) (pr-str argv))
        (is (= "vocab/missing" (get-in envelope [:error :type])) (pr-str argv))
        (is (= 1 (envelope/exit-code envelope)) (pr-str argv))
        (is (= 1 (:exit envelope)) (pr-str argv))
        (when (= "text" fmt)
          (is (str/starts-with? (out/emit envelope fmt) "✗ vocab/missing: "))))))
  (testing "an unknown group answers text when text is asked, and exits with 6"
    (doseq [argv [["lenguajes" "--format" "text"] ["lenguajes" "--format=text"] ["--format" "text" "lenguajes" "probar"]]]
      (let [{:keys [envelope fmt]} (run-in *p* argv)]
        (is (= "text" fmt) (pr-str argv))
        (is (= 6 (envelope/exit-code envelope)) (pr-str argv))
        (is (str/starts-with? (out/emit envelope fmt) "✗ eval/not-available: ") (pr-str argv)))))
  (testing "and so does a line that does not parse, with the format written either way"
    (doseq [argv [["lenguajes" "--todos" "--format" "text"] ["lenguajes" "--todos" "--format=text"]
                  ["vocab" "check" "--all" "--format=text"]]]
      (let [{:keys [envelope fmt]} (run-in *p* argv)]
        (is (= "text" fmt) (pr-str argv))
        (is (= 6 (envelope/exit-code envelope)) (pr-str argv))
        (is (str/starts-with? (out/emit envelope fmt) "✗ ") (pr-str argv))))))

;; What kimun says of itself, and of what backs a statement, is so
;; (runs/agente-nuevo/2026-12-28-tercera-corrida.md, «falso o engañoso»).

(deftest why-a-statement-holds-is-one-answer-down-to-the-source
  ;; question 10 of the test of the new agent: file, part, lines, text and revision of each
  (let [id (fact-id)
        data (:data (run "declare" "about" "--proposition" id))
        by-file (into {} (map (juxt :file identity)) (:backing data))
        readme (by-file "README.md")
        config (by-file "config/qa.yaml")]
    (is (= 2 (count (:backing data))))
    (testing "the part of the README: its lines counted from 1, its text and the publication that first said it"
      (is (= [["API de pagos" "QA"] {:type :paragraph :n 1}] (:part readme)))
      (is (= [7 7] (:lines readme)))
      (is (= "La API usa SAML como modo de autenticación." (str/trim (:text readme))))
      (is (= (nth (str/split-lines (slurp (str (fs/path *p* "README.md")))) 6) (str/trim-newline (:text readme))))
      (is (= :resolved (:status readme)))
      (is (= 3 (get-in readme [:since :n])))
      (is (= (git! *p* "log" "--format=%H" "-1" "--" "README.md") (get-in readme [:since :commit]))))
    (testing "the whole file of the configuration, said since the second publication"
      (is (= [] (:part config)))
      (is (= [1 (count (str/split-lines (slurp (str (fs/path *p* "config/qa.yaml")))))] (:lines config)))
      (is (str/includes? (:text config) "mode: saml"))
      (is (= 2 (get-in config [:since :n])))
      (is (= (git! *p* "log" "--format=%H" "-1" "--" "config/qa.yaml") (get-in config [:since :commit]))))
    (testing "each one names the statement it backs and the one that joins them"
      (is (= #{(str "prop:" id)} (set (map :of (:backing data)))))
      (is (= (set (map (comp :id :proposition) (:results data))) (set (map :proposition (:backing data))))))
    (testing "and how the statement itself stands, since when"
      (is (= :firm (get-in data [:certainty :state])))
      (is (= "(despliegue/modo-de-autenticacion api-de-pagos SAML)" (get-in data [:certainty :statement])))
      (is (= 2 (get-in data [:certainty :said-since :n])))
      (is (= [3 2] (map (comp :n :since) (get-in data [:certainty :supports])))))
    (testing "the same from eval, and by file"
      (let [value #(get-in (run "eval" %) [:data :value])]
        (is (= (:backing data) (value (str "(backing {:node \"prop:" id "\"})"))))
        (is (= (:certainty data) (value (str "(certainty \"prop:" id "\")"))))
        (is (= #{"QA" "Producción"}
               (set (map #(second (first (:part %))) (value "(backing {:path \"README.md\"})"))))
            "QA and Producción, one part of the README each")))
    (testing "what a file says comes with its lines and its text"
      (let [ss (get-in (run "declare" "about" "--path" "README.md") [:data :backing])]
        (is (= [[7 7] [11 11]] (sort (map :lines ss))))
        (is (every? #(str/includes? (:text %) "modo de autenticación") ss))
        (is (= #{1 3} (set (map (comp :n :since) ss))))))
    (testing "in memory there is no publication to say since when"
      (let [c (get-in (run "eval" "--memory" (str "(certainty \"prop:" id "\")")) [:data :value])]
        (is (= :firm (:state c)))
        (is (not-any? :since (:supports c)))
        (is (not (contains? c :said-since)))))))

(deftest a-statement-no-longer-said-is-not-one-never-said
  ;; question 12: OAuth in QA, said by two files, then by one, then by none
  (let [oauth (:id (first (filter #(= "(despliegue/modo-de-autenticacion api-de-pagos OAuth)" (:statement %))
                                  (get-in (run "publications" "show" "2" "--context" "qa") [:data :statements]))))
        value #(get-in (run "eval" %) [:data :value])
        c (value (str "(certainty \"prop:" oauth "\")"))]
    (is (string? oauth))
    (testing "it stopped at the third publication; before, the README and the configuration, then only the README"
      (is (= :not-said (:state c)))
      (is (= "(despliegue/modo-de-autenticacion api-de-pagos OAuth)" (:statement c)))
      (is (= [1 2 3] (map (comp :n c) [:said-since :last-said :stopped-at])))
      (is (= [[1 true ["README.md" "config/qa.yaml"]] [2 true ["README.md"]] [3 false nil]]
             (map (juxt (comp :n :publication) :said :sources) (:history c))))
      (is (= (git! *p* "rev-parse" "HEAD") (get-in c [:stopped-at :commit]))))
    (testing "nothing in the answer says whether it is so"
      (is (not (re-find #"(?i)false|untrue|wrong" (pr-str (dissoc c :history)))))
      (is (not (contains? c :supports))))
    (testing "one no publication said answers that, not nil"
      (is (= {:ref (str "prop:" (apply str (repeat 64 "0"))) :state :never-said}
             (value (str "(certainty \"prop:" (apply str (repeat 64 "0")) "\")")))))
    (testing "in memory kimun cannot tell them apart, and says so"
      (is (= {:state :not-said :history :unavailable}
             (select-keys (get-in (run "eval" "--memory" (str "(certainty \"prop:" oauth "\")")) [:data :value])
                          [:state :history]))))
    (testing "a term without supports is still nil"
      (is (nil? (value "(certainty \"OAuth\")"))))
    (testing "`declare about --proposition` of it has no results and says since when"
      (let [data (:data (run "declare" "about" "--proposition" oauth))]
        (is (= [] (:results data)))
        (is (= [] (:backing data)))
        (is (= c (:certainty data)))))))

(deftest a-check-that-reports-a-violation-exits-with-3
  (testing "`check`: the answer is the same, as the data of the failure"
    (let [e (run "check" "api-de-pagos" "--context" "qa")]
      (is (false? (:ok e)))
      (is (= "check/violated" (get-in e [:error :type])))
      (is (= 3 (envelope/exit-code e)))
      (is (= (envelope/exit-code (run "check")) (envelope/exit-code e)) "as check with no name")
      (is (= #{:false :unknown} (set (map (comp keyword name :value) (get-in e [:error :data :facts])))))
      (is (str/includes? (get-in e [:error :message]) "qa/ModoUnico"))
      (is (str/includes? (get-in e [:error :message]) "judged with the facts of every context together"))))
  (testing "a term no rule covers exits with 0"
    (is (= 0 (envelope/exit-code (run "check" "SAML" "--context" "qa")))))
  (testing "eval exits with 0, and its help says why and which command does not"
    (let [e (run "eval" "(validate-shapes)")]
      (is (false? (get-in e [:data :value :conforms])))
      (is (= 0 (envelope/exit-code e))))
    (doseq [text [(surface/help ["eval"]) (surface/help ["check"])
                  (get-in (run "help" "forms" "validate-shapes") [:data :usage])
                  (get-in (run "help" "forms" "operational-value") [:data :usage])]]
      (is (re-find #"exits? 0" text))
      (is (re-find #"`kimun check NAME --context C`|exit 3 \(check/violated" text)))
    (is (str/includes? surface/usage "exit 3 when a fact breaks one"))
    (is (str/includes? (surface/help ["check"]) "not yet: --context chooses the shapes, not the facts")
        "and it still says whose facts it judges")))

(deftest -o-writes-a-file-or-says-it-does-not
  (let [out (str (fs/path *p* "fuera.edn"))]
    (doseq [argv [["eval" "(summary)" "-o" out] ["(summary)" "-o" out] ["declare" "about" "--path" "README.md" "--output" out]
                  ["sparql" "ASK { ?a ?b ?c }" "-o" out] ["publications" "-o" out "--format" "text"]]]
      (let [e (apply run argv)]
        (is (= "cli/usage" (get-in e [:error :type])) (pr-str argv))
        (is (= 6 (envelope/exit-code e)) (pr-str argv))
        (is (str/includes? (get-in e [:error :message]) "writes no file") (pr-str argv))
        (is (str/includes? (get-in e [:error :message]) (str "> " out)) "it says how to keep the answer")
        (is (not (fs/exists? out)) (pr-str argv))))
    (testing "the one that writes still does, inside the project"
      (let [e (run "graph" "export" "-o" "fuera.json")]
        (is (true? (:ok e)) (pr-str (:error e)))
        (is (fs/exists? (fs/path *p* "fuera.json")))
        (fs/delete (fs/path *p* "fuera.json"))))
    (testing "asking for help with it is still help"
      (is (true? (:ok (run "eval" "-o" out "--help")))))
    (testing "the first screen no longer offers it anywhere"
      (is (not (re-find #"options anywhere:[^\n]*· -o FILE ·" surface/usage)))
      (is (str/includes? surface/usage "-o FILE is only for extract, render and graph export")))))

(deftest sparql-says-what-the-query-did-not-see
  (let [looked (get-in (run "sparql" "ASK { ?a ?b ?c }") [:data :looked])
        lost (get-in (run "eval" "(:lost (export-rdf {:format :trig}))") [:data :value])]
    (is (pos? (:lost looked)))
    (is (= (:lost looked) (reduce + (map :count (:lost-what looked)))))
    (is (every? #(and (:what %) (string? (:reason %)) (:example %)) (:lost-what looked)))
    (testing "and the form its help names lists each one"
      (is (str/includes? (surface/help ["sparql"]) "(:lost (export-rdf {:format :trig}))"))
      (is (= (:lost looked) (count lost)))
      (is (= (set (map (comp name :what) (:lost-what looked))) (set (map (comp name :what) lost)))))))

(deftest propagation-plan-says-it-looks-at-edits-already-made
  (let [text (get-in (run "help" "forms" "propagation-plan") [:data :usage])
        listed (first (filter #(str/starts-with? % "  (propagation-plan") (str/split-lines (get-in (run "help" "forms") [:data :usage]))))]
    (is (str/includes? listed "ALREADY MADE"))
    (is (str/includes? text "is not a what-if"))
    (testing "and so it is: with nothing edited the plan is empty"
      (let [plan (get-in (run "eval" "(propagation-plan \"README.md\")") [:data :value])]
        (is (map? plan))
        (is (every? empty? (filter coll? (vals plan))))))))

;; What kimun answers as text is read without a script, and a source that goes silent is
;; a question it answers (runs/agente-nuevo/2026-12-28-cuarta-corrida.md).

(defn- text-of
  "What `--format text` prints for `argv`."
  [& argv]
  (let [{:keys [envelope fmt]} (run-in *p* (conj (vec argv) "--format" "text"))]
    (is (= "text" fmt))
    (is (true? (:ok envelope)) (pr-str (:error envelope)))
    (out/emit envelope fmt)))

(defn- oauth-id
  "The id of «the API authenticates with OAuth in QA», which the third publication no longer says."
  []
  (:id (first (filter #(= "(despliegue/modo-de-autenticacion api-de-pagos OAuth)" (:statement %))
                      (get-in (run "publications" "show" "2" "--context" "qa") [:data :statements])))))

(deftest if-a-source-went-silent-what-would-still-be-backed
  ;; question 11: «if the README stopped saying it, would it still hold?»
  (let [id (fact-id)
        before (git! *p* "status" "--short")
        data (:data (run "declare" "without" "--path" "README.md"))
        by-of (into {} (map (juxt :of identity)) (:facts data))
        saml (by-of (str "prop:" id))]
    (testing "the first screen and the help of the group name it, and say what it is not"
      (is (re-find #"(?m)^  if a source went silent +`kimun declare without --path README.md`" surface/usage))
      (doseq [text [surface/usage (surface/help ["declare"]) (surface/help ["declare" "without"])
                    (get-in (run "help" "forms" "backing-without") [:data :usage])]]
        (is (re-find #"count over the backings" text))
        (is (re-find #"no rule" text))
        (is (re-find #"tries no new statement|does not try a new statement" text)))
      (is (str/includes? surface/usage "try a statement without writing it, inside a context")
          "trying a statement without writing it is still not there"))
    (testing "SAML in QA would still be backed by the configuration"
      (is (= {:backed-by-it 2 :still-backed 2 :without-backing 0} (:summary data)))
      (is (= :still-backed (:answer saml)))
      (is (= "(despliegue/modo-de-autenticacion api-de-pagos SAML)" (:statement saml)))
      (is (= "qa" (:context saml)))
      (is (= [:firm :firm] ((juxt :state-now :state-without) saml)))
      (is (= ["README.md"] (map :file (:silenced saml))))
      (is (= [[7 7]] (map :lines (:silenced saml))))
      (is (= ["config/qa.yaml"] (map :file (:remaining saml))))
      (is (str/includes? (:text (first (:remaining saml))) "mode: saml"))
      (is (= [2] (map (comp :n :since) (:remaining saml))) "and since which publication it says so"))
    (testing "the other source, and one fact alone by its shortened id"
      ;; a fact left without backing is the case of kimun.support.support-test: here every fact has two sources
      (let [data (:data (run "declare" "without" "--path" "config/qa.yaml" "--proposition" (subs id 0 12)))]
        (is (= [[(str "prop:" id) :still-backed]] (map (juxt :of :answer) (:facts data))))
        (is (= ["README.md"] (map :file (:remaining (first (:facts data))))) "the README still says it")))
    (testing "one part of the file, as an answer shows it"
      (let [part (pr-str (:part (first (:silenced saml))))
            data (:data (run "declare" "without" "--path" "README.md" "--part" part))]
        (is (= [(str "prop:" id)] (map :of (:facts data))))
        (is (= (:part (first (:silenced saml))) (get-in data [:source :part])))))
    (testing "a file that backs nothing answers no fact, and says so"
      (let [data (:data (run "declare" "without" "--path" "kimun/qa.clj"))]
        (is (= [] (:facts data)))
        (is (str/includes? (:report data) "no fact is backed by kimun/qa.clj"))))
    (testing "the same from eval"
      (let [value (get-in (run "eval" "(backing-without {:path \"README.md\"})") [:data :value])]
        (is (= (map (juxt :of :answer) (:facts data)) (map (juxt :of :answer) (:facts value))))
        (is (= (:summary data) (:summary value)))))
    (testing "without a source it is a usage error"
      (is (= 6 (envelope/exit-code (run "declare" "without"))))
      (is (= 6 (envelope/exit-code (run "declare" "without" "--path" "README.md" "--part" "QA")))))
    (testing "as text it says the answer in words, one block per fact"
      (let [text (text-of "declare" "without" "--path" "README.md")]
        (is (= text (:report data)))
        (is (re-find #"(?m)^STILL BACKED +\(despliegue/modo-de-autenticacion api-de-pagos SAML\) \[qa\] [0-9a-f]{12}$" text))
        (is (str/includes? text "it would still be backed by:\n    config/qa.yaml · whole file · lines 1-2"))
        (is (str/includes? text "| La API usa SAML como modo de autenticación."))
        (is (str/includes? text "it does\nnot say whether a statement is true or would be accepted"))))
    (testing "and nothing of the project changed"
      (is (= before (git! *p* "status" "--short"))))))

(deftest the-answers-as-text-are-rows-not-maps
  ;; the fourth run: «--format text are EDN maps in one line of thousands of characters»
  (let [id (fact-id)
        texts {"about --path" (text-of "declare" "about" "--path" "README.md")
               "about NAME" (text-of "declare" "about" "api-de-pagos")
               "about --proposition" (text-of "declare" "about" "--proposition" id)
               "without" (text-of "declare" "without" "--path" "README.md")
               "publications" (text-of "publications")
               "show" (text-of "publications" "show" "2" "--context" "qa")
               "diff" (text-of "publications" "diff" "1" "2")}]
    (doseq [[what text] texts]
      (testing what
        (is (not (re-find #":since |:statement |:results |:backing |:publications |:proposition \"" text)) "no map of the data is printed")
        (is (not (re-find #"[0-9a-f]{64}" (str/replace text (str "id          " id) ""))) "ids are shortened")
        (is (every? #(< (count %) 260) (str/split-lines text)) "no line is the whole answer")))
    (testing "one row per statement, with its context, the files it is read from and where it is declared"
      (is (re-find #"(?m)^  [0-9a-f]{12}  qa +README.md, config/qa.yaml +kimun/qa.clj:18, kimun/qa.clj:25 +\(despliegue/modo-de-autenticacion api-de-pagos SAML\)$"
                   (texts "about --path")))
      (is (re-find #"(?m)^  [0-9a-f]{12}  qa +config/qa.yaml +kimun/qa.clj:25 +\(despliegue/modo-de-autenticacion api-de-pagos SAML\)$"
                   (texts "show"))))
    (testing "one row per backing: file, part, lines, how it stands, since when, and what it says"
      (is (str/includes? (texts "about --proposition")
                         "  README.md · API de pagos › QA › paragraph 1 · line 7 · found now, unchanged · said since publication 3 (commit "))
      (is (str/includes? (texts "about --proposition") "      | La API usa SAML como modo de autenticación."))
      (is (str/includes? (texts "about --proposition") "stands      firm: ")))
    (testing "the publications and what changed between two"
      (is (re-find #"(?m)^  2  \S+  [0-9a-f]{7}  [0-9a-f]{8}$" (texts "publications")))
      (is (str/includes? (texts "diff") "files read whose content differs, which is what caused it: config/qa.yaml"))
      (is (re-find #"(?m)^appeared \(2\) — said at 2, not at 1:$" (texts "diff")))
      (is (re-find #"no longer read from config/qa.yaml" (texts "diff"))))
    (testing "the text is the :report of the data, which keeps every key it had"
      (let [data (:data (run "publications" "diff" "1" "2"))]
        (is (= (texts "diff") (:report data)))
        (is (every? #(contains? data %) [:root :from :to :files-changed :declarations-changed :summary :appeared :disappeared :changed])))
      (let [data (:data (run "declare" "about" "--path" "README.md"))]
        (is (= (texts "about --path") (:report data)))
        (is (every? #(contains? data %) [:root :path :results :backing :files :summary]))))
    (testing "the shortened id a text shows is one `about --proposition` takes"
      (let [data (:data (run "declare" "about" "--proposition" (subs id 0 12)))]
        (is (= id (:proposition data)))
        (is (= 2 (count (:backing data)))))
      (let [oauth (oauth-id)
            data (:data (run "declare" "about" "--proposition" (subs oauth 0 12)))]
        (is (= oauth (:proposition data)) "one no longer said too")
        (is (= :not-said (get-in data [:certainty :state])))))))

(deftest a-statement-no-longer-said-shows-what-backed-it-last
  ;; the fourth run, 8: «a proposition no longer said gives backing: []»
  (let [oauth (oauth-id)
        data (:data (run "declare" "about" "--proposition" oauth))
        then (:last-backing data)]
    (is (= [] (:backing data)) "nothing backs it now")
    (testing "at the second publication, the last one that said it, the README did"
      (is (= 2 (get-in then [:publication :n])))
      (is (= ["README.md"] (map :file (:backing then))))
      (is (= [[["API de pagos" "QA"] {:type :paragraph :n 1}]] (map :part (:backing then))))
      (is (= [[7 7]] (map :lines (:backing then))))
      (is (= ["La API usa OAuth como modo de autenticación."] (map (comp str/trim :text) (:backing then)))
          "the text of the file as it was then, not as it is now"))
    (testing "at the first one, the configuration too"
      (let [rows (get-in (run "eval" (str "(backing {:node \"prop:" oauth "\" :publication 1})")) [:data :value])]
        (is (= #{"README.md" "config/qa.yaml"} (set (map :file rows))))
        (is (some #(str/includes? (str (:text %)) "mode: oauth") rows))))
    (testing "the same from eval"
      (is (= (:backing then) (get-in (run "eval" (str "(backing {:node \"prop:" oauth "\" :publication 2})")) [:data :value]))))
    (testing "and the text says it"
      (let [text (text-of "declare" "about" "--proposition" oauth)]
        (is (str/includes? text "stands      not said now: no source says it. That is not that it is false"))
        (is (str/includes? text "what backed it at publication 2"))
        (is (str/includes? text "  README.md · API de pagos › QA › paragraph 1 · line 7 · as the file was at publication 2"))
        (is (str/includes? text "      | La API usa OAuth como modo de autenticación."))))
    (testing "one that is said has no :last-backing"
      (is (not (contains? (:data (run "declare" "about" "--proposition" (fact-id))) :last-backing))))))

(deftest a-publication-does-not-list-a-reader-whose-source-was-lost
  ;; the fourth run, 3: OAuth in QA at the second publication still listed the reader of config/qa.yaml
  (let [oauth (first (filter #(= "(despliegue/modo-de-autenticacion api-de-pagos OAuth)" (:statement %))
                             (get-in (run "publications" "show" "2" "--context" "qa") [:data :statements])))
        changed (first (get-in (run "publications" "diff" "1" "2") [:data :changed]))]
    (is (= ["README.md"] (:sources oauth)))
    (is (= 1 (count (:declared-at oauth))) "only the reader of the README says it then")
    (is (= (:id oauth) (:id changed)))
    (is (= ["config/qa.yaml"] (:sources-lost changed)))
    (is (= 1 (count (:declared-at-lost changed))) "and the diff says which place it lost")
    (is (not= (:declared-at oauth) (:declared-at-lost changed)))))

(deftest the-rdf-export-is-kept-in-a-file-with-one-command
  ;; the fourth run, 6: «getting the TriG into a file takes a script»
  (testing "as text the answer is the document alone"
    (let [text (text-of "graph" "export" "--rdf" "trig" "--context" "qa")]
      (is (str/starts-with? text "@prefix "))
      (is (str/includes? text "GRAPH <urn:kimun:context:qa>"))
      (is (not (str/includes? text "urn:kimun:context:produccion")))
      (is (re-find #"<urn:kimun:term:api-de-pagos>\s+<urn:kimun:term:despliegue%2Fmodo-de-autenticacion> <urn:kimun:term:SAML>" text)
          (subs text 0 (min 400 (count text))))
      (is (= (count (str/split-lines text))
             (count (str/split-lines (get-in (run "eval" "(export-rdf {:format :trig :contexts [\"qa\"]})") [:data :value :text]))))
          "the document of (export-rdf), statement by statement")))
  (testing "-o writes it inside the project"
    (let [e (run "graph" "export" "--rdf" "turtle" "-o" "fuera.ttl")]
      (is (true? (:ok e)) (pr-str (:error e)))
      (is (= "fuera.ttl" (get-in e [:data :path])))
      (is (str/starts-with? (slurp (str (fs/path *p* "fuera.ttl"))) "@prefix "))
      (fs/delete (fs/path *p* "fuera.ttl"))))
  (testing "another syntax is a usage error"
    (is (= 6 (envelope/exit-code (run "graph" "export" "--rdf" "n3")))))
  (testing "the first screen names it where one looks for an export"
    (is (re-find #"(?m)^  export to a standard format +`kimun graph export --rdf trig --context C --format text`" surface/usage))))

(deftest every-answer-with-lines-says-how-it-counts-them
  ;; the fourth run, 4: the export says line=6,7 for what `declare about` calls :lines [7 7]
  (let [id (fact-id)
        export (get-in (run "eval" "(export-rdf {:format :trig :contexts [\"qa\"]})") [:data :value])]
    (is (str/includes? (:text export) "line=6,7"))
    (is (re-find #"from 0.*line=6,7.*\[7 7\]" (:lines-counted export)))
    (doseq [data [(:data (run "declare" "about" "--proposition" id)) (:data (run "declare" "about" "--path" "README.md"))
                  (:data (run "declare" "without" "--path" "README.md"))]]
      (is (re-find #"from 1.*last one is included" (:lines-counted data))))
    (is (re-find #"from 0" (get-in (run "declare" "anchors") [:data :lines-counted])))
    (is (str/includes? (text-of "declare" "about" "--proposition" id) "lines counted from 1, the last one included"))))

(deftest a-shortened-id-names-the-same-statement-in-every-form
  ;; the fifth run, 2: `(certainty "prop:b2db2b871cde")`, the id as the texts show it, answered
  ;; :never-said of a statement two publications said. A false answer is worse than an error.
  (let [id (fact-id)
        oauth (oauth-id)
        short #(subs % 0 12)
        value #(get-in (run "eval" %) [:data :value])
        both (fn [form-of i] [(value (form-of (short i))) (value (form-of i))])
        same? (fn [form-of i] (let [[a b] (both form-of i)] (and (some? b) (= a b))))]
    (testing "one the project says now"
      (is (same? #(str "(certainty \"prop:" % "\")") id))
      (is (= :firm (:state (value (str "(certainty \"prop:" (short id) "\")")))))
      (is (same? #(str "(backing {:node \"prop:" % "\"})") id))
      (is (= 2 (count (value (str "(backing {:node \"prop:" (short id) "\"})")))))
      (is (same? #(str "(backing-without {:path \"README.md\" :node \"prop:" % "\"})") id))
      (is (= [(str "prop:" id)]
             (map :of (:facts (value (str "(backing-without {:path \"README.md\" :node \"prop:" (short id) "\"})"))))))
      (is (same? #(str "(consequences \"prop:" % "\")") id))
      (is (same? #(str "(operational-value \"prop:" % "\")") id))
      (is (same? #(str "(operational-value \"" % "\")") id) "without prop: too"))
    (testing "one it no longer says: not said, and never «never said»"
      (let [[a b] (both #(str "(certainty \"prop:" % "\")") oauth)]
        (is (= a b))
        (is (= :not-said (:state a)))
        (is (= (str "prop:" oauth) (:ref a)))
        (is (= [1 2 3] (map (comp :n a) [:said-since :last-said :stopped-at]))))
      (is (same? #(str "(backing {:node \"prop:" % "\" :publication 2})") oauth))
      (is (= ["README.md"] (map :file (value (str "(backing {:node \"prop:" (short oauth) "\" :publication 2})")))))
      (is (= :not-said (:state (value (str "(certainty \"prop:" (subs oauth 0 6) "\")")))) "six characters are enough"))
    (testing "in memory there are no publications to ask: the start of one it says now is still read"
      (is (= :firm (get-in (run "eval" "--memory" (str "(certainty \"prop:" (short id) "\")")) [:data :value :state]))))
    (testing "never said is only one no publication and no session has"
      (is (= {:ref "prop:000000000000" :state :never-said} (value "(certainty \"prop:000000000000\")"))))
    (testing "fewer than six characters name nothing, and kimun says so in place of «never said»"
      (doseq [r [(run "eval" (str "(certainty \"prop:" (subs oauth 0 5) "\")"))
                 (run "eval" (str "(backing {:node \"prop:" (subs id 0 5) "\"})"))
                 (run "declare" "about" "--proposition" (subs oauth 0 5))
                 (run "declare" "without" "--path" "README.md" "--proposition" (subs id 0 5))]]
        (is (false? (:ok r)))
        ;; a form of eval fails as session/eval with the message of the error; a command, with its type
        (is (contains? #{"proposition/short-id" "session/eval"} (get-in r [:error :type])) (pr-str (:error r)))
        (is (re-find #"is too short to name a statement: give its id whole \(64 characters\), or 6 characters or more of its start"
                     (str (get-in r [:error :message]))))
        (is (= 3 (:exit r))))
      (is (= ["proposition/short-id" "proposition/short-id"]
             (map #(get-in % [:error :type])
                  [(run "declare" "about" "--proposition" (subs oauth 0 5))
                   (run "declare" "without" "--path" "README.md" "--proposition" (subs id 0 5))]))))
    (testing "`declare without --proposition` answers the id whole"
      (is (= id (:proposition (:data (run "declare" "without" "--path" "README.md" "--proposition" (short id)))))))))

(deftest a-string-where-a-term-goes-says-how-to-write-it
  ;; the fifth run, 4: assert-prop with strings failed with graph/bad-object-kind and no way out
  (let [e (:error (run "eval" "(assert-prop \"despliegue/modo-de-autenticacion\" \"api-de-pagos\" \"OAuth\")"))]
    (is (= "graph/bad-object-kind" (:type e)))
    (is (str/includes? (:message e) "Name the term with a symbol, without quotes: OAuth, not \"OAuth\"") (:message e))
    (is (str/includes? (:message e) "(assert-prop despliegue/modo-de-autenticacion A OAuth)") (:message e))))

(deftest check-says-whose-rule-a-result-is
  ;; the fifth run, 3: `check api-de-pagos --context produccion` exits 0 with :value :unknown and
  ;; :shapes [], and under :results brought the violation of a rule of qa without saying whose
  (if-not (fs/exists? (semantic/python-path))
    (is true "semantic adapter not installed here; pySHACL path skipped")
    (let [r (run "check" "api-de-pagos" "--context" "produccion")
          facts (filter #(= "despliegue/modo-de-autenticacion" (:r %)) (get-in r [:data :facts]))]
      (is (true? (:ok r)) "D9: no rule of produccion judges it")
      (is (= 2 (count facts)))
      (doseq [f facts]
        (is (= [:unknown []] ((juxt :value :shapes) f)))
        (is (= [["qa/ModoUnico" "qa"]] (map (juxt :source-shape :shape-context) (:results f)))
            "the result is of a rule of qa, and it says so"))
      (testing "in its own context the same results say the same"
        (let [q (run "check" "api-de-pagos" "--context" "qa")]
          (is (= "check/violated" (get-in q [:error :type])))
          (is (= #{"qa"} (set (map :shape-context (mapcat :results (get-in q [:error :data :facts])))))))))))
