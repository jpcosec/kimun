(ns kimun.lib.markdown.cst-ast-test
  "Markdown is read only with the tree-sitter pod (`kimun.lib.markdown.cst-ast`,
   decision 13 of 2026-12-01). The segmentation and AST goldens here are what
   the retired in-process block parser and its comparison
   with the pod used to prove: lossless segmentation, the profile's block
   rules, and the blocks the pod's CST is rebuilt into (setext headings, `1)`
   lists, link-reference definitions, lazy quote lines). Where tree-sitter
   pairs fences differently from the old parser, tree-sitter wins
   (`freeform-divergences-golden`)."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.base.test-util :refer [defspec]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [clojure.edn :as edn]
            [kimun.kernel.ports.default :as host]
            [kimun.kernel.ports.treesitter :as ts]
            [kimun.lib.markdown.ast :as ast]
            [kimun.lib.markdown.cst-ast :as cst-ast]))

(def ^:private h host/host)
(defn- kinds [s] (mapv :kind (:blocks (cst-ast/segment s))))
(defn- children [s] (:children (ast/parse h s)))
(defn- p [text] {:type :paragraph :attrs {:marks []} :text text})

(defspec lossless-for-any-string 120
  (prop/for-all [s (gen/one-of [gen/string
                                (gen/fmap str/join (gen/vector (gen/elements ["a\n" "\r\n" "\n" "\t" " " "- x\n" "```\n" "> q\n" "# h\n" "\n\n" "|t|\n" "<p>\n" "1) y\n" "---\n" "===\n" "[r]: /u\n"]) 0 12))])]
    (= s (cst-ast/text (cst-ast/segment s)))))

(deftest lossless-edge-cases
  (doseq [s ["" "\n" "\n\n" "a" "a\n" "a\r\nb\r\n" "a\r\nb" "\t\n \n" "```\nno close" "- a\n\n  b\n\nc"]]
    (is (= s (cst-ast/text (cst-ast/segment s))) (pr-str s))))

(deftest segmentation-rules
  (testing "block starts"
    (is (= [:blank] (kinds "   ")))
    (is (= [:code] (kinds "```\nx\n```")))
    (is (= [:code] (kinds "~~~py\nx\n~~~")))
    (is (= [:heading] (kinds "## t")))
    (is (= [:heading] (kinds "#")))
    (is (= [:thematic-break] (kinds "* * *")))
    (is (= [:thematic-break] (kinds "---")))
    (is (= [:quote] (kinds "> q")))
    (is (= [:list] (kinds "- a")))
    (is (= [:list] (kinds "12. a")))
    (is (= [:html] (kinds "<div>")))
    (is (= [:paragraph] (kinds "< 3")))
    (is (= [:table] (kinds "| a |")))
    (is (= [:paragraph] (kinds "plain"))))
  (testing "the pod pairs the fences: same char and enough length"
    (is (= [:code] (kinds "```\n~~~\nx\n```")))
    (is (= [:code :paragraph] (kinds "````\nx\n```\n````\ny")))
    (is (= [:code] (kinds "```\nx"))))
  (testing "quotes are cut by blank lines; paragraphs too"
    (is (= [:quote :blank :quote] (kinds "> a\n\n> b")))
    (is (= [:paragraph :blank :paragraph] (kinds "a\n\nb"))))
  (testing "lists: same marker continues, other marker family opens a new list, blank + indented continues, blank + other closes"
    (is (= [:list] (kinds "- a\n- b")))
    (is (= [:list :list] (kinds "- a\n* b")))
    (is (= [:list :list] (kinds "- a\n1. b")))
    (is (= [:list] (kinds "- a\n\n  b")))
    (is (= [:list :blank :paragraph] (kinds "- a\n\nb")))
    (is (= [:list] (kinds "- a\n  lazy? no, indented\nlazy yes")))
    (is (= [:list :heading] (kinds "- a\n# h"))))
  (testing "html and table run until a blank line"
    (is (= [:html :blank :paragraph] (kinds "<div>\nx\n\ny")))
    (is (= [:table] (kinds "| a |\n| - |\n"))))
  (testing "blocks carry their first line"
    (is (= [0 1 2] (mapv :start (:blocks (cst-ast/segment "# T\n\npara\n")))))))

