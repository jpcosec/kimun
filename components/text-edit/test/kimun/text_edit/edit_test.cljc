(ns kimun.text-edit.edit-test
  "K3: `edit-file!` — the pure engine (`kimun.text-edit.edit`, ported from legos
   fs-edit: exact, then trimmed/whitespace/indentation/typographic
   fallbacks, unique or :replace-all?, non-overlapping, span guard) and
   its SDK surface: required :expected-hash, atomicity over one snapshot,
   recording through the K1 funnel and revert."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.text-edit.edit :as edit]))

(defn- ap [orig edits & [opts]] (edit/apply-edits orig edits (or opts {})))

(defn- ap-err [orig edits & [opts]]
  (try (ap orig edits opts) nil
       (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))

(deftest exact-unique-and-multiple-edits-over-one-snapshot
  (is (= "a\nB\nc\n" (:text (ap "a\nb\nc\n" [{:old "b" :new "B"}]))))
  (is (= [:exact] (:matchers (ap "a\nb\nc\n" [{:old "b" :new "B"}]))))
  (testing "several edits match the original, not the intermediate text"
    (is (= "1\nb\n3\n" (:text (ap "a\nb\nc\n" [{:old "a" :new "1"} {:old "c" :new "3"}])))))
  (testing "CRLF is preserved"
    (is (= "a\r\nc\r\n" (:text (ap "a\r\nb\r\n" [{:old "b" :new "c"}]))))))

(deftest missing-ambiguous-and-overlap-name-the-edit
  (let [e (ap-err "a\n" [{:old "zzz" :new "y"}])]
    (is (= :edit/missing (:type e)))
    (is (= 0 (:edit e))))
  (let [e (ap-err "a\nb\n" [{:old "a" :new "1"} {:old "zzz" :new "y"}])]
    (is (= :edit/missing (:type e)))
    (is (= 1 (:edit e)) "the failing later edit is named"))
  (let [e (ap-err "x\nx\n" [{:old "x" :new "y"}])]
    (is (= :edit/ambiguous (:type e)))
    (is (= 2 (:occurrences e))))
  (let [e (ap-err "abcdef\n" [{:old "abc" :new "1"} {:old "cde" :new "2"}])]
    (is (= :edit/overlap (:type e)))
    (is (= [0 1] (:edits e)))))

(deftest replace-all-is-per-edit
  (is (= "y\ny\n" (:text (ap "x\nx\n" [{:old "x" :new "y" :replace-all? true}]))))
  (let [e (ap-err "x\nx\nz\nz\n" [{:old "x" :new "y" :replace-all? true} {:old "z" :new "w"}])]
    (is (= :edit/ambiguous (:type e)))
    (is (= 1 (:edit e)) "replace-all? does not leak to the next edit")))

(deftest each-fallback-matcher
  (testing "trimmed lines"
    (let [r (ap "a\n    foo(1)\n    x\nb\n" [{:old "foo(1)\nx" :new "Z"}])]
      (is (= [:line-trimmed] (:matchers r)))))
  (testing "whitespace normalized"
    (let [r (ap "a\n(f   a    b)\nc\n" [{:old "(f a b)" :new "(g)"}])]
      (is (= "a\n(g)\nc\n" (:text r)))
      (is (= [:whitespace-normalized] (:matchers r)))))
  (testing "indentation insensitive"
    (let [r (ap "if x:\n        a\n          b\n" [{:old "a\n  b" :new "z"}])]
      (is (= "if x:\nz\n" (:text r)))
      (is (#{:line-trimmed :indentation-flexible} (first (:matchers r))))))
  (testing "typographic quotes normalized to ASCII"
    (let [r (ap "dijo \u201Chola\u201D\n" [{:old "\"hola\"" :new "\"adios\""}])]
      (is (= "dijo \"adios\"\n" (:text r)))
      (is (= [:typographic] (:matchers r))))))

(deftest span-guard-refuses-a-fallback-much-larger-than-old
  ;; legos rule: span lines > 2 * old lines (max 1). "a b" (1 line) squashed
  ;; matches 6 lines of text — refused.
  (let [e (ap-err "a\n\n\n\n\nb\n" [{:old "a b" :new "z"}])]
    (is (= :edit/span-too-large (:type e)))
    (is (= 0 (:edit e))))
  (is (true? (edit/span-too-large? "a\n\n\nb\n" [0 5] "a b")))
  (is (false? (edit/span-too-large? "a b\n" [0 3] "a b"))))

(deftest invalid-edits
  (is (= :edit/invalid (:type (ap-err "a\n" [{:old "" :new "b"}]))))
  (is (= :edit/invalid (:type (ap-err "a\n" [{:old "a" :new "a"}]))))
  (is (= :edit/invalid (:type (ap-err "a\n" [{:new "b"}]))))
  (is (= :edit/invalid (:type (ap-err "a\n" []))))
  (testing "string keys (JSON surfaces) are accepted"
    (is (= "B\n" (:text (ap "a\n" [{"old" "a" :new "B"}]))))))

;; --- SDK surface -----------------------------------------------------------

(defn- run-eval [dir code]
  (:envelope (command/run ["eval" "--" code] {} (str dir) test-sdk/base)))

(defn- value-of [env] (get-in env [:data :value]))

(defn- content-hash-of [dir path]
  (:content-hash (value-of (run-eval dir (str "(decompose-doc " (pr-str path) ")")))))

(deftest sdk-edit-file-hash-atomicity-activity-and-revert
  (let [dir (fs/create-temp-dir {:prefix "kimun-k3-"})]
    (try
      (spit (str (fs/path dir "guide.md")) "# G\n\nalpha\nbeta\ngamma\n")
      (let [h (content-hash-of dir "guide.md")]
        (is (string? h))
        (testing "missing :expected-hash is typed and writes nothing"
          (let [env (run-eval dir "(edit-file! \"guide.md\" [{:old \"alpha\" :new \"ALPHA\"}] {})")]
            (is (false? (:ok env)))
            (is (= "edit/expected-hash-required" (get-in env [:error :type]))))
          (is (str/includes? (slurp (str (fs/path dir "guide.md"))) "alpha\n")))
        (testing "a stale :expected-hash conflicts and writes nothing"
          (let [env (run-eval dir "(edit-file! \"guide.md\" [{:old \"alpha\" :new \"ALPHA\"}] {:expected-hash \"deadbeef\"})")]
            (is (false? (:ok env)))
            (is (= "authoring/conflict" (get-in env [:error :type]))))
          (is (str/includes? (slurp (str (fs/path dir "guide.md"))) "alpha\n")))
        (testing "a failing later edit writes nothing (atomic over the snapshot)"
          (let [env (run-eval dir (str "(edit-file! \"guide.md\" [{:old \"alpha\" :new \"ALPHA\"} {:old \"nope\" :new \"x\"}] {:expected-hash \"" h "\"})"))]
            (is (false? (:ok env)))
            (is (= "edit/missing" (get-in env [:error :type]))))
          (is (str/includes? (slurp (str (fs/path dir "guide.md"))) "alpha\n")))
        (testing "success: matchers reported, activity recorded with actor/reason/group, revert restores"
          (let [env (run-eval dir (str "(edit-file! \"guide.md\" [{:old \"alpha\" :new \"ALPHA\"} {:old \"beta\" :new \"BETA\"}] {:expected-hash \"" h "\" :actor \"alice\" :reason \"caps\" :group \"k3\"})"))
                v (value-of env)]
            (is (true? (:ok env)) (pr-str env))
            (is (= "# G\n\nALPHA\nBETA\ngamma\n" (slurp (str (fs/path dir "guide.md")))))
            (is (= [:exact :exact] (:matchers v)))
            (is (= 2 (:replacements v)))
            (is (true? (:written v)))
            (let [act (:activity v)]
              (is (some? act))
              (is (= :edit-file! (:op act)))
              (is (= "alice" (:actor act)))
              (is (= "caps" (:reason act)))
              (is (= "k3" (:group act)))
              (let [rev (run-eval dir (str "(revert! \"" (:id act) "\" {:actor \"bob\"})"))]
                (is (= :reverted (:status (value-of rev))) (pr-str rev))
                (is (= "# G\n\nalpha\nbeta\ngamma\n" (slurp (str (fs/path dir "guide.md"))))
                    "revert! restores the pre-edit content"))))))
      (finally
        (fs/delete-tree dir)))))
