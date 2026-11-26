(ns kimun.surface.clojure-anchors-test
  "Structural Clojure anchors: selection from the tree-sitter CST, exact hashes
   and half-open lines, and the states a declaration sees when a definition
   moves, changes, disappears or is duplicated."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.default :as host]
            [kimun.host.treesitter :as ts]
            [kimun.kernel.canon :as canon]
            [kimun.surface.clojure-anchors :as ca]
            [kimun.surface.declare :as declare]
            [kimun.surface.declared-anchors :as da]))

(defmacro ^:private with-pod
  "Runs `body` only when the pod is available; otherwise says it skipped."
  [name & body]
  `(if (ts/available?)
     (do ~@body)
     (println (str "SKIPPED (no tree-sitter pod): " ~name))))

(def sample
  (str "(ns sample)\n"
       "(defn ^:private alpha [x]\n  (+ x 1))\n"
       "(defn- beta [x] x)\n"
       "(defmacro gamma [& xs] `(do ~@xs))\n"
       "#_(defn discarded [] nil)\n"
       "'(defn quoted [] nil)\n"
       "#?(:clj (defn conditional [] nil))\n"
       "(let [f (fn [] (defn nested [] nil))] f)\n"
       "(defn duplicate [] 1)\n"
       "(defn duplicate [] 2)\n"))

(def unicode-sample
  (str ";; π 😀 antes\n"
       "(defn before [x] (str \"ñ\" x))\n"
       "(defn después [] :ok)\n"))

