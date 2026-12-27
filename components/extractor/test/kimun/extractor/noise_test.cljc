(ns kimun.extractor.noise-test
  "Structural noise (v1 `tests/api/test_structural_noise.py`), the pure rules:
   which headings and frontmatter keys a document carries that its model's
   template does not declare. The CLI refusals live in `kimun.face.cli.noise-test`."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.extractor.extract :as extract]
            [kimun.extractor.noise :as noise]))

(def note
  {:model/name "NoteDoc" :template "# ⸢rev•title⸥\n\n## Answer\n\n⸢rev•body⸥"
   :fields [{:name "title" :type :string :required true :description "title."} {:name "body" :type :string :required true :description "body."}]})

(def note-with-sections
  {:model/name "NoteWithSections"
   :template "# ⸢rev•title⸥\n\n## Answer\n\n⸢rev•body⸥\n\n## Entidades\n\n⸢optrev•entidades⸥\n\n## Medicion 1\n\n⸢optrev•medicion_1⸥"
   :fields [{:name "title" :type :string :required true :description "title."} {:name "body" :type :string :required true :description "body."}
            {:name "entidades" :type :string :default "" :description "entidades."} {:name "medicion_1" :type :string :default "" :description "medicion_1."}]})

(def clean "# Alpha\n\n## Answer\n\nJust prose, no headings inside the body.\n")
(def noisy "# Alpha\n\n## Answer\n\nBody text\n\n## Entidades\n\n- one\n\n## Medicion 1\n\n- two\n")

(deftest names-every-heading-the-template-does-not-declare
  ;; v1: test_track_refuses_a_document_whose_headings_the_model_does_not_declare (the detection half; the refusal is in kimun.face.cli.noise-test)
  (let [r (noise/structural-noise note noisy)]
    (is (noise/noisy? r))
    (is (= ["## Entidades" "## Medicion 1"] (mapv :raw (:headings r))))
    (is (= [{:text "Entidades" :level 2 :line 7} {:text "Medicion 1" :level 2 :line 11}]
           (mapv #(select-keys % [:text :level :line]) (:headings r))))
    (is (= [] (:frontmatter r)))
    (let [line (noise/describe r)]
      (is (not (re-find #"\n" line)) "one line")
      (is (and (str/includes? line "## Entidades") (str/includes? line "## Medicion 1"))))))

(deftest a-document-that-fits-its-model-is-clean
  ;; v1: test_a_document_that_fits_its_model_still_tracks (the pure half)
  (let [r (noise/structural-noise note clean)]
    (is (= {:headings [] :frontmatter []} r))
    (is (not (noise/noisy? r)))))

(deftest a-child-model-declaring-the-sections-accepts-the-document
  ;; v1: test_a_child_model_declaring_the_sections_optrev_accepts_the_document
  (is (= {:headings [] :frontmatter []} (noise/structural-noise note-with-sections noisy)))
  (is (= {:headings [] :frontmatter []} (noise/structural-noise note-with-sections noisy {:related [note]}))
      "related descriptors are accepted; v1's child carries the whole template, so they decide nothing"))

(deftest a-section-the-template-does-not-declare-enters-no-field
  ;; v1 swallowed it into the last section; its parity is suspended (docs/v2/05, decision 54)
  (is (= {"title" "Alpha" "body" "Body text"} (extract/extract note noisy)) "last section, then a foreign one")
  (is (= "Body text" (get (extract/extract note-with-sections noisy) "body"))))

(deftest a-foreign-section-between-declared-ones-enters-no-field
  (let [doc "# Alpha\n\n## Answer\n\nBody text\n\n## Other\n\nforeign\n\n## Entidades\n\none\n"
        got (extract/extract note-with-sections doc)]
    (is (= "Body text" (get got "body")))
    (is (= "one" (get got "entidades")))))

(deftest a-section-keeps-its-subheadings-and-the-hashes-that-are-no-headings
  (let [body "Body\n\n### Sub\n\nmore\n\n```\n## fenced\n```\n\n- ## listed\n\n> ## quoted"]
    (is (= body (get (extract/extract note (str "# A\n\n## Answer\n\n" body "\n\n# Foreign\n\nx\n")) "body")))))

(deftest a-body-under-the-title-ends-by-the-level-of-the-title
  (let [d {:model/name "Flat" :template "# ⸢rev•title⸥\n\n⸢rev•body⸥"
           :fields (:fields note)}]
    (is (= "intro\n\n## Sub\n\nx" (get (extract/extract d "# A\n\nintro\n\n## Sub\n\nx\n\n# Foreign\n\ny\n") "body")))))

(deftest a-list-is-not-read-from-a-foreign-section
  (let [d {:model/name "Items" :template "# ⸢rev•title⸥\n\n## Items\n\n- ⸢optrev,list•items⸥"
           :fields [{:name "title" :type :string :required true :description "title."}
                    {:name "items" :type [:list :string] :default [] :description "items."}]}]
    (is (= [] (get (extract/extract d "# A\n\n## Items\n\n## Other\n\n- foreign\n") "items")))
    (is (= ["mine"] (get (extract/extract d "# A\n\n## Items\n\n### Sub\n\n- mine\n\n## Other\n\n- foreign\n") "items")))))

(deftest undeclared-frontmatter-key-is-named
  ;; v1: test_undeclared_frontmatter_key_is_refused (the detection half)
  (let [card {:model/name "CardDoc" :template "---\nid: ⸢rev•id⸥\ntitle: ⸢rev•title⸥\n---\n\n# ⸢rev•title⸥"
              :fields [{:name "id" :type :string :required true :description "id."} {:name "title" :type :string :required true :description "title."}]}
        clean "---\nid: c1\ntitle: Card\n---\n\n# Card"
        owner (str/replace-first clean "---\nid:" "---\nowner: jp\nid:")]
    (is (= [] (:frontmatter (noise/structural-noise card clean))))
    (let [r (noise/structural-noise card owner)]
      (is (= ["owner"] (:frontmatter r)))
      (is (noise/noisy? r))
      (is (str/includes? (noise/describe r) "owner")))
    (testing "a template without frontmatter declares no key; broken YAML is not noise"
      (is (= ["id"] (:frontmatter (noise/structural-noise note "---\nid: 1\n---\n# A\n\n## Answer\n\nx"))))
      (is (= [] (:frontmatter (noise/structural-noise card "---\nid: [unclosed\n---\n\n# Card")))))))

(deftest heading-scanning-follows-v1
  ;; v1: heading_scan.scan_headings / structural_noise.declared_headings (rules shared by every test above)
  (testing "a marker heading opens its whole level; a literal heading is exact on level and text"
    (is (= ["### Deep"] (mapv :raw (:headings (noise/structural-noise note "# Anything\n\n## Answer\n\n### Deep\n")))))
    (is (= ["## answer"] (mapv :raw (:headings (noise/structural-noise note "# T\n\n## answer\n"))))))
  (testing "a heading inside a code fence, a list or a quote is not a heading"
    (is (= [] (:headings (noise/structural-noise note "# T\n\n## Answer\n\n```\n## Fenced\n```\n\n- ## in a list\n\n> ## quoted\n")))))
  (testing "setext headings count, and an empty heading is skipped"
    (is (= ["## Setext"] (mapv :raw (:headings (noise/structural-noise note "# T\n\nSetext\n------\n\n##\n"))))))
  (testing "a clean result describes itself"
    (is (= "clean" (noise/describe {:headings [] :frontmatter []})))))
