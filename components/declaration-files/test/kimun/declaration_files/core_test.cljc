(ns kimun.declaration-files.core-test
  "Direct tests of `kimun.declaration-files.core` on a throwaway project: reading the declarations and the
   readers' propositions, the terms, `about` by term, path and proposition, `members`, the anchors
   of `(at …)`, and `add`/`remove` of a form. The `kimun declare` group is exercised through the
   CLI in the face tests; here the ops layer is tested on its own."
  (:require [babashka.fs :as fs]
            [babashka.process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.declaration-files.core :as d]
            [kimun.test-util.interface :as ktu]))

(def ^:private app
  (str "(ns app)\n\n"
       "(relation isa \"A es de la clase B.\")\n"
       "(relation tagged \"A lleva la etiqueta B.\")\n\n"
       "(isa widget Isomorphic.\n"))   ; deliberately left open: the broken fixture

(def ^:private good
  (str "(ns app)\n\n"
       "(relation isa \"A es de la clase B.\")\n"
       "(relation tagged \"A lleva la etiqueta B.\")\n\n"
       "(isa widget Gadget)\n"
       "(tagged widget Topic)\n"))

(def ^:private reader-app
  (str "(ns app)\n\n"
       "(relation isa \"A es de la clase B.\")\n"
       "(relation tagged \"A lleva la etiqueta B.\")\n\n"
       "(defn read-note [doc]\n"
       "  (let [id (symbol (get-in doc [:front \"id\"]))]\n"
       "    (isa id Note)))\n\n"
       "(reading (files \"docs/*.md\") read-note)\n"))

(defn- project!
  "A temp project with `files` (`{rel text}`) written; `git init` when `git?`."
  [files & {:keys [git?]}]
  (let [dir (ktu/temp-dir "kimun-ops-declare-")]
    (doseq [[rel text] files]
      (let [f (fs/path dir rel)]
        (fs/create-dirs (fs/parent f))
        (spit (str f) text)))
    (when git?
      (let [r (babashka.process/shell {:dir dir :out :string :err :string :continue true}
                                      "git" "init" "-q")]
        (when-not (zero? (:exit r)) (throw (ex-info "git init failed" {})))))
    dir))

(defn- err-of [f] (try (f) nil (catch Exception e (:type (ex-data e)))))

(defn- ctx [dir] {:cwd dir :env {}})

