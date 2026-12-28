(ns kimun.doctor.installation-test
  "`kimun doctor`: the installation, in any directory. It says whether kimun is complete
   (the pod, the Python of the rule engine, the local database) and whether a project is
   here; it reads nothing of what a project says, and never exits with 3."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.doctor.installation :as installation]
            [kimun.envelope.interface :as envelope]
            [kimun.graph-store.interface :as graph-store]
            [kimun.host.interface :as host]
            [kimun.out.interface.out :as out]
            [kimun.project-session.interface :as project-session]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private env (into {} (System/getenv)))

(defn- run-in
  "`kimun ARGV` at `dir` with environment `env`: `{:envelope :fmt}`."
  [dir env argv]
  (host/call-with env (str dir) #(command/run (vec argv) env (str dir) test-sdk/base)))

(defn- doctor
  ([dir] (doctor dir env))
  ([dir env] (:envelope (run-in dir env ["doctor"]))))

(defn- component
  "The row of `name` in the answer `e` of doctor, ok or not."
  [e name]
  (first (filter #(= name (:component %)) (:components (or (:data e) (get-in e [:error :data]))))))

(defn- empty-dir []
  (str (fs/real-path (ktu/temp-dir "kimun-doctor-empty-"))))

(defn- project []
  (let [dir (str (fs/real-path (ktu/temp-dir "kimun-doctor-project-")))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.rules)\n(relation supports \"Supports\" {:kind :object})\n(supports claim evidence)\n")
    (process/shell {:dir dir :out :string :err :string} "git" "init" "-q")
    dir))

(deftest an-empty-directory-is-a-complete-installation-with-no-project
  (let [dir (empty-dir)
        {e :envelope} (run-in dir env ["doctor" "--format" "text"])
        text (out/emit e "text")]
    (is (true? (:ok e)) (pr-str (:error e)))
    (is (= "doctor" (:command e)))
    (is (= "complete" (get-in e [:data :verdict])))
    (is (true? (get-in e [:data :complete?])))
    (testing "it does not say ok without saying that no project is here"
      (is (= "absent" (:state (component e "project"))))
      (is (false? (get-in e [:data :project :here?])))
      (is (str/includes? text "the installation is complete"))
      (is (str/includes? text "no project here")))
    (testing "one row per component, each with its state"
      (is (= ["kimun" "pod" "python" "database" "resident" "project"]
             (map :component (get-in e [:data :components]))))
      (is (= "present" (:state (component e "kimun"))))
      (is (= "present" (:state (component e "pod"))))
      (is (= "present" (:state (component e "python"))))
      (is (re-find #"pyshacl \d" (:detail (component e "python"))))
      (doseq [row (get-in e [:data :components])]
        (is (str/includes? text (:component row)))))
    (testing "the text is the report alone, and says what it does not look at"
      (is (= text (get-in e [:data :report])))
      (is (str/includes? text "kimun check")))
    (testing "it made no database and no project"
      (is (empty? (fs/list-dir dir)))
      (is (= "absent" (:state (component e "database")))))))

(deftest a-project-is-said-to-be-here-and-is-not-read
  (let [dir (project)
        _ (spit (str (fs/path dir "kimun" "broken.clj")) "(ns s.broken)\n(this does not read")
        e (doctor dir)]
    (is (true? (:ok e)) "a declaration that does not read is of the base: `kimun check`")
    (is (= "present" (:state (component e "project"))))
    (is (= {:here? true :root dir :declarations 2 :git dir} (get-in e [:data :project])))
    (testing "without git it says so"
      (let [bare (empty-dir)]
        (fs/create-dirs (fs/path bare "kimun"))
        (spit (str (fs/path bare "kimun" "a.clj")) "(ns s.a)\n")
        (let [row (component (doctor bare) "project")]
          (is (= "present" (:state row)))
          (is (str/includes? (:detail row) "not inside a git repository")))))))

(deftest python-pointing-at-nothing-is-a-missing-component-not-a-broken-rule
  (let [e (doctor (empty-dir) (assoc env "KIMUN_SEMANTIC_PYTHON" "/no/such/python"))
        row (component e "python")]
    (is (false? (:ok e)))
    (is (= "doctor/incomplete" (get-in e [:error :type])))
    (is (= 7 (envelope/exit-code e)) "capability, never the 3 of a rule that does not hold")
    (is (= "missing" (:state row)))
    (is (str/includes? (:detail row) "/no/such/python"))
    (is (string? (:repair row)))
    (is (str/includes? (get-in e [:error :message]) "python"))
    (is (= "incomplete" (get-in e [:error :data :verdict])))
    (testing "as text: the report, with the row and what repairs it"
      (let [text (out/emit e "text")]
        (is (str/starts-with? text "✗ doctor/incomplete"))
        (is (re-find #"(?m)^  python +missing" text))
        (is (str/includes? text (:repair row)))))))

(deftest a-pod-that-is-nowhere-is-said
  (let [nowhere (empty-dir)
        rep (installation/diagnose (empty-dir)
                                   {:env env
                                    :pod-opts {:env {"KIMUN_POD" "/no/such/pod"} :home nowhere :root nowhere :bb nil}})
        row (first (filter #(= "pod" (:component %)) (:components rep)))]
    (is (= "missing" (:state row)))
    (is (str/includes? (:detail row) "/no/such/pod"))
    (is (str/includes? (:repair row) "kimun pod install"))
    (is (= "incomplete" (:verdict rep)))
    (is (false? (:complete? rep))))
  (testing "KIMUN_POD pointing at nothing is said even when another pod is found"
    (let [e (doctor (empty-dir) (assoc env "KIMUN_POD" "/no/such/pod"))
          row (component e "pod")]
      (is (str/includes? (:detail row) "/no/such/pod"))
      (is (contains? #{"present" "missing"} (:state row))))))

(deftest the-local-database-is-read-and-what-is-left-over-is-said
  (let [dir (project)
        cache (str (fs/real-path (ktu/temp-dir "kimun-doctor-cache-")))
        env (assoc env "XDG_CACHE_HOME" cache)
        read! #(run-in dir env ["eval" "(summary)"])]
    (try
      (testing "before anything read the project there is none"
        (is (= "absent" (:state (component (doctor dir env) "database")))))
      (is (true? (:ok (:envelope (read!)))))
      (graph-store/close-stores!)
      (let [db-dir (host/call-with env dir #(str (project-session/database-dir dir)))
            row (component (doctor dir env) "database")]
        (testing "once written it is read: where, how many publications and the schema"
          (is (= "present" (:state row)) (pr-str row))
          (is (str/includes? (:detail row) db-dir))
          (is (re-find #"1 publication" (:detail row)))
          (is (re-find #"schema version \d+" (:detail row))))
        (testing "the store of the engine before is said, as doctor said it"
          (fs/create-dirs (fs/path dir ".kimun" "datalevin"))
          (let [e (doctor dir env)]
            (is (true? (:ok e)))
            (is (= [{:severity :expected :category :store :code "store/obsolete" :doc ".kimun/datalevin"
                     :detail ".kimun/datalevin is no longer used and can be deleted; the database is rebuilt from the files"}]
                   (get-in e [:data :findings])))
            (is (str/includes? (get-in e [:data :report]) "store/obsolete")))
          ;; a `.kimun` in the project is where kimun would keep its database from then on
          (fs/delete-tree (fs/path dir ".kimun")))
        (testing "a publication that was not written is the database, exit 5"
          (let [branch (host/call-with env dir #(project-session/branch dir))
                f (fs/path db-dir (str "publish-error-" branch))]
            (spit (str f) "disk full")
            (let [e (doctor dir env)
                  found (first (filter #(= "store/not-written" (:code %)) (get-in e [:error :data :findings])))]
              (is (= "doctor/store" (get-in e [:error :type])))
              (is (= 5 (envelope/exit-code e)))
              (is (= "broken" (:state (component e "database"))))
              (is (= {:severity :repairable :category :store :doc db-dir
                      :detail "not stored in the database: disk full"
                      :repair "the next command writes it again; delete the directory to rebuild it from the files"}
                     (dissoc found :code))))
            (fs/delete f))))
      (finally
        (graph-store/close-stores!)
        (fs/delete-tree cache)))))

(deftest the-resident-is-said-when-the-command-runs-in-one
  (let [rep (installation/diagnose (empty-dir) {:env env :service {:socket "/run/x/s"}})
        row (first (filter #(= "resident" (:component %)) (:components rep)))]
    (is (= "present" (:state row)))
    (is (str/includes? (:detail row) "/run/x/s")))
  (is (= "absent" (:state (component (doctor (empty-dir)) "resident")))))

(deftest doctor-takes-no-arguments-and-no-finding-options
  (is (= "cli/usage" (get-in (:envelope (run-in (empty-dir) env ["doctor" "extra"])) [:error :type])))
  (testing "what it had for the findings of the base names where they went"
    (doseq [argv [["doctor" "--strict"] ["doctor" "--only" "error"] ["doctor" "--full"] ["doctor" "check"]]
            :let [e (:envelope (run-in (empty-dir) env argv))]]
      (is (= "cli/usage" (get-in e [:error :type])) (pr-str argv))
      (is (= 6 (envelope/exit-code e)))
      (is (str/includes? (get-in e [:error :message]) "kimun check") (pr-str argv)))))