(deftest cst-nodes-rebuilt-as-profile-blocks
  (testing "a setext heading: its paragraph, and a `---` underline as a thematic break"
    (is (= [(p "Título") {:type :thematic-break :attrs {}} (p "texto")]
           (children "Título\n---\n\ntexto\n"))))
  (testing "a `===` underline is one more line of the paragraph, lazy lines too"
    (is (= [(p "Título ===")] (children "Título\n===\n")))
    (is (= [(p "uno === dos")] (children "uno\n===\ndos\n"))))
  (testing "`1)` lists are paragraph text: the profile has no such lists"
    (is (= [(p "1) uno 2) dos") (p "3) tres")] (children "1) uno\n2) dos\n\n3) tres\n")))
    (is (= [(p "1) uno") {:type :list :attrs {:ordered false} :children [{:type :item :attrs {} :children [(p "a")]}]}]
           (children "1) uno\n   - a\n"))))
  (testing "consecutive link-reference definitions are one paragraph"
    (is (= [{:type :opaque :format "markdown/unparsed" :blob "[a]: http://a \"A\"\n[b]: http://b"}]
           (children "[a]: http://a \"A\"\n[b]: http://b\n"))))
  (testing "a quote ends at its last `>` line; the lazy line is a paragraph"
    (is (= [{:type :quote :attrs {} :children [(p "cita")]} (p "perezosa") {:type :quote :attrs {} :children [(p "otra")]}]
           (children "> cita\nperezosa\n> otra\n"))))
  (testing "the profile's per-line rules where CommonMark differs"
    (is (= [{:type :opaque :format "markdown/html" :blob "<!-- c -->\nsigue"}] (children "<!-- c -->\nsigue\n")))
    (is (= [(p "texto") {:type :opaque :format "markdown/html" :blob "<span>x</span> y"}] (children "texto\n<span>x</span> y\n")))
    (is (= [{:type :opaque :format "markdown/table" :blob "| solo | cabecera |"}] (children "| solo | cabecera |\n")))
    (is (= [(p "código párrafo ===")] (children "    código\npárrafo\n===\n")) "indented code is paragraph text")
    (is (= [3 ["c d"]] (let [[l] (children "8. a\n9. b\n10. c\n    d\n")]
                         [(count (:children l)) (mapv :text (:children (last (:children l))))]))
        "items align to the first marker's width")
    (is (= ["a perezosa" "b"] (mapv #(:text (first (:children %))) (:children (first (children "- a\nperezosa\n- b\n")))))))
  (testing "frontmatter is the pod's metadata block when the profile reads it as YAML"
    (is (= {:type :opaque :format "markdown/frontmatter" :blob "---\nid: x\n---"} (first (children "---\nid: x\n---\n# T\n"))))
    (is (= [:thematic-break :paragraph :thematic-break] (mapv :type (children "---\n\npara\n\n---\n")))))
  (testing "a fence inside a list item is read by the pod in the item"
    (is (= [(p "a") {:type :code :attrs {} :text "x"}]
           (:children (first (:children (first (children "- a\n\n  ```\n  x\n  ```\n- b\n"))))))))
  (testing "a tilde fence may carry backticks in its info string (CommonMark; the retired parser read a paragraph)"
    (is (= [{:type :code :attrs {:lang "`x`"} :text "code"}] (children "~~~ `x`\ncode\n~~~\n")))))

(deftest freeform-divergences-golden
  ;; This fixture collects where CommonMark and the SLDB-MD profile differ. Since
  ;; decision 13 (2026-12-01) its AST is the pod's reading, and it changed in one
  ;; place: "~~~ `not-fence`" opens a fence for tree-sitter (CommonMark allows
  ;; backticks in the info string of a tilde fence; the retired parser read a
  ;; paragraph), and nothing closes it, so everything after it is one code block.
  ;; The four blocks before it are the AST of before. The classes the fixture
  ;; reached after that line are pinned by `cst-nodes-rebuilt-as-profile-blocks`.
  (let [md (slurp "test/fixtures/markdown/freeform_divergences.md")
        a (ast/parse h md)
        [_ items _ python tilde] (:children a)]
    (is (= (edn/read-string (slurp "test/fixtures/markdown/freeform_divergences.ast.edn")) a))
    (is (= [:heading :list :list :code :code] (mapv :type (:children a))))
    (testing "item 10 keeps its fence: the list takes the line the pod read outside it (first marker's width)"
      (is (= {:type :code :attrs {:lang "clj"} :text "print(\"a\")"} (first (:children (nth (:children items) 2))))))
    (is (= {:type :code :attrs {:lang "python"} :text "```\n~~~\nprint(\"a\")"} python))
    (is (= {:lang "`not-fence`"} (:attrs tilde)))
    (is (str/starts-with? (:text tilde) "texto bajo tilde con backtick en info string\n\n> cita inicial"))
    (is (str/ends-with? (:text tilde) "párrafo adjunto a setext\n==="))))

(deftest without-the-pod-markdown-is-not-read
  (with-redefs [ts/available? (constantly false)]
    (let [e (try (ast/parse h "# T\n") nil (catch clojure.lang.ExceptionInfo e e))]
      (is (= :markdown/parser-unavailable (:type (ex-data e))))
      (is (re-find #"KIMUN_POD" (ex-message e)) "it says how to point at the pod"))
    (is (= :markdown/parser-unavailable
           (try (cst-ast/segment "x\n") nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))))