(deftest reading-the-project-reports-declarations-readings-and-errors
  (let [dir (project! {"kimun/app.clj" reader-app
                       "docs/n.md" "---\nid: nota-1\n---\n\n# Título\n\nCuerpo.\n"})]
    (testing "with readers: files, propositions, readers' propositions and their counts"
      (let [{:keys [data]} (d/read-files [] {} (ctx dir))]
        (is (= 1 (count (:files data))))
        (is (= "app" (:context (first (:files data)))))
        (is (= 1 (count (:read-propositions data))))
        (is (= 1 (get-in data [:summary :readings])))
        (is (= 1 (get-in data [:summary :read-propositions])))
        (is (= [] (:reading-errors data)))))
    (testing "--declared-only runs no reader"
      (let [{:keys [data]} (d/read-files [] {:declared-only true} (ctx dir))]
        (is (empty? (:read-propositions data)) "no reader runs, so nothing is read")))
    (testing "a file that does not exist and one that does not evaluate"
      (is (= :declare/missing (err-of #(d/read-files ["kimun/nope.clj"] {} (ctx dir)))))
      (let [bad (project! {"kimun/app.clj" app})]
        (let [e (try (d/read-files [] {} (ctx bad)) nil (catch Exception e e))]
          (is (str/starts-with? (str (:type (ex-data e))) ":declare/"))
          (is (str/includes? (ex-message e) "kimun/app.clj") "the error names the file"))))))

(deftest terms-are-the-terms-of-the-propositions-with-their-ancestors
  (let [dir (project! {"kimun/app.clj" good})
        {:keys [data]} (d/terms [] {} (ctx dir))
        by (into {} (map (juxt :term identity)) (:terms data))]
    (is (contains? by "Gadget"))
    (is (contains? by "widget"))
    (is (pos? (:count (get by "widget"))))
    (is (= 3 (get-in data [:summary :terms])) "widget, Gadget and Topic: the terms the propositions name")
    (is (= 0 (get-in data [:summary :implicit])))
    (is (= ["Gadget" "Topic" "widget"] (sort (map :term (:terms data)))))))

(deftest about-answers-by-term-path-and-proposition-and-rejects-bad-usage
  (let [dir (project! {"kimun/app.clj" reader-app
                       "docs/n.md" "---\nid: nota-1\n---\n\n# Título\n\nCuerpo.\n"})
        c (ctx dir)]
    (testing "by term"
      (let [{:keys [data]} (d/about ["Note"] {} c)]
        (is (= "Note" (:term data)))
        (is (= [{:term "nota-1"}] (mapv #(get-in % [:proposition :a]) (:results data))))))
    (testing "by path: a row for the (files …) pattern that reaches it"
      (let [{:keys [data]} (d/about [] {:path "docs/n.md"} c)]
        (is (= "docs/n.md" (:path data)))
        (is (= [:source] (mapv :via (:results data))) "the row comes from the file the proposition was read from")))
    (testing "by proposition"
      (let [id (-> (d/about ["Note"] {} c) :data :results first :proposition :id)
            {:keys [data]} (d/about [] {:proposition id} c)]
        (is (= id (:proposition data)))
        (is (= "app/isa" (get-in data [:proposition-record :r])))))
    (testing "usage: a path outside the root, --exact with --path, and no TERM"
      (is (= :cli/usage (err-of #(d/about [] {:path "../x.md"} c))))
      (is (= :cli/usage (err-of #(d/about [] {:path "docs/n.md" :exact true} c))))
      (is (= :cli/usage (err-of #(d/about [] {} c)))))))

(deftest about-answers-the-properties-and-sharing-the-statements-that-share-them
  ;; a context is the properties a series of statements share (JP, 2026-12-29)
  (let [dir (project! {"kimun/app.clj" reader-app
                       "docs/n.md" "---\nid: nota-1\n---\n\n# Título\n\nCuerpo.\n"})
        c (ctx dir)
        id (-> (d/about ["Note"] {} c) :data :results first :proposition :id)
        _ (spit (str (fs/path dir "kimun/idx.clj"))
                (str "(ns idx (:require [vocab.dcterms :as dcterms] [vocab.kimun :as kimun]))\n"
                     "^{:by \"ana\"} (dcterms/subject prop:" id " notas)\n"
                     "(kimun/channel prop:" id " documento-leido)\n"
                     "(kimun/outweighs app idx)\n"))
        again (-> (d/about ["Note"] {} c) :data :results first :proposition :id)]
    (is (= id again) "writing about a statement does not change its id")
    (testing "of a statement: what it brings apart from what was written about it, each with who wrote it"
      (let [{:keys [brought written]} (:properties (:data (d/about [] {:proposition id} c)))]
        (is (= [["context" "app"] ["how" "observed"] ["reader" "kimun/app.clj:10"] ["declared-at" "kimun/app.clj"]
                ["source" "docs/n.md"] ["source-language" "Markdown"]]
               (mapv (juxt :property :value) brought)))
        (is (= [["vocab.dcterms/subject" "notas" "ana"] ["vocab.kimun/channel" "documento-leido" nil]]
               (mapv (juxt :property :value :by) written)))))
    (testing "of a name: what is said about it, and that statements were written under it"
      (let [p (:properties (:data (d/about ["app"] {} c)))]
        (is (= [["vocab.kimun/outweighs" "idx"]] (mapv (juxt :property :value) (:written p))))
        (is (= ["kimun/app.clj"] (get-in p [:origin :files])))))
    (testing "sharing: every property asked for, brought or written"
      (let [ids (fn [& specs] (mapv :id (:results (:data (d/sharing (vec specs) {} c)))))]
        (is (= [id] (ids "context=app" "kimun/channel=documento-leido")))
        (is (= [id] (ids "dcterms/subject=notas" "source=docs/n.md")))
        (is (= [] (ids "context=idx" "dcterms/subject=notas")))
        (is (= :cli/usage (err-of #(d/sharing [] {} c))))
        (is (= :cli/usage (err-of #(d/sharing ["nothing"] {} c))))))))

(deftest members-expands-a-pattern-now-and-takes-one-pattern
  (let [dir (project! {"kimun/app.clj" good "docs/a.md" "# A\n" "docs/b.md" "# B\n"} :git? true)
        c (ctx dir)]
    (let [{:keys [data]} (d/members ["docs/*.md"] {} c)]
      (is (= "docs/*.md" (:pattern data)))
      (is (= ["docs/a.md" "docs/b.md"] (vec (:members data))))
      (is (= :git (:files-from data)) "a git repo lists its files from git"))
    (is (= :cli/usage (err-of #(d/members ["docs/*.md" "extra"] {} c))))
    (is (= :cli/usage (err-of #(d/members [] {} c))))))

(deftest anchors-resolve-what-a-declaration-names
  (let [dir (project! {"docs/n.md" "# Título\n\nCuerpo.\n"
                       "kimun/app.clj" (str "(ns app)\n\n"
                                            "(relation tagged \"A lleva la etiqueta B.\")\n\n"
                                            "(tagged (at \"docs/n.md\" [\"Título\"]) Topic)\n")})
        {:keys [data]} (d/anchors [] {} (ctx dir))]
    (is (= 1 (count (:anchors data))))
    (is (= :resolved (:status (first (:anchors data)))))
    (is (= nil (:since data)) "no --since and no pointer: resolved only")
    (is (= :cli/usage (err-of #(d/anchors [] {:since ""} (ctx dir)))))))

(deftest adding-and-removing-a-form-writes-the-file-only-when-it-holds
  (let [dir (project! {"kimun/app.clj" good})
        c (ctx dir)
        file (str (fs/path dir "kimun/app.clj"))]
    (testing "a new form is appended, signed, and reported"
      (let [{:keys [data]} (d/add-form! ["(tagged widget Alpha)"] {:to "kimun/app.clj" :by "tester"} c)]
        (is (true? (:added data)))
        (is (= "tester" (:by data)))
        (is (seq (:propositions data)))
        (is (str/includes? (slurp file) "(tagged widget Alpha)"))
        (is (str/includes? (slurp file) ":by \"tester\"") "the entry is signed (principle 6)")))
    (testing "adding the same form again adds nothing and says why"
      (let [{:keys [data]} (d/add-form! ["(tagged widget Alpha)"] {:to "kimun/app.clj" :by "tester"} c)]
        (is (false? (:added data)))
        (is (string? (:reason data)))))
    (testing "a form that does not evaluate is answered with its declare/* error and nothing is written"
      (let [before (slurp file)
            e (try (d/add-form! ["(tagged widget Beta)"] {:to "kimun/app.clj"} c) nil
                   (catch Exception e e))]
        (is (nil? e) "a well formed form does evaluate")
        (let [bad (try (d/add-form! ["(undeclared-rel widget x)"] {:to "kimun/app.clj"} c) nil
                       (catch Exception e (ex-data e)))]
          (is (str/starts-with? (str (:type bad)) ":declare/"))
          (is (not (str/includes? (slurp file) "undeclared-rel")) "nothing was written"))))
    (testing "remove takes that same form out again"
      (let [{:keys [data]} (d/remove-form! ["(tagged widget Alpha)"] {:to "kimun/app.clj"} c)]
        (is (true? (:removed data)))
        (is (not (str/includes? (slurp file) "Alpha"))))
      (let [{:keys [data]} (d/remove-form! ["(tagged widget Alpha)"] {:to "kimun/app.clj"} c)]
        (is (false? (:removed data)))
        (is (string? (:reason data)))))
    (testing "usage: no --to"
      (is (= :cli/usage (err-of #(d/add-form! ["(tagged widget X)"] {} c))))
      (is (= :cli/usage (err-of #(d/remove-form! ["(tagged widget X)"] {} c)))))))

(deftest a-statement-named-by-the-start-of-its-id-is-written-whole-or-refused
  (let [a (apply str "9010cb56fe26" (repeat 52 "a"))
        b (apply str "9010cb56ffff" (repeat 52 "b"))
        c (apply str "b2db2b871cde" (repeat 52 "c"))
        whole #(#'d/whole-refs % (constantly [a b c]))
        why #(try (whole %) nil (catch Exception e (:type (ex-data e))))]
    (testing "the start of the id of one statement is written whole, wherever the form names it"
      (is (= {:form (str "(dcterms/isReplacedBy prop:" c " prop:" a ")")
              :expanded [{:given "b2db2b87" :id c} {:given "9010cb56fe" :id a}]}
             (whole "(dcterms/isReplacedBy prop:b2db2b87 prop:9010cb56fe)"))))
    (testing "an id that is whole, a placeholder, a string and a comment are left as they are, and the statements are not even asked"
      (let [form (str "(owl/deprecated prop:" a " true) ; prop:9010cb56\n(rdfs/comment x \"see prop:b2db2b87\") (f prop:ID) (g xprop:9010cb56fe)")]
        (is (= {:form form :expanded []} (#'d/whole-refs form #(throw (ex-info "asked" {})))))))
    (testing "the start of several, of none, and one too short to name any are refused, each saying why"
      (is (= :proposition/ambiguous (why "(owl/deprecated prop:9010cb56 true)")))
      (is (= :proposition/names-none (why "(owl/deprecated prop:0123456789ab true)")))
      (is (= :proposition/short-id (why "(owl/deprecated prop:9010 true)"))))))
