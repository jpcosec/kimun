(ns kimun.cli.index-test
  "Indexing a statement (JP, 2026-12-29: a context is the properties a series of statements
   share, and a statement should come indexed when it is written). On the project of the
   test of the new agent (docs/v2/tests/agente-nuevo/proyecto): every form the help of
   `declare` gives to index a statement is written with `declare add`, no id of the
   statements there were changes, what kimun judges answers the same, `declare about
   --proposition` answers what the statement brings apart from what was written about it,
   `declare about qa` what is said about a context and `declare sharing` the statements
   that share a set of properties."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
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

(defn- text [& argv] (let [{:keys [envelope fmt]} (run-in *p* (conj (vec argv) "--format" "text"))] (out/emit envelope fmt)))

(defn- value [form] (get-in (run "eval" form) [:data :value]))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)}
                 "git" "-c" "user.name=t" "-c" "user.email=t@e" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(use-fixtures :once
  (fn [f]
    (let [p (str (fs/real-path (ktu/temp-dir "kimun-index-")))]
      (try
        (git! p "init" "-q" "-b" "main")
        (doseq [n [1 2 3]]
          (fs/copy-tree (str (fs/path sources (str "r" n))) p {:replace-existing true})
          (git! p "add" "-A")
          (git! p "commit" "-qm" (str "r" n))
          (let [r (:envelope (run-in p ["eval" "(summary)"]))]
            (when-not (:ok r) (throw (ex-info "kimun could not read the project" r)))))
        (binding [*p* p] (f))
        (finally
          (fs/delete-tree (project-session/database-dir p))
          (fs/delete-tree p))))))

