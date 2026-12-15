(ns kimun.lib.declare.frontmatter-test
  "Frontmatter as an opaque extension of the profile (docs/v2/07 §5) and pipe
   tables as opaques with exact bytes: invariants 8 and 9 hold."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.markdown.interface.ast :as ast]
            [kimun.markdown.interface.cst-ast :as cst-ast]
            [kimun.markdown.interface.render :as render]
            [kimun.lib.declare.reading :as reading]))

(def h host/host)
(def fm "---\nid: t1\ntags:\n- a\n- b\n---")
(def table "| a | b |\n| --- | --- |\n| 1 | x\\|y |")

(deftest frontmatter-is-one-opaque-block
  (let [s (str fm "\n\n# T\n\npara\n") a (ast/parse h s)]
    (is (= {:type :opaque :format "markdown/frontmatter" :blob fm} (first (:children a))))
    (is (= :heading (:type (second (:children a)))))
    (is (= s (cst-ast/text (cst-ast/segment s))) "invariant 8: the CST concatenates to the text")
    (is (= a (ast/parse h (render/render h a))) "invariant 9: parse(render(A)) == A")
    (is (= s (render/render h a)))))

(deftest frontmatter-only-and-non-frontmatter
  (testing "a document that is only frontmatter"
    (doseq [s [fm (str fm "\n")]]
      (is (= s (cst-ast/text (cst-ast/segment s))))
      (is (= [{:type :opaque :format "markdown/frontmatter" :blob fm}] (:children (ast/parse h s))))))
  (testing "a leading thematic break is not frontmatter"
    (let [a (ast/parse h "---\n\npara\n\n---\n")]
      (is (= [:thematic-break :paragraph :thematic-break] (mapv :type (:children a))))
      (is (= a (ast/parse h (render/render h a))))))
  (testing "an unclosed fence is not frontmatter"
    (is (not= :opaque (:type (first (:children (ast/parse h "---\nid: x\n"))))))))

(deftest tables-are-opaque-with-exact-bytes
  (let [s (str "# T\n\n" table "\n") a (ast/parse h s)]
    (is (= {:type :opaque :format "markdown/table" :blob table} (second (:children a))))
    (is (= a (ast/parse h (render/render h a))))))

(def multiline-fm
  (str "---\n"
       "id: task-real\n"
       "summary: |\n"
       "  First paragraph.\n"
       "\n"
       "  # Heading inside block scalar\n"
       "\n"
       "  Second paragraph.\n"
       "\n"
       "# section comment\n"
       "status: active\n"
       "tags:\n"
       "- workspace:desk\n"
       "---"))

(deftest deskops-multiline-frontmatter-with-blank-lines-roundtrips-and-reads
  (let [s (str multiline-fm "\n\n# Task\n\nBody.\n")
        c (cst-ast/segment s)
        a (ast/parse h s)
        doc (reading/doc-of "desk/tasks/task-real.md" s)]
    (is (= :frontmatter (:kind (first (:blocks c)))))
    (is (= s (cst-ast/text c)) "invariant 8: CST round-trips byte-for-byte")
    (is (= {:type :opaque :format "markdown/frontmatter" :blob multiline-fm}
           (first (:children a))))
    (is (= a (ast/parse h (render/render h a))) "invariant 9: AST round-trips")
    (is (= s (render/render h a)))
    (is (= "task-real" (get-in doc [:front "id"])))
    (is (= "active" (get-in doc [:front "status"])))
    (is (= ["workspace:desk"] (get-in doc [:front "tags"])))
    (is (str/includes? (get-in doc [:front "summary"]) "First paragraph."))
    (is (str/includes? (get-in doc [:front "summary"]) "Second paragraph."))
    (is (= [{:title "Task" :level 1 :path ["Task"] :text "Body."}] (:sections doc))))
  (testing "non-YAML content with blank lines and unindented headings is not frontmatter"
    (doseq [non-fm ["---\n\npara\n\n---\n"
                    "---\n# Heading\n\npara\n---\n"
                    "---\nid: 1\n\n# Real Heading\n\npara\n---\n"
                    "---\nid: 1\n\n## Subheading\n---\n"]]
      (let [a (ast/parse h non-fm)]
        (is (= :thematic-break (:type (first (:children a)))) (pr-str non-fm))
        (is (nil? (:front (reading/doc-of "doc.md" non-fm))) (pr-str non-fm))))))
