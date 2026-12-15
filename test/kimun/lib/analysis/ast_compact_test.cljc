(ns kimun.lib.analysis.ast-compact-test
  "Tests for `kimun.lib.analysis.ast-compact`: AST body pruning, homogeneous run
   compaction, structural signature inference, and corpus clustering."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.lib.analysis.ast-compact :as compact]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.base.interface.canon :as canon]))

(def h host/host)

(def noisy-markdown
  (str "---\n"
       "id: task-1\n"
       "status: active\n"
       "tags:\n"
       "- a\n"
       "---\n\n"
       "# Goal\n\n"
       "Paragraph one.\n\n"
       "Paragraph two.\n\n"
       "Paragraph three.\n\n"
       "Paragraph four.\n\n"
       "## Details\n\n"
       "```clojure\n(+ 1 2)\n```\n\n"
       "```clojure\n(+ 3 4)\n```\n\n"
       "```clojure\n(+ 5 6)\n```\n\n"
       "Lone paragraph.\n"))

(deftest compact-ast-prunes-bodies-and-collapses-homogeneous-runs
  (let [res (compact/compact-ast h "docs/task-1.md" noisy-markdown)
        nodes (:nodes res)]
    (is (= "docs/task-1.md" (:path res)))
    (is (= 11 (:original-blocks res)))
    (is (= 6 (:compacted-nodes res)))
    (is (= (double (/ 6 11)) (:ratio res)))
    (testing "frontmatter and headings are preserved with metadata and never carry raw body lines"
      (is (= :frontmatter (:kind (first nodes))))
      (is (= ["id" "status" "tags"] (:frontmatter-keys (first nodes))))
      (is (nil? (:lines-raw (first nodes))))
      (is (= {:kind :heading :level 1 :title "Goal"}
             (select-keys (second nodes) [:kind :level :title])))
      (is (= {:kind :heading :level 2 :title "Details"}
             (select-keys (nth nodes 3) [:kind :level :title]))))
    (testing "consecutive runs >= 3 collapse with start-end lines and member hashes"
      (let [para-run (nth nodes 2)
            code-run (nth nodes 4)]
        (is (= :compacted-run (:kind para-run)))
        (is (= :paragraph (:block-kind para-run)))
        (is (= 4 (:count para-run)))
        (is (= [9 16] (:lines para-run)))
        (is (= 4 (count (:hashes para-run))))
        (is (= (canon/digest h "Paragraph one.") (first (:hashes para-run))))
        (is (= :compacted-run (:kind code-run)))
        (is (= :code (:block-kind code-run)))
        (is (= 3 (:count code-run)))
        (is (= 3 (count (:hashes code-run))))))
    (testing "lone trailing paragraph is not collapsed under default min-run 3"
      (is (= :paragraph (:kind (nth nodes 5))))
      (is (= (canon/digest h "Lone paragraph.") (:hash (nth nodes 5))))))
  ;; Verify custom min-run and preserve-headings? false
  (let [many-headings "# A\n\n# B\n\n# C\n"
        preserved (compact/compact-ast h "h.md" many-headings)
        collapsed (compact/compact-ast h "h.md" many-headings {:preserve-headings? false :min-run 2})]
    (is (= 3 (:compacted-nodes preserved)))
    (is (= [:heading :heading :heading] (mapv :kind (:nodes preserved))))
    (is (= 1 (:compacted-nodes collapsed)))
    (is (= :compacted-run (:kind (first (:nodes collapsed)))))
    (is (= :heading (:block-kind (first (:nodes collapsed)))))
    (is (= 3 (:count (first (:nodes collapsed)))))))

(deftest compact-ast-handles-lone-trailing-blocks-and-clojure-or-plain-text
  (let [doc (str "# Title\n\nP1\n\nP2\n\nP3\n\n## End\n\nTail\n")
        res (compact/compact-ast h "doc.md" doc)]
    (is (= [:heading :compacted-run :heading :paragraph] (mapv :kind (:nodes res))))
    (is (= 6 (:original-blocks res)))
    (is (= 4 (:compacted-nodes res))))
  (let [plain "line a\n\nline b\n\nline c\n"
        res (compact/compact-ast h "notes.txt" plain)]
    (is (= 3 (:original-blocks res)))
    (is (= 1 (:compacted-nodes res)))
    (is (= :compacted-run (:kind (first (:nodes res))))))
  (when (ts/available?)
    (let [clj "(ns demo)\n(defn a [] 1)\n(defn b [] 2)\n(defn c [] 3)\n(def x 10)\n"
          res (compact/compact-ast h "src/demo.clj" clj)]
      (is (= 5 (:original-blocks res)))
      (is (= [:ns :compacted-run :def] (mapv :kind (:nodes res))))
      (is (= :defn (get-in res [:nodes 1 :block-kind])))
      (is (= 3 (get-in res [:nodes 1 :count]))))))

(deftest infer-structure-and-cluster-structures
  (let [t1 "---\nid: t1\nstatus: open\n---\n# Task 1\n\n## Goal\n\nDo x.\n\n## Scope\n\nAll.\n"
        t2 "---\nid: t2\nstatus: closed\n---\n# Task 1\n\n## Goal\n\nDo y.\n\n## Scope\n\nNone.\n\nExtra.\n"
        n1 "---\nid: n1\n---\n# Note\n\nBody.\n"
        clj "(ns a)\n(def x 1)\n"
        s1 (compact/infer-structure h "tasks/t1.md" t1)
        s2 (compact/infer-structure h "tasks/t2.md" t2)
        sn (compact/infer-structure h "notes/n1.md" n1)
        sc (compact/infer-structure h "src/a.clj" clj)]
    (is (= :markdown (:format s1)))
    (is (= ["id" "status"] (:frontmatter-keys s1)))
    (is (= [{:level 1 :title "Task 1"} {:level 2 :title "Goal"} {:level 2 :title "Scope"}]
           (:heading-skeleton s1)))
    (is (= {:frontmatter 1 :heading 3 :paragraph 2} (:block-counts s1)))
    (is (= (:signature-hash s1) (:signature-hash s2))
        "extra body paragraph does not change structural signature")
    (is (not= (:signature-hash s1) (:signature-hash sn)))
    (is (= :clojure (:format sc)))
    (let [clusters-from-map (compact/cluster-structures h {"tasks/t2.md" t2
                                                           "tasks/t1.md" t1
                                                           "notes/n1.md" n1
                                                           "src/a.clj" clj})
          clusters-from-seq (compact/cluster-structures h [{:path "tasks/t1.md" :text t1}
                                                           {:path "tasks/t2.md" :text t2}
                                                           {:path "notes/n1.md" :text n1}
                                                           {:path "src/a.clj" :text clj}])]
      (is (= clusters-from-map clusters-from-seq))
      (is (= 3 (count clusters-from-map)))
      (is (= {:count 2 :paths ["tasks/t1.md" "tasks/t2.md"] :format :markdown}
             (select-keys (first clusters-from-map) [:count :paths :format])))
      (is (= [2 1 1] (mapv :count clusters-from-map))))))