(defn- id-of
  "The id of the statement of relation `r` in context `c` whose B is the term `b`."
  [r c b]
  (:id (first (filter #(= b (get-in % [:b :term])) (value (str "(q {:r " (pr-str r) " :context " (pr-str c) "})"))))))

(defn- forms-of-the-help
  "The forms the help of `declare` gives to index a statement, as it writes them."
  []
  (->> (str/split-lines (surface/help ["help" "declare"]))
       (keep #(second (re-matches #"·\s+\S.*?  (\((?:dcterms|kimun|owl|prov|skos)/.+?\))  +vocab\..*" %)))
       vec))

(deftest a-statement-is-indexed-when-it-is-written
  (let [fact (id-of "despliegue/modo-de-autenticacion" "qa" "SAML")
        other (id-of "despliegue/modo-de-autenticacion" "produccion" "OAuth")
        rule (:id (first (filter #(= "qa/ModoUnico" (get-in % [:a :term])) (value "(q {:r \"vocab.rdf/type\" :context \"qa\"})"))))
        ids #(set (map :id (value "(q {})")))
        judged (fn [] [(value "(validate-shapes)")
                       (value (str "(operational-value \"prop:" fact "\")"))
                       ;; how many statements name the term grows with the ones written about its
                       ;; facts; which of them break which rule is what must not move
                       (-> (:error (run "check" "api-de-pagos" "--context" "qa"))
                           (select-keys [:type :message])
                           (update :message str/replace #" of \d+ facts " " of N facts "))
                       (map (juxt :code :doc :detail) (get-in (run "check") [:error :data :findings]))])
        before (ids)
        judged-before (judged)
        forms (forms-of-the-help)
        mine (fn [form] (reduce (fn [s [capital v]] (str/replace s capital v))
                                form
                                [["prop:ID" (str "prop:" fact)] ["prop:NEW-ID" (str "prop:" other)] ["prop:OTHER-ID" (str "prop:" other)]
                                 ["prop:RULE-ID" (str "prop:" rule)] ["TOPIC" "documentacion"] ["CHANNEL" "documento-leido"]
                                 ["THIS" "configuracion"] ["THAT" "documentacion"]]))
        validity? #(boolean (re-find #"^\((owl/deprecated|prov/invalidatedAtTime|dcterms/isReplacedBy|kimun/validWhile) " %))
        add (fn [form & more] (apply run "declare" "add" "--to" "kimun/indices.clj" "--by" "jp" (mine form) more))]
    (is (every? string? [fact other rule]))
    (testing "the help gives one form per property, each with the vocabulary that has its relation"
      (is (= ["dcterms/subject" "dcterms/language" "kimun/channel" "owl/deprecated" "prov/invalidatedAtTime"
              "dcterms/isReplacedBy" "kimun/validWhile" "skos/broader" "kimun/outweighs" "kimun/absolute"]
             (map #(second (re-find #"^\((\S+)" %)) forms))))
    (testing "every one of them is written as the help writes it, signed"
      (let [first-one (add (first forms) "--context" "indices" "--require" "vocab.dcterms" "--require" "vocab.kimun"
                           "--require" "vocab.owl" "--require" "vocab.prov" "--require" "vocab.skos")]
        (is (true? (get-in first-one [:data :added])) (pr-str (:error first-one)))
        ;; the ones of validity last: they are the ones kimun reads when it judges
        (doseq [form (remove validity? (rest forms)) :let [e (add form)]]
          (is (true? (get-in e [:data :added])) (str form " -> " (pr-str (:error e)))))
        (testing "of what it speaks, its language, its channel and what the base declares change nothing of what kimun judges"
          (is (= judged-before (judged))))
        (doseq [form (filter validity? forms) :let [e (add form)]]
          (is (true? (get-in e [:data :added])) (str form " -> " (pr-str (:error e)))))))
    (testing "the four relations no vocabulary has are kimun's own, each with its label and its comment"
      (doseq [r ["channel" "validWhile" "outweighs" "absolute"]
              :let [said (fn [rel] (value (str "(q {:r " (pr-str rel) " :a \"vocab.kimun/" r "\"})")))]]
        (is (seq (said "vocab.rdfs/label")) r)
        (is (seq (said "vocab.rdfs/comment")) r)))
    (testing "no id of the statements there were changed, and each property is one more statement"
      (let [after (ids)]
        (is (empty? (remove after before)))
        (is (= (count forms) (count (value "(q {:context \"indices\"})"))))))
    (testing "the ones of validity are read: the fact written as deprecated is left out, and the answer says so (kimun.cli.validity-test)"
      (let [v (value "(validate-shapes)")]
        (is (= [fact] (map :id (get-in v [:not-in-force :statements]))))
        (is (= :deprecated (keyword (get-in v [:not-in-force :statements 0 :why :reason]))))))
    (testing "about --proposition answers what it brings apart from what was written about it"
      (let [e (run "declare" "about" "--proposition" (subs fact 0 12))
            {:keys [brought written shortened]} (get-in e [:data :properties])
            of (fn [k] (map :value (filter #(= k (:property %)) brought)))
            report (get-in e [:data :report])]
        (is (true? (:ok e)) (pr-str (:error e)))
        (is (= ["qa"] (of "context")))
        (is (= ["observed"] (of "how")))
        (is (= ["README.md" "config/qa.yaml"] (of "source")))
        (is (= ["Markdown" "YAML"] (of "source-language")))
        (is (= ["kimun/qa.clj:10" "kimun/qa.clj:20"] (of "reader")))
        (is (= [[["API de pagos" "QA"] {:type :paragraph :n 1}]]
               (map :part (:parts (first (filter #(= "source" (:property %)) brought))))))
        (is (= ["2"] (of "said-since")) "the when is the publication where kimun saw it")
        (is (= 2 (get-in (first (filter #(= "said-since" (:property %)) brought)) [:publication :n])))
        (is (= [["vocab.dcterms/subject" "documentacion" "jp"] ["vocab.dcterms/language" "es" "jp"]
                ["vocab.kimun/channel" "documento-leido" "jp"] ["vocab.owl/deprecated" "true" "jp"]
                ["vocab.prov/invalidatedAtTime" "2027-06-01T00:00:00Z" "jp"] ["vocab.dcterms/isReplacedBy" other "jp"]
                ["vocab.kimun/validWhile" other "jp"]]
               (map (juxt :property :value :by) written)))
        (is (every? #(= "kimun/indices.clj" (get-in % [:declared-at :file])) written))
        (is (= [] shortened))
        (is (= 2 (count (get-in e [:data :backing]))) "and what it answered before is still there")
        (is (= :firm (keyword (get-in e [:data :certainty :state]))))
        (is (re-find #"(?m)^brought by how it was said \(read from the statement itself; nobody wrote them\):$" report))
        (is (re-find #"(?m)^  source +README\.md +API de pagos › QA › paragraph 1 · line 7$" report))
        (is (re-find #"(?m)^  source-language +Markdown +deduced from \.md$" report))
        (is (re-find #"(?m)^  said-since +2 +publication 2 \(commit [0-9a-f]{7}\)" report))
        (is (re-find #"(?m)^written about it \(7; each one is a statement of its own, with who wrote it\):$" report))
        (is (re-find #"(?m)^  vocab\.kimun/channel +documento-leido +jp +kimun/indices\.clj:\d+ +publication \d+ \(commit [0-9a-f]{7}\) +[0-9a-f]{12}$" report))
        (is (str/includes? report "`kimun declare sharing context=qa source=README.md vocab.dcterms/subject=documentacion`"))
        (is (not (re-find #"(?i)\b(true|false)\b(?! +jp)|\bvisible\b|\bscope\b" (subs report (str/index-of report "its properties")
                                                                                      (str/index-of report "statements name it"))))
            "said, backed, in force: never true or false")))
    (testing "an id written shortened in a declaration file by hand names no statement, and about says so (`declare add` writes it whole: kimun.cli.validity-test)"
      (spit (str (fs/path *p* "kimun" "indices.clj")) (str "(dcterms/subject prop:" (subs fact 0 12) " corta)\n") :append true)
      (let [e (run "declare" "about" "--proposition" fact)]
        (is (= [["vocab.dcterms/subject" "corta" (subs fact 0 12)]]
               (map (juxt :property :value :given) (get-in e [:data :properties :shortened]))))
        (is (= 7 (count (get-in e [:data :properties :written]))))
        (is (str/includes? (get-in e [:data :report]) "1 statement names the start of its id. In a declaration file an id goes whole"))))
    (testing "about a context: what is said about it, and that statements were written under it"
      (let [e (run "declare" "about" "qa")
            {:keys [written origin]} (get-in e [:data :properties])]
        (is (= [["vocab.skos/broader" "deployment" "jp"]] (map (juxt :property :value :by) written)))
        (is (= ["kimun/qa.clj"] (:files origin)))
        (is (pos? (:statements origin)))
        (is (re-find #"(?m)^qa is a context of origin: \d+ statements were written under it \(kimun/qa\.clj\)" (get-in e [:data :report])))
        (is (re-find #"(?m)^said about qa \(1; each one is a statement of its own, with who wrote it\):$" (get-in e [:data :report])))))
    (testing "sharing: the statements that have every property asked for"
      (let [shared (fn [& specs] (let [e (apply run "declare" "sharing" specs)]
                                   (is (true? (:ok e)) (pr-str (:error e)))
                                   (map :id (get-in e [:data :results]))))]
        (is (= [fact] (shared "dcterms/subject=documentacion")))
        (is (= [fact] (shared "context=qa" "source=README.md" "vocab.kimun/channel=documento-leido")))
        (is (= #{fact other} (set (shared "source-language=Markdown" "how=observed" "source-language=YAML"))))
        (is (= [fact] (shared "source=README.md" "said-since=2")))
        (is (= [] (shared "context=produccion" "kimun/channel=documento-leido")))
        (is (= [fact] (shared (str "kimun/validWhile=" (subs other 0 12)))) "a statement, by the start of its id"))
      (let [e (run "declare" "sharing" "context=qa" "dcterms/subject=documentacion")
            report (text "declare" "sharing" "context=qa" "dcterms/subject=documentacion")]
        (is (= [{:property "context" :value "qa"} {:property "vocab.dcterms/subject" :value "documentacion"}]
               (get-in e [:data :properties])))
        (is (= {:results 1} (get-in e [:data :summary])))
        (is (= report (get-in e [:data :report])))
        (is (str/starts-with? report "kimun declare sharing context=qa vocab.dcterms/subject=documentacion — the statements that have every one of these properties"))
        (is (re-find #"(?m)^1 statement has them:$" report))
        (is (str/includes? report "(despliegue/modo-de-autenticacion api-de-pagos SAML)")))
      (testing "no property, or a name that is neither a relation nor one a statement brings, is a usage error"
        (is (= 6 (envelope/exit-code (run "declare" "sharing"))))
        (let [e (run "declare" "sharing" "colour=red")]
          (is (= 6 (envelope/exit-code e)))
          (is (str/includes? (get-in e [:error :message]) "context, how, by, reader, declared-at, source, source-language, said-since")))))))

(deftest the-first-screen-says-how-to-index-a-statement
  (is (re-find #"(?m)^  index a statement +`kimun declare about --proposition ID`   its properties too: .*apart from the ones written about it, each with who wrote it · what is said about a context: `kimun declare about C`$" surface/usage))
  (is (re-find #"(?m)^ +`kimun declare sharing context=C source=README\.md`   the statements that share a set of properties \(a context is the properties a series of statements share\) · write one: `kimun declare add --to kimun/FILE\.clj --by YOU '\(dcterms/subject prop:ID TOPIC\)'` \(ID whole or its start\); .*`kimun help declare`$" surface/usage))
  (let [help (surface/help ["help" "declare"])]
    (is (re-find #"(?m)^  declare sharing NAME=VALUE…" help))
    (is (str/includes? help "when it was said is never written: it is the publication where kimun saw it (said-since)"))
    (is (str/includes? help "read when kimun judges: deprecated, holds until, replaced by and holds while"))
    (is (not (re-find #"(?i)\bvisible\b|\bscope\b" help)))))
