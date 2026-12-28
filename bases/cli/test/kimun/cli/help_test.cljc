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
   `doctor`, which fails when the project has a finding (this one has: the rule of QA is
   judged with the facts of every context)."
  [envelope]
  (or (:ok envelope) (= "doctor/failed" (get-in envelope [:error :type]))))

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
