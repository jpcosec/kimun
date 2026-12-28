(ns kimun.cli.publications-test
  "`kimun publications`, over the project of the test of the new agent
   (docs/v2/tests/agente-nuevo/proyecto): three revisions, kimun reading it after each,
   and the questions about time that test asks (preguntas.md 3, 4, 5 and 12)."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.project-session.interface :as project-session]
            [kimun.service.in-process :as main]
            [kimun.surface.interface :as surface]
            [kimun.test-util.interface :as ktu]))

(def ^:private sources "docs/v2/tests/agente-nuevo/proyecto")
(def ^:private mode "despliegue/modo-de-autenticacion")

(def ^:dynamic *p* nil)
(def ^:dynamic *commits* nil)

(defn- run [& argv] (:envelope (main/run (vec argv) {"USER" "tester"} *p*)))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)}
                 "git" "-c" "user.name=t" "-c" "user.email=t@e" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- revision!
  "Applies revision `n` of the project to `p`, commits it and has kimun read it; the commit."
  [p n]
  (fs/copy-tree (str (fs/path sources (str "r" n))) p {:replace-existing true})
  (git! p "add" "-A")
  (git! p "commit" "-qm" (str "r" n))
  (let [r (:envelope (main/run ["eval" "(summary)"] {"USER" "tester"} p))]
    (when-not (:ok r) (throw (ex-info "kimun could not read the project" r))))
  (git! p "rev-parse" "HEAD"))

