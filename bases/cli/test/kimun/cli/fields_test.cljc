(ns kimun.cli.fields-test
  "Tests for projection-backed `kimun fields` (`get`/`set` and v1 aliases
   `show`/`update`) and direct commands (`extract`, `render`, `validate`)
   over `(def-projection ...)` without a legacy store."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv] (:envelope (main/run argv env cwd)))
(defn- file [p & parts] (str (apply fs/path p parts)))

(def ^:private roadmap-decl
  "(ns app.models
  \"Roadmap projection fixture.\"
  {:iri \"urn:kimun:test:app:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})
(relation status \"Status.\" {:kind :datatype})
(relation tasks \"Tasks.\" {:kind :datatype})

(rdf/type app.models/Roadmap rdfs/Class)

(sh/NodeShape app.models/RoadmapShape
  {sh/targetClass app.models/Roadmap
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern \"\\\\S\"}
                {sh/path app.models/status sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path app.models/tasks sh/datatype xsd/string}]})

(def-projection RoadmapDoc
  \"Roadmap doc projection.\"
  {:class app.models/Roadmap
   :shape app.models/RoadmapShape
   :template \"---\\nstatus: ⸢rev•status⸥\\ntasks: ⸢optrev,list•tasks⸥\\n---\\n\\n# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}
            app.models/status {:key \"status\" :placement :frontmatter}
            app.models/tasks {:key \"tasks\" :placement :frontmatter}}})

(isa (files \"docs/*.md\") app.models/Roadmap)
")

(defn- project []
  (let [p (str (ktu/temp-dir "kimun-fields-proj-"))]
    (fs/create-dirs (file p "kimun"))
    (fs/create-dirs (file p "docs"))
    (spit (file p "kimun" "models.clj") roadmap-decl)
    (spit (file p "docs" "roadmap.md")
          "---\nstatus: draft\ntasks:\n  - Write docs\n  - Ship CLI\n---\n\n# Roadmap\n")
    p))

(deftest fields-get-and-set-over-projection
  (let [p (project)]
    (testing "fields get reads string and list fields via RoadmapDoc projection"
      (let [r1 (run p "fields" "get" "docs/roadmap.md" "status")
            r2 (run p "fields" "show" "docs/docs/roadmap.md/title")
            r3 (run p "fields" "get" "docs/roadmap.md" "tasks")]
        (is (true? (:ok r1)) (pr-str r1))
        (is (= "draft" (get-in r1 [:data :value])))
        (is (= "RoadmapDoc" (get-in r1 [:data :projection])))
        (is (= "Roadmap" (get-in r2 [:data :value])))
        (is (= ["Write docs" "Ship CLI"] (get-in r3 [:data :value])))))
    (testing "fields set validates SHACL and rewrites document atomically"
      (let [u (run p "fields" "set" "docs/roadmap.md" "status" "\"accepted\"")]
        (is (true? (:ok u)) (pr-str u))
        (is (= "accepted" (get-in (run p "fields" "get" "docs/roadmap.md" "status") [:data :value])))
        (is (str/includes? (slurp (file p "docs" "roadmap.md")) "status: accepted"))))
    (testing "fields update alias updates list field"
      (let [u (run p "fields" "update" "docs/roadmap.md" "tasks" "[\"Alpha\", \"Beta\"]")]
        (is (true? (:ok u)) (pr-str u))
        (is (= ["Alpha" "Beta"] (get-in (run p "fields" "get" "docs/roadmap.md" "tasks") [:data :value])))))
    (testing "errors: missing field (exit 1), unknown doc (exit 1), empty required title triggers SHACL violation (exit 3)"
      (let [m1 (run p "fields" "get" "docs/roadmap.md" "nope")
            m2 (run p "fields" "get" "docs/missing.md" "status")
            bad (run p "fields" "set" "docs/roadmap.md" "title" "\"\"")]
        (is (= 1 (:exit m1)))
        (is (= "fields/missing" (get-in m1 [:error :type])))
        (is (= 1 (:exit m2)))
        (is (= "docs/missing" (get-in m2 [:error :type])))
        (is (= 3 (:exit bad)) (pr-str bad))))))

(deftest direct-commands-resolve-def-projection-names
  (let [p (project)]
    (testing "extract / validate work by def-projection name"
      (let [e (run p "extract" "RoadmapDoc" "--input" "docs/roadmap.md")
            v (run p "validate" "RoadmapDoc" "--input" "docs/roadmap.md")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "Roadmap" (get-in e [:data :payload "title"])))
        (is (true? (:ok v)) (pr-str v))))
    (testing "render works with def-projection name and JSON payload"
      (spit (file p "data.json") (json/generate-string {:title "Next" :status "open" :tasks ["One"]}))
      (let [r (run p "render" "RoadmapDoc" "--data" "data.json")]
        (is (true? (:ok r)) (pr-str r))
        (is (str/includes? (:data r) "status: open"))
        (is (str/includes? (:data r) "- One"))))
    (testing "unknown model name fails cleanly with :cli/unknown-model (exit 1)"
      (let [u (run p "extract" "GhostDoc" "--input" "docs/roadmap.md")]
        (is (false? (:ok u)))
        (is (= 1 (:exit u)))
        (is (= "cli/unknown-model" (get-in u [:error :type])))))))