(deftest only-direct-live-definitions-are-selected
  (with-pod "only-direct-live-definitions-are-selected"
    (let [defs (ca/definitions host/host sample)]
      (is (= ["alpha" "beta" "gamma" "duplicate" "duplicate"]
             (mapv :name defs)))
      (is (= ["defn" "defn-" "defmacro" "defn" "defn"]
             (mapv :form defs)))
      (is (every? #(= :definition (:kind %)) defs))
      (is (not-any? #(#{"discarded" "quoted" "conditional" "nested"} (:name %)) defs))
      (is (= [1 3] (:lines (first defs)))
          "metadata on the name does not widen the span and lines are half-open")
      (is (= [3 4] (:lines (second defs))))
      (is (= [9 10] (:lines (nth defs 3)))
          "duplicates are separate definitions in source order")
      (is (= [10 11] (:lines (nth defs 4))))
      (testing "the hash is the canonical digest of the exact definition text"
        (is (= (canon/digest host/host "(defn ^:private alpha [x]\n  (+ x 1))")
               (:hash (first defs))))
        (is (= (canon/digest host/host "(defn duplicate [] 2)")
               (:hash (last defs))))))))

(deftest unicode-before-and-inside-a-definition-does-not-misindex
  (with-pod "unicode-before-and-inside-a-definition-does-not-misindex"
    (let [defs (ca/definitions host/host unicode-sample)]
      (is (= ["before" "después"] (mapv :name defs)))
      (is (= (canon/digest host/host "(defn before [x] (str \"ñ\" x))")
             (:hash (first defs)))
          "Unicode in the body is sliced from the shared UTF-8 bytes")
      (is (= (canon/digest host/host "(defn después [] :ok)")
             (:hash (second defs)))
          "Unicode before the definition shifts byte offsets without shifting the text")
      (is (= [[1 2] [2 3]] (mapv :lines defs))))))

(deftest a-selector-is-one-nonblank-defn-key
  (is (= "alpha" (ca/selector {:defn "alpha"})))
  (doseq [bad [{} {:defn ""} {:defn "  "} {:defn nil}
               {:defn "alpha" :other 1} {"defn" "alpha"}]]
    (is (nil? (ca/selector bad)) (pr-str bad)))
  (testing "translate accepts the selector only on .clj/.cljc"
    (is (= :definition (:kind (da/translate {:file "d.clj" :line 1}
                                            {:path "src/a.cljc" :locator [{:defn "alpha"}]}))))
    (is (= :file (:kind (da/translate {:file "d.clj" :line 1}
                                      {:path "src/a.clj" :locator []})))))
  (testing "bad selectors are declare/bad-locator"
    (doseq [[path locator] [["a.clj" [{}]]
                            ["a.clj" [{:defn ""}]]
                            ["a.clj" [{:defn "x" :other 1}]]
                            ["a.clj" [{:defn "x"} nil]]
                            ["a.clj" [1]]]]
      (is (= :declare/bad-locator
             (try (da/translate {:file "d.clj" :line 3} {:path path :locator locator}) :returned
                  (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))
          (pr-str locator)))))

(defn- props
  "Propositions of a declaration file anchoring each of `ats`."
  [& ats]
  (:propositions
   (declare/read-declarations
    (str "(ns t.d)\n(relation anchors \"A is in B.\")\n"
         (apply str (map-indexed (fn [i at] (str "(anchors x" i " " at ")\n")) ats)))
    "d.clj")))

(defn- one [at now then changed]
  (first (da/states host/host (props at)
                    {:read-now now :read-then then :changed changed})))

(defn- m [path text]
  (fn [p] (when (= p path) text)))

(def selector "(at \"src/foo.clj\" {:defn \"alpha\"})")
(def then-text "(ns foo)\n(defn alpha [x]\n  (+ x 1))\n")

(deftest definitions-resolve-and-compare
  (with-pod "definitions-resolve-and-compare"
    (testing "without a comparison the definition resolves with its range"
      (let [r (one selector (m "src/foo.clj" then-text) nil nil)]
        (is (= [:definition :resolved] ((juxt :kind :status) r)))
        (is (= [1 3] (:lines r)))
        (is (= (canon/digest host/host "(defn alpha [x]\n  (+ x 1))") (:hash r)))))
    (testing "movement keeps the hash and reports the new range"
      (let [moved (str "(ns foo)\n;; moved down\n\n(defn other [] 1)\n\n"
                       "(defn alpha [x]\n  (+ x 1))\n")
            r (one selector (m "src/foo.clj" moved) (m "src/foo.clj" then-text) #{"src/foo.clj"})]
        (is (= :anchored (:status r)))
        (is (= [5 7] (:lines r)))
        (is (empty? (:candidates r)))))
    (testing "a body change is mutated at the definition's current range"
      (let [edited (str "(ns foo)\n(defn alpha [x]\n  (+ x 2))\n")
            r (one selector (m "src/foo.clj" edited) (m "src/foo.clj" then-text) #{"src/foo.clj"})]
        (is (= :mutated (:status r)))
        (is (= [1 3] (:lines r)))
        (is (not= (:before r) (:hash r)))))
    (testing "deletion under --since is missing, with the old hash"
      (let [r (one selector (m "src/foo.clj" "(ns foo)\n(defn other [] 1)\n")
                  (m "src/foo.clj" then-text) #{"src/foo.clj"})]
        (is (= :missing (:status r)))
        (is (= (canon/digest host/host "(defn alpha [x]\n  (+ x 1))") (:before r)))))
    (testing "duplicates are ambiguous, list every candidate and choose no line"
      (let [dup (str "(ns foo)\n(defn alpha [x]\n  (+ x 1))\n\n"
                     "(defn alpha [y]\n  (- y 1))\n")
            r (one selector (m "src/foo.clj" dup) (m "src/foo.clj" then-text) #{"src/foo.clj"})]
        (is (= :ambiguous (:status r)))
        (is (not (contains? r :hash)) "no arbitrary hash for the UI to mark")
        (is (not (contains? r :lines)) "no arbitrary line for the UI to highlight")
        (is (= 2 (count (:candidates r))))
        (is (= [[1 3] [4 6]] (mapv :lines (:candidates r))))
        (is (= 2 (count (distinct (mapv :hash (:candidates r))))))
        (is (every? #(= {:defn "alpha"} (:locator %)) (:candidates r)))))
    (testing "a duplicate baseline at --since is unknown, never the first one"
      (let [dup (str "(ns foo)\n(defn alpha [x]\n  (+ x 1))\n\n"
                     "(defn alpha [y]\n  (- y 1))\n")
            r (one selector (m "src/foo.clj" then-text) (m "src/foo.clj" dup) #{"src/foo.clj"})]
        (is (= [:unknown :ambiguous-at-since] ((juxt :status :reason) r)))))
    (testing "a name with no definition is unresolved without a comparison"
      (let [r (one "(at \"src/foo.clj\" {:defn \"absent\"})"
                  (m "src/foo.clj" then-text) nil nil)]
        (is (= :unresolved (:status r)))))))

(deftest definitions-are-parsed-once-per-path-and-side
  (with-pod "definitions-are-parsed-once-per-path-and-side"
    (let [parses (atom 0)
          reads (atom 0)
          original ts/parse-lang
          now (fn [p] (swap! reads inc) (when (= p "src/foo.clj") sample))
          ats ["(at \"src/foo.clj\" {:defn \"alpha\"})"
               "(at \"src/foo.clj\" {:defn \"beta\"})"]]
      (with-redefs [ts/parse-lang (fn [text language]
                                    (swap! parses inc)
                                    (original text language))]
        (let [rows (da/states host/host (apply props ats)
                              {:read-now now :changed nil})]
          (is (= [:resolved :resolved] (mapv :status rows)))
          (is (= 1 @reads) "the text is read once per path")
          (is (= 1 @parses) "the definitions are parsed once per path, not per anchor"))))))
