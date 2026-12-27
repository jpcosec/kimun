(ns wiki.docs-test
  "`wiki/docs` over an invented bakery: what a page says is read as observed on its file, what is declared
   about it stays in `kimun/`, a disagreement shows both, editing a field touches only its lines and a page
   can be written from the graph."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def root "kimun/packages/wiki/docs")

(def declarations
  "What the project declares: which files are of which class, and what no page says."
  "(ns b {:by \"ana\"}
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.skos :as skos] [vocab.dcterms :as dcterms]
            [wiki.core :as wiki]))

(isa (files \"decisions/*.md\") wiki/Decision)
(isa (files \"rules/*.md\") wiki/Rule)
(isa (files \"questions/*.md\") wiki/Question)
(isa (files \"guides/*.md\") wiki/Guide)

(rdf/type b/baking wiki/Context)
(wiki/uses (at \"decisions/starter.md\") b/starter)
(rdfs/comment (at \"decisions/yeast.md\") \"the starter is cheaper\")
(wiki/verifiedBy (at \"rules/weigh.md\") (at \"scale_test.py\" {:symbol \"test_weights\"}))
")

(def starter-page
  "A decision that says every field, with a quoted value, another key and prose of its own."
  "---
id: b/starter-decision
status: current
context: b/baking
decided_by: b/nora
date: 2026-01-05
source: \"meeting notes\"
reviewer: someone else
---

# Keep a starter

We keep one.

## Cost

Flour.
")

(def pages
  "path -> text of the pages of the bakery."
  {"decisions/starter.md" starter-page
   "decisions/yeast.md" "---
id: b/yeast-decision
status: replaced
context: b/baking
replaced_by: b/starter-decision
decided_by: b/nora
date: 2025-12-01
source: order book
---

# Buy yeast
"
   "rules/weigh.md" "---
id: b/weigh
status: current
context: b/baking
enforced_by: test
---

# Weigh, do not measure by volume
"
   "questions/flour.md" "---
id: b/flour
status: closed
context: b/baking
decider: b/nora
closed_by: b/starter-decision
---

# Which flour?
"
   "guides/first.md" "---
id: b/first-loaf
status: proposed
context: b/baking
---

# First loaf
"
   "scale_test.py" "def test_weights():\n    assert 500 + 350 == 850\n"})

(defn- put [dir rel content]
  (let [f (fs/path dir rel)]
    (fs/create-dirs (fs/parent f))
    (spit (str f) content)))

(defn- page [dir rel]
  (slurp (str (fs/path dir rel))))

(defn- project
  "A committed project that pins both packages, declares `extra` after the bakery's declarations and has
   the pages of `files`."
  ([] (project "" {}))
  ([extra files]
   (let [dir (str (ktu/temp-dir "kimun-wiki-docs-"))]
     (put dir "kimun.lock.edn"
          (pr-str [{:id 'wiki/core :path (str (fs/absolutize "kimun/packages/wiki/core"))}
                   {:id 'wiki/docs :path (str (fs/absolutize root))}]))
     (put dir "kimun/bakery.clj" (str declarations extra))
     (doseq [[rel text] (merge pages files)]
       (put dir rel text))
     (doseq [args [["init" "-q"] ["add" "-A"] ["-c" "user.name=t" "-c" "user.email=t@t" "commit" "-qm" "bakery"]]]
       (apply process/shell {:dir dir :out :string :err :string} "git" args))
     dir)))

(defn- run [dir & args]
  (:envelope (main/run (vec args) {"USER" "tester"} dir)))

(defn- ask
  "The value of `expr` evaluated read-only in the project at `dir`."
  [dir expr]
  (let [res (run dir "eval" "--read-only" "--memory" "--" expr)]
    (is (true? (:ok res)) (pr-str res))
    (get-in res [:data :value])))

(defn- rows [dir view]
  (set (ask dir (str "(:rows (view-data \"" view "\"))"))))

(defn- said
  "[how object] of what is said with relation `r` of the file `rel`."
  [dir r rel]
  (set (map (juxt :how :b)
            (ask dir (str "(vec (filter #(= " (pr-str rel) " (get-in % [:a :anchor :path])) (q {:r " (pr-str r) "})))")))))

(defn- violations
  "[focus code] of everything SHACL says of the project."
  [dir]
  (set (ask dir "(mapv (juxt :focus #(re-find #\"^W\\d+\" (str (:message %)))) (:results (validate-shapes)))")))

(defn- changed-lines
  "[old new] of the lines that differ between two texts of the same number of lines."
  [before after]
  (let [a (str/split before #"\n" -1) b (str/split after #"\n" -1)]
    (is (= (count a) (count b)))
    (vec (remove (fn [[x y]] (= x y)) (map vector a b)))))

(deftest the-manifest-says-the-entry-it-has
  (let [manifest (edn/read-string (slurp (str (fs/path root "pkg.edn"))))]
    (is (= (:sha256 manifest)
           (host/sha256-hex (.getBytes ^String (slurp (str (fs/path root (:entry manifest)))) "UTF-8"))))))

(deftest a-page-is-read-as-observed-and-what-is-declared-stays-declared
  (let [dir (project)]
    (testing "a wiki that says everything breaks no shape and owes nothing"
      (is (= #{} (violations dir)))
      (is (= #{} (rows dir "wiki-missing")))
      (is (= #{} (rows dir "wiki-docs-clash"))))
    (testing "what the page says is observed on its file, states and enforcement as concepts"
      (is (= #{[:observed {:term "wiki.core/current"}]} (said dir "wiki.core/status" "decisions/starter.md")))
      (is (= #{[:observed {:term "wiki.core/test"}]} (said dir "wiki.core/enforcedBy" "rules/weigh.md")))
      (is (= #{[:observed "Keep a starter"]} (said dir "vocab.dcterms/title" "decisions/starter.md"))))
    (testing "the id names the thing and the path says where it is"
      (is (= #{[:observed {:term "b/starter-decision"}]}
             (said dir "vocab.prov/specializationOf" "decisions/starter.md"))))
    (testing "a page cites another by its id"
      (is (= #{[:observed {:anchor {:path "decisions/starter.md" :locator []}}]}
             (said dir "wiki.core/closedBy" "questions/flour.md"))))
    (testing "what is declared about a page keeps its own origin and is not copied to it"
      (is (= #{[:declared {:term "b/starter"}]} (said dir "wiki.core/uses" "decisions/starter.md")))
      (is (= starter-page (page dir "decisions/starter.md"))))))

(deftest writing-touches-only-what-changes
  (let [dir (project)
        set-field (fn [field value] (run dir "fields" "set" "decisions/starter.md" field value))]
    (testing "writing the value a page already has leaves it byte for byte"
      (doseq [[field value] [["id" "b/starter-decision"] ["status" "current"] ["date" "2026-01-05"]
                             ["source" "meeting notes"] ["title" "Keep a starter"]]]
        (let [res (set-field field value)]
          (is (true? (:ok res)) (pr-str res))
          (is (false? (get-in res [:data :written])) field)))
      (is (= starter-page (page dir "decisions/starter.md"))))
    (testing "one field changes one line, and what is declared stays"
      (is (true? (:ok (set-field "status" "proposed"))))
      (is (= [["status: current" "status: proposed"]]
             (changed-lines starter-page (page dir "decisions/starter.md"))))
      (let [before (page dir "decisions/starter.md")]
        (is (true? (:ok (set-field "title" "Keep two starters"))))
        (is (= [["# Keep a starter" "# Keep two starters"]]
               (changed-lines before (page dir "decisions/starter.md")))))
      (is (= #{[:declared {:term "b/starter"}]} (said dir "wiki.core/uses" "decisions/starter.md"))))
    (testing "a status that is no concept of the class is not written"
      (let [before (page dir "decisions/starter.md")
            res (set-field "status" "open")]
        (is (= "projection/bad-value" (get-in res [:error :type])) (pr-str res))
        (is (= before (page dir "decisions/starter.md")))))))

(deftest a-page-and-a-declaration-that-disagree-both-stay
  (let [dir (project (str "(dcterms/date b/starter-decision \"2026-02-02\")\n"
                          "(dcterms/title (at \"decisions/starter.md\") \"Keep the mother\")\n"
                          ;; said the same, or cited by id where the page's citation was resolved: no clash
                          "(dcterms/date b/yeast-decision \"2025-12-01\")\n"
                          "(wiki/closedBy b/flour b/starter-decision)\n")
                     {})]
    (is (= #{["anchor:decisions/starter.md" "vocab.dcterms/date" "lit:\"2026-01-05\"" "lit:\"2026-02-02\"" "kimun/bakery.clj"]
             ["anchor:decisions/starter.md" "vocab.dcterms/title" "lit:\"Keep a starter\"" "lit:\"Keep the mother\""
              "kimun/bakery.clj"]}
           (rows dir "wiki-docs-clash")))
    (is (= #{[:observed "Keep a starter"] [:declared "Keep the mother"]}
           (said dir "vocab.dcterms/title" "decisions/starter.md")))
    (testing "the shapes of wiki/core claim the double value on the page too"
      (is (contains? (violations dir) ["at:decisions/starter.md" "W3"])))))

(deftest a-citation-of-no-page-is-told
  (let [dir (project "" {"decisions/oats.md" "---\nid: b/oats\nstatus: replaced\ncontext: b/baking\nreplaced_by: b/nowhere\n---\n\n# Oats\n"})]
    (is (= #{["anchor:decisions/oats.md" "vocab.dcterms/isReplacedBy" "lit:\"b/nowhere\""]}
           (rows dir "wiki-docs-dangling")))))

(deftest a-page-without-a-required-field-enters-and-owes-it
  (let [dir (project "" {"decisions/salt.md" "---\nid: b/salt\nstatus: current\ncontext: b/baking\n---\n\n# Salt late\n"})]
    (is (= #{[:observed "Salt late"]} (said dir "vocab.dcterms/title" "decisions/salt.md")))
    (is (= #{["anchor:decisions/salt.md" "vocab.dcterms/date"]
             ["anchor:decisions/salt.md" "vocab.dcterms/source"]
             ["anchor:decisions/salt.md" "vocab.prov/wasAttributedTo"]}
           (rows dir "wiki-missing")))
    (testing "the shapes judge the page and not the pattern that gives it its class"
      (is (= #{"at:decisions/salt.md"} (set (map first (violations dir))))))))

(deftest a-pattern-of-rdf-type-is-no-page-either
  (let [dir (project "(rdf/type (files \"claims/*.md\") wiki/Claim)\n"
                     {"claims/bare.md" "a claim nothing reads\n"})]
    (is (= #{} (rows dir "wiki-missing")))
    (is (= #{} (rows dir "wiki-unsupported")))
    (testing "a file no projection reads is judged all the same"
      (is (= #{"at:claims/bare.md"} (set (map first (violations dir))))))))

(deftest a-project-with-an-isa-of-its-own-keeps-it
  (let [dir (project "" {"kimun/bakery.clj" (str/replace declarations "(isa (files \"decisions" "(relation isa \"Binds files to a page class.\" {:kind :object})\n(isa (files \"decisions")})]
    (is (= #{} (violations dir)))
    (is (= #{} (rows dir "wiki-missing")))))

(deftest a-page-out-of-template-is-anchored-without-touching-it
  (let [text "Old notes about the oven, no heading, no frontmatter.\n"
        dir (project (str "(rdf/type (at \"decisions/oven.md\") wiki/Decision)\n"
                          "(dcterms/title (at \"decisions/oven.md\") \"The oven\")\n")
                     {"decisions/oven.md" text})]
    (is (= #{[:declared "The oven"]} (said dir "vocab.dcterms/title" "decisions/oven.md")))
    (is (= (set (for [field ["wiki.core/status" "wiki.core/context" "vocab.dcterms/date" "vocab.dcterms/source"
                             "vocab.prov/wasAttributedTo"]]
                  ["anchor:decisions/oven.md" field]))
           (rows dir "wiki-missing")))
    (testing "that the projection read nothing of it is said"
      (is (= #{[":projection/unreadable" "decisions/oven.md"]}
             (set (map (juxt (comp str :code) :path) (ask dir "(:findings (projection-report))"))))))
    (is (= text (page dir "decisions/oven.md")))))

(deftest a-declaration-that-loses-its-page-is-seen
  (let [dir (project)]
    (fs/move (fs/path dir "decisions/starter.md") (fs/path dir "decisions/mother.md"))
    (let [res (run dir "declare" "anchors")
          lost (for [a (get-in res [:data :anchors])
                     :when (= "decisions/starter.md" (get-in a [:anchor :path]))]
                 (name (:status a)))]
      (is (true? (:ok res)) (pr-str res))
      (is (= #{"file-missing"} (set lost)) (pr-str res)))
    (is (= #{[:declared {:term "b/starter"}]} (said dir "wiki.core/uses" "decisions/starter.md")))))

(deftest a-page-is-written-from-the-graph
  (let [dir (project (str "(dcterms/title b/rye \"Try rye\")\n"
                          "(wiki/status b/rye wiki/proposed)\n"
                          "(wiki/context b/rye b/baking)\n")
                     {})
        res (run dir "eval" "--memory" "--"
                 "(let [of (fn [r] (let [b (:b (first (q {:a {:term \"b/rye\"} :r r})))] (get b :term b)))]
                    (write-projection! \"guides/rye.md\"
                      {\"id\" \"b/rye\" \"title\" (of \"vocab.dcterms/title\")
                       \"status\" (of \"wiki.core/status\") \"context\" (of \"wiki.core/context\")}
                      {:reason \"from the graph\"}))")]
    (is (true? (:ok res)) (pr-str res))
    (is (= "---\nid: b/rye\nstatus: proposed\ncontext: b/baking\n---\n\n# Try rye\n" (page dir "guides/rye.md")))
    (testing "read back, the page says what the graph declares"
      (is (= #{[:observed {:term "wiki.core/proposed"}]} (said dir "wiki.core/status" "guides/rye.md")))
      (is (= #{} (rows dir "wiki-docs-clash"))))))