(use-fixtures :once
  (fn [f]
    (let [p (str (fs/real-path (ktu/temp-dir "kimun-publications-")))]
      (try
        (git! p "init" "-q" "-b" "main")
        (binding [*p* p
                  *commits* (mapv #(revision! p %) [1 2 3])]
          (f))
        (finally
          (fs/delete-tree (project-session/database-dir p))
          (fs/delete-tree p))))))

(defn- fact [modo] (str "(" mode " api-de-pagos " modo ")"))

(defn- told
  "`{statement that-statement}` of `statements`."
  [statements]
  (into {} (map (juxt :statement identity)) statements))

(defn- of-qa [statements] (filter #(= "qa" (:context %)) statements))

(deftest kimun-wrote-a-publication-after-each-revision
  (let [r (run "publications")
        pubs (get-in r [:data :publications])]
    (is (true? (:ok r)) (pr-str (:error r)))
    (is (= "publications list" (:command r)))
    (is (= 3 (get-in r [:data :count])))
    (is (= [1 2 3] (map :n pubs)))
    (is (= *commits* (map :commit pubs)) "each says the commit it saw, not the first one")
    (is (= (sort (map :at pubs)) (map :at pubs)))
    (is (= pubs (get-in (run "publications" "list") [:data :publications])))
    (testing "asking again writes none"
      (is (= 3 (get-in (run "publications") [:data :count]))))))

(deftest question-3-what-the-second-publication-said-of-qa
  (let [r (run "publications" "show" "2" "--context" "qa")
        said (told (get-in r [:data :statements]))]
    (is (true? (:ok r)) (pr-str (:error r)))
    (is (= 2 (get-in r [:data :publication :n])))
    (is (= (second *commits*) (get-in r [:data :publication :commit])))
    (is (= {:context "qa"} (get-in r [:data :filter])))
    (is (= ["README.md"] (:sources (said (fact "OAuth")))) "OAuth, said by the README")
    (is (= ["config/qa.yaml"] (:sources (said (fact "SAML")))) "SAML, said by the configuration")
    (is (contains? said (str "(despliegue/dice (at \"README.md\" [\"API de pagos\" \"QA\"] {:type :paragraph, :n 1}) "
                             (fact "OAuth") ")"))
        "the part of the file is there, and the fact is written out")
    (is (every? #(= "qa" (:context %)) (get-in r [:data :statements])))
    (testing "the same by the commit it saw, and with nothing asked for only what the files said"
      (let [by-commit (run "publications" "show" (subs (second *commits*) 0 7))]
        (is (= 2 (get-in by-commit [:data :publication :n])))
        (is (string? (get-in by-commit [:data :showing])))
        (is (every? (comp seq :sources) (get-in by-commit [:data :statements])))
        (is (= 7 (get-in by-commit [:data :count])) "four of QA and three of Producción")
        (is (< 1000 (reduce + (vals (get-in by-commit [:data :contexts])))) "the vocabularies are counted, not listed")))))

(deftest question-4-what-changed-between-the-first-and-the-second
  (let [r (run "publications" "diff" "1" "2")
        {:keys [from to files-changed declarations-changed appeared disappeared changed summary]} (:data r)]
    (is (true? (:ok r)) (pr-str (:error r)))
    (is (= [1 2] [(:n from) (:n to)]))
    (testing "the cause: the revision that changes the configuration of QA"
      (is (= (second *commits*) (:commit to)))
      (is (= ["config/qa.yaml"] files-changed))
      (is (false? declarations-changed)))
    (testing "SAML appeared in QA, said by the configuration"
      (is (= ["config/qa.yaml"] (:sources ((told appeared) (fact "SAML")))))
      (is (= "qa" (:context ((told appeared) (fact "SAML"))))))
    (testing "OAuth is still said, by the README alone"
      (is (not (contains? (told disappeared) (fact "OAuth"))))
      (is (= {:sources ["README.md"] :sources-lost ["config/qa.yaml"]}
             (select-keys ((told changed) (fact "OAuth")) [:sources :sources-lost :sources-gained]))))
    (testing "Producción did not change"
      (is (every? #(= "qa" (:context %)) (concat appeared disappeared changed))))
    (is (= {:appeared 2 :disappeared 1 :changed 1} summary))))

(deftest question-5-what-changed-between-the-second-and-the-third
  (let [r (run "publications" "diff" "2" "3")
        {:keys [to files-changed appeared disappeared changed]} (:data r)]
    (is (true? (:ok r)) (pr-str (:error r)))
    (is (= (nth *commits* 2) (:commit to)))
    (is (= ["README.md"] files-changed))
    (testing "OAuth disappeared from QA: the README was its only source"
      (is (= ["README.md"] (:sources ((told disappeared) (fact "OAuth"))))))
    (testing "SAML gained the README"
      (is (= {:sources ["README.md" "config/qa.yaml"] :sources-gained ["README.md"]}
             (select-keys ((told changed) (fact "SAML")) [:sources :sources-lost :sources-gained]))))
    (testing "Producción did not change"
      (is (every? #(= "qa" (:context %)) (concat appeared disappeared changed))))))

(deftest question-12-since-when-oauth-is-not-said-of-qa-and-what-said-it
  (let [oauth (fn [n]
                (let [r (run "publications" "show" (str n) "--context" "qa" "--about" "OAuth")]
                  (is (true? (:ok r)) (pr-str (:error r)))
                  (:sources ((told (get-in r [:data :statements])) (fact "OAuth")))))]
    (is (= ["README.md" "config/qa.yaml"] (oauth 1)))
    (is (= ["README.md"] (oauth 2)))
    (is (nil? (oauth 3)) "no longer said in the third")))

(deftest a-name-no-publication-has-lists-the-ones-there-are
  (let [r (run "publications" "show" "9")]
    (is (false? (:ok r)))
    (is (= "publication/unknown" (get-in r [:error :type])))
    (is (= 1 (:exit r)))
    (is (str/includes? (get-in r [:error :message]) "3 publications: 1 ("))
    (is (str/includes? (get-in r [:error :message]) (str "commit " (subs (second *commits*) 0 7))))
    (is (= [1 2 3] (map :n (get-in r [:error :data :publications])))))
  (is (= "publication/unknown" (get-in (run "publications" "diff" "1" "r2") [:error :type]))))

(deftest misuse-is-a-usage-error-that-says-the-usage
  (doseq [argv [["publications" "show"] ["publications" "show" "1" "2"] ["publications" "diff" "1"]
                ["publications" "list" "x"] ["publications" "between" "1" "2"]]]
    (let [r (apply run argv)]
      (is (= "cli/usage" (get-in r [:error :type])) (pr-str argv))
      (is (= 6 (:exit r)) (pr-str argv))
      (is (str/includes? (get-in r [:error :message]) "publications diff FROM TO") (pr-str argv)))))

(deftest the-sdk-forms-answer-the-same
  (let [value #(get-in (run "eval" %) [:data :value])]
    (is (= (get-in (run "publications") [:data :publications]) (value "(publications)")))
    (is (= (get-in (run "publications" "show" "2" "--context" "qa") [:data :statements])
           (:statements (value "(publication 2 {:context \"qa\"})"))))
    (is (= (select-keys (:data (run "publications" "diff" "1" "2")) [:appeared :disappeared :changed :files-changed])
           (select-keys (value "(publication-diff 1 2)") [:appeared :disappeared :changed :files-changed])))
    (testing "the catalog and the help of the forms name them"
      (let [catalog (value "(sdk-catalog)")]
        (is (= #{"publications" "publication" "publication-diff"}
               (set (map :name (filter #(= "publications" (:category %)) (:sdk catalog))))))
        (is (= 3 (count (filter #(str/includes? (:form %) "publication") (:repl catalog)))))))
    (testing "a session in memory keeps no publications, and says so"
      (let [r (run "eval" "(publications)" "--memory")]
        (is (= "publication/no-database" (get-in r [:error :type])))
        (is (= 7 (:exit r)))))))

(deftest the-first-screen-of-the-help-names-the-publications
  (let [lines (str/split-lines (get-in (run "--help") [:data :usage]))
        at (first (keep-indexed (fn [i l] (when (str/includes? l "publicación") i)) lines))]
    (is (some? at) "the word a newcomer looks for")
    (is (< at 20) "among the things one wants to do")
    (is (some #(str/includes? % "`kimun publications diff FROM TO`") lines))
    (is (some #(str/includes? % "`kimun publications show PUB --context C`") lines)))
  (testing "and the help of the group says the rest"
    (let [usage (surface/help ["publications"])]
      (is (str/includes? usage "start when the database of the project was created"))
      (is (str/includes? usage "no `publications check`") "what it does not do yet")
      (is (str/includes? usage "publications show PUB"))
      (is (str/includes? usage "publications diff FROM TO"))
      (is (not (str/includes? usage "declare read"))))
    (is (str/includes? (surface/help ["publications" "diff"]) "publications diff FROM TO"))
    (is (not (str/includes? (surface/help ["publications" "diff"]) "publications show PUB")))))
