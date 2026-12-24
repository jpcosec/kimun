(ns kimun.document-editor.core-test
  "Tests for structural authoring operations beyond flat block edits, edit
   propagation & correction proposals, reversible projection writeback, and
   append-only diagram/declaration amendments."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.amendment.interface.amend :as amend]
            [kimun.document-editor.core :as authoring]
            [kimun.declaration.interface :as declare]
            [kimun.doc-generator.interface.doc-generator :as generate]
            [kimun.amendment.interface.propagate :as propagate]
            [kimun.languages.interface.languages :as languages]
            [kimun.test-util.interface :as ktu]))

(deftest structural-block-operations-and-conflict-guard
  (let [root (str (ktu/temp-dir "kimun-struct-"))]
    (try
      (fs/create-dirs (fs/path root "docs"))
      (spit (str (fs/path root "docs" "note.md")) "# Title\n\nAlpha\n\nBeta line 1\nBeta line 2\n")
      (let [doc0 (authoring/decompose-document host/host root (db/empty-db) [] [] "docs/note.md")
            blocks0 (:blocks doc0)]
        (testing "pure move, wrap, unwrap, extract preserve valid ordering"
          (let [moved (authoring/move-block blocks0 2 1)]
            (is (= ["Title" "paragraph #2" "paragraph #1"] (mapv :title moved)))
            (is (= [0 1 2] (mapv :index moved))))
          (let [wrapped (authoring/wrap-block blocks0 1 {:prefix "```txt" :suffix "```"})
                unwrapped (authoring/unwrap-block wrapped 1 {:prefix "```txt" :suffix "```" :strict? true})]
            (is (= "```txt\nAlpha\n```" (:content (nth wrapped 1))))
            (is (= "Alpha" (:content (nth unwrapped 1)))))
          (let [extracted (authoring/extract-block blocks0 2 {:split-at 1 :new-title "Beta Tail"})]
            (is (= 4 (count extracted)))
            (is (= "Beta line 1" (:content (nth extracted 2))))
            (is (= "Beta line 2" (:content (nth extracted 3))))
            (is (= "Beta Tail" (:title (nth extracted 3)))))))

      (testing "apply-structural-edit! saves cleanly with current hash and rejects stale hash"
        (let [doc1 (authoring/decompose-document host/host root (db/empty-db) [] [] "docs/note.md")
              res (authoring/apply-structural-edit!
                   host/host root (db/empty-db) [] []
                   "docs/note.md" :move {:from-idx 2 :to-idx 1 :expected-hash (:content-hash doc1)})]
          (is (= :move (:op res)))
          (is (= 3 (:block-count res)))
          (is (= "# Title\n\nBeta line 1\nBeta line 2\n\nAlpha\n"
                 (slurp (str (fs/path root "docs" "note.md")))))
          (let [err (try
                      (authoring/apply-structural-edit!
                       host/host root (db/empty-db) [] []
                       "docs/note.md" :wrap {:idx 0 :prefix "<!--" :suffix "-->"
                                             :expected-hash (:content-hash doc1)})
                      nil
                      (catch clojure.lang.ExceptionInfo ex (ex-data ex)))]
            (is (= :authoring/conflict (:type err))))))
      (finally
        (fs/delete-tree root)))))

