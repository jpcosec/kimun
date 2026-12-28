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
   `doctor` or of `check`, which fail when the project has a finding (this one has: the
   rule of QA is judged with the facts of every context)."
  [envelope]
  (or (:ok envelope) (contains? #{"doctor/failed" "check/violated"} (get-in envelope [:error :type]))))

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
      (is (= 5 (count (filter #(contains? % :checks) rows))) "RDF and SKOS levels 1 and 2, SPARQL level 3")
      (is (every? #(not (str/blank? (:why %))) rows)))
    (testing "as text it is the report alone: what is measured, the table and what is missing"
      (is (= "text" fmt))
      (is (= text (get-in envelope [:data :report])))
      (is (str/starts-with? text "kimun languages — the battery of formal languages"))
      (doseq [said ["level 1 represents" "level 3 runs alike" "untested      no case runs in this version"
                    "DELEGATED means that today kimun sends the case to the reference implementation"
                    "language level          result        what happened, or what is missing"
                    "Needs the plan node"]]
        (is (str/includes? text said) said))
      (is (re-find #"(?m)^SHACL +3 runs alike +untested .*" text))
      (is (re-find #"(?m)^summary: \d+ passed · \d+ failed · \d+ cantTell · 1 inapplicable · 24 untested \(of 30 rows\)$" text)))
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
      (is (= (envelope/exit-code (run "doctor")) (envelope/exit-code e)) "as doctor")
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