(deftest propagation-plan-and-correction-proposals
  (let [decl "(ns p.spec)
(relation grounded \"Claim stands on anchor.\")
(relation informs \"A informs B.\")
(grounded ClaimA (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1}))
(informs ClaimA DownstreamNode)"
        res (first (declare/read-project host/host [{:file "kimun/spec.clj" :text decl}] {}))
        ps (:propositions res)
        before-files {"docs/spec.md" "# Spec\n\nImportant invariant.\n"}
        after-files {"docs/spec.md" "# Spec\n"}
        before-rows (declared-anchors/states host/host ps {:read-now before-files :languages languages/default})
        after-rows (declared-anchors/states host/host ps {:read-now after-files :languages languages/default})
        plan (propagate/propagation-plan ps before-rows after-rows "docs/spec.md")]
    (is (= "docs/spec.md" (:edited-path plan)))
    (is (= 1 (count (:degraded-anchors plan))))
    (is (= ["ClaimA"] (:affected-nodes plan)))
    (is (= [{:from "ClaimA" :state :loose :reaches ["DownstreamNode"]}]
           (:consequences plan)))
    (is (= 1 (count (:proposals plan))))
    (let [prop (first (:proposals plan))
          form (propagate/correction-form prop)]
      (is (= :correction-proposal (:kind prop)))
      (is (= :proposed (:status prop)))
      (testing "the proposal is a W3C Web Annotation (decision 31 rewritten, 2026-12-15)"
        (is (= "vocab.oa/Annotation" (:rdf/type prop)))
        (is (= "vocab.oa/editing" (:oa/motivatedBy prop)))
        (is (= (:anchor prop) (:oa/hasTarget prop)))
        (is (str/includes? form "vocab.oa/editing")))
      (is (= :resolved (:before prop)))
      (is (= :missing (:after prop)))
      (is (str/includes? form ":correction/proposal true"))
      (is (str/includes? form "(correction prop:")))))

(deftest reversibility-and-writeback-roundtrip
  (let [root (str (ktu/temp-dir "kimun-rev-"))]
    (try
      (fs/create-dirs (fs/path root "docs"))
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "docs" "source.md")) "# Overview\n\nOriginal paragraph.\n\nSecond paragraph.\n")
      (let [decl "(ns p.rev)
(generated \"docs/compiled.md\"
  (fn [ask]
    [{:id \"b0\"
      :text ((:text ask) (at \"docs/source.md\" [\"Overview\"] {:type :paragraph :n 1}))
      :anchor (at \"docs/source.md\" [\"Overview\"] {:type :paragraph :n 1})}
     {:id \"b1\"
      :text ((:text ask) (at \"docs/source.md\" [\"Overview\"] {:type :paragraph :n 2}))
      :anchor (at \"docs/source.md\" [\"Overview\"] {:type :paragraph :n 2})}]))"
            res (declare/read-project host/host [{:file "kimun/rev.clj" :text decl}] {})
            recipes (declare/recipes res)
            read-now #(let [p (fs/path root %)] (when (fs/regular-file? p) (slurp (str p))))
            [prev] (generate/preview host/host recipes {:propositions [] :paths ["docs/source.md"] :read-now read-now})
            rev (generate/reversibility prev)]
        (is (true? (:reversible? rev)) (pr-str rev))
        (is (= 2 (:block-count rev)))
        (let [plan (generate/writeback-plan read-now prev
                                            [{:id "b0" :text "Edited first paragraph."}
                                             {:id "b1" :text "Second paragraph."}])]
          (is (true? (:ok? plan)) (pr-str plan))
          (is (= 1 (count (:edits plan))))
          (is (= 1 (:unchanged plan)))
          (let [applied (authoring/apply-writeback! root plan {})]
            (is (true? (:ok? applied)))
            (is (= "# Overview\n\nEdited first paragraph.\n\nSecond paragraph.\n"
                   (slurp (str (fs/path root "docs" "source.md")))))))

        (testing "shared-origin or originless edits are marked uninvertible cleanly"
          (let [bad-prev {:blocks [{:id "x0" :text "no origin" :origin nil}
                                   {:id "x1" :text "shared A" :origin {:path "docs/source.md" :kind :paragraph :status :resolved :lines [2 3] :ref "at:shared"}}
                                   {:id "x2" :text "shared B" :origin {:path "docs/source.md" :kind :paragraph :status :resolved :lines [2 3] :ref "at:shared"}}]
                          :projection {:lost {:blocks-without-origin 1}}}]
            (is (false? (:reversible? (generate/reversibility bad-prev))))
            (let [bad-plan (generate/writeback-plan read-now bad-prev
                                                    [{:id "x0" :text "mutated"}
                                                     {:id "x1" :text "mutated shared"}])]
              (is (false? (:ok? bad-plan)))
              (is (= [:unresolved-origin :shared-origin]
                     (mapv :reason (:uninvertible bad-plan))))))))
      (finally
        (fs/delete-tree root)))))

(deftest append-only-diagram-amendments
  (let [p {:id "abc123"
           :r "desk.arch/depends-on"
           :a {:term "ServiceA"}
           :b {:term "ServiceB"}
           :at {:file "kimun/arch.clj" :line 12}}]
    (testing "there is no retraction form: a proposition is taken out with `declare remove`"
      (is (nil? (resolve 'kimun.amendment.amend/retract-form))))
    (testing "redirect, retype, and rename emit :replaces forms without deleting old ones"
      (let [rd (amend/redirect-form p {:b {:term "ServiceC"}} "redirected edge")
            rt (amend/retype-form p "desk.arch/calls" "edge relabeled")
            rn (amend/rename-form p {:from "ServiceA" :to-node {:term "Gateway"}} "renamed node")]
        (is (= "abc123" (:replaces rd)))
        (is (= "(depends-on ServiceA ServiceC)" (:form rd)))
        (is (= "(calls ServiceA ServiceB)" (:form rt)))
        (is (= "abc123" (:replaces rn)))
        (is (= "(depends-on Gateway ServiceB)" (:form rn)))))
    (testing "blank reason is rejected"
      (is (= :amend/no-reason
             (try (amend/retype-form p "desk.arch/calls" "   ") nil
                  (catch clojure.lang.ExceptionInfo ex (:type (ex-data ex)))))))))
