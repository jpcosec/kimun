(ns kimun.anchoring.declared-test
  "The anchors written in declarations (`kimun.kernel.anchoring.declared`), with the texts
   injected: what each form of `(at …)` resolves to, every state with and without a commit
   to compare with, and that a file git does not report is never read."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.declaration.interface :as declare]
            [kimun.anchoring.declared :as da]
            [kimun.languages.interface.languages :as languages]
            [kimun.language-contract.interface]
            [clojure.string]))

(def t0 "# Note\n\nUno.\n\nDos.\n\n## Sub\n\nTres.\n\n## Sub\n\nCuatro.\n")

(defn- props
  "The propositions of a declaration file that anchors each of the `ats` (source strings of `(at …)`)."
  [& ats]
  (:propositions
   (declare/read-declarations
    (str "(ns t.d)\n(relation anchors \"A is in B.\")\n"
         (apply str (map-indexed (fn [i a] (str "(anchors x" i " " a ")\n")) ats)))
    "d.clj")))

(defn- states
  "Rows for `ats` with `now`/`then` maps path→text; `changed` nil = no comparison."
  [ats now then changed]
  (do
    (da/states host/host (apply props ats) {:languages languages/default :read-now now :read-then then :changed changed})))

(defn- one [at now then changed] (first (states [at] now then changed)))

(defn- m [text] (fn [p] (when (= p "n.md") text)))

(def sec "(at \"n.md\" [\"Note\" \"Sub\"])")
(defn- para [n] (str "(at \"n.md\" [\"Note\"] {:type :paragraph :n " n "})"))

(deftest forms-resolve-without-comparison
  (let [r #(one % (m t0) nil nil)
        h #(:hash (r %))]
    (testing "every form resolves; different forms hold different hashes"
      (is (every? #(= :resolved (:status (r %)))
                  [sec "(at \"n.md\" [\"Note\" [\"Sub\" 2]])" (para 1) (para 2)
                   "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" "(at \"n.md\")"]))
      (is (= 6 (count (distinct (map h [sec "(at \"n.md\" [\"Note\" [\"Sub\" 2]])" (para 1) (para 2)
                                         "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" "(at \"n.md\")"]))))))
    (testing "the 2nd sister with the same title is another section than the 1st"
      (is (not= (h sec) (h "(at \"n.md\" [\"Note\" [\"Sub\" 2]])")))
      (is (= :unresolved (:status (r "(at \"n.md\" [\"Note\" [\"Sub\" 3]])")))))
    (testing "the ordinal of a block is 1-based: :n 1 is the first paragraph"
      (is (= (h (para 1)) (:hash (one (para 1) (m "# Note\n\nUno.\n") nil nil))))
      (is (= :unresolved (:status (r (para 9))))))
    (testing "a missing file"
      (is (= :file-missing (:status (one sec (constantly nil) nil nil)))))
    (testing "the row says where and what"
      (let [x (r sec)]
        (is (= {:file "d.clj" :line 3} (:declared-at x)))
        (is (= {:term "x0"} (:other x)))
        (is (= :b (:role (first (states ["(at \"n.md\")"] (m t0) nil nil)))))
        (is (= :section (:kind x)))))
    (testing "resolved markdown anchors carry exact [start end] :lines; whole-file anchors do not"
      (let [rd (fn [p] (case p
                         "n.md" t0
                         "code.clj" "(ns sample)\n(def x 1)\n"
                         nil))
            row #(one % rd nil nil)]
        (is (= [6 9] (:lines (row sec))))
        (is (= [10 13] (:lines (row "(at \"n.md\" [\"Note\" [\"Sub\" 2]])"))))
        (is (= [2 3] (:lines (row (para 1)))))
        (is (= [4 5] (:lines (row (para 2)))))
        (is (= [2 3] (:lines (row "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])"))))
        (is (nil? (:lines (row "(at \"n.md\")"))))
        (let [clj (row "(at \"code.clj\")")]
          (is (= :resolved (:status clj)))
          (is (= :file (:kind clj)))
          (is (nil? (:lines clj))))))))

(deftest an-unresolved-block-locator-names-the-block-there-as-a-candidate
  ;; the first paragraph carries a [[wikilink]], outside the SLDB-MD inline profile, so
  ;; it reads as :opaque: anchoring {:type :paragraph :n 1} stays :unresolved, and the row
  ;; says why and offers the block at that section and number (docs/v2/04 §5, §7)
  (let [text "# Note\n\nUno [[x]].\n\n## Sub\n\nDos.\n"
        r (one (para 1) (m text) nil nil)
        r2 (one "(at \"n.md\" [\"Note\" \"Sub\"] {:type :paragraph :n 1})" (m text) nil nil)]
    (is (= :unresolved (:status r)))
    (is (string? (:why r)) "the row says why it does not resolve")
    (is (clojure.string/includes? (:why r) "opaque"))
    (is (= [{:locator {:section [{:title "Note" :n 0}] :type :opaque :n 0} :reason :block-type}]
           (mapv #(select-keys % [:locator :reason]) (:candidates r)))
        "the candidates say which type and number of block is there")
    (is (= :resolved (:status r2)) "a locator that resolves is untouched")
    (is (= [] (:candidates r2)))))

(deftest whole-file-of-any-type-and-inner-locators-on-code
  (let [txt "plain text\n"
        now {"a.txt" txt}
        rd #(get now %)]
    (is (= {:status :resolved :hash (canon/digest host/host txt)}
           (select-keys (one "(at \"a.txt\")" rd nil nil) [:status :hash])))
    (let [x (one "(at \"a.txt\" [\"T\"])" rd nil nil)]
      (is (= :unsupported (:status x)))
      (is (= :section (:kind x)) "the form is read by Markdown, as before")
      (is (= "an inner locator needs a Markdown file; other file types can only be anchored whole: (at \"path\")"
             (:reason x))))
    (let [x (one "(at \"a.clj\" [\"T\"])" (constantly "(ns a)\n") nil nil)]
      (is (= [:unsupported :section] ((juxt :status :kind) x)))
      (is (= "a Clojure file anchors whole or by {:defn :def :ns :docstring :ns-docstring}; this locator is not a structural Clojure anchor"
             (:reason x))))
    (testing "unsupported also with a comparison, even for an unchanged file"
      (is (= :unsupported (:status (one "(at \"a.txt\" [\"T\"])" rd rd #{})))))
    (testing "a file anchored whole mutates with any byte of it"
      (is (= :mutated (:status (one "(at \"a.txt\")" rd (constantly "other\n") #{"a.txt"}))))
      (is (= :anchored (:status (one "(at \"a.txt\")" rd (constantly txt) #{"a.txt"})))))
    (testing "whole-file .clj anchor carries :kind :file without :lines"
      (let [clj-then "(ns a)\n(def x 1)\n"
            clj-now "(ns a)\n(def x 2)\n"
            rd-clj (fn [p] (when (= p "a.clj") clj-now))
            res (one "(at \"a.clj\")" rd-clj nil nil)
            anc (one "(at \"a.clj\")" rd-clj (constantly clj-now) #{"a.clj"})
            mut (one "(at \"a.clj\")" rd-clj (constantly clj-then) #{"a.clj"})]
        (is (= [:file :resolved nil] [(:kind res) (:status res) (:lines res)]))
        (is (= [:file :anchored nil] [(:kind anc) (:status anc) (:lines anc)]))
        (is (= [:file :mutated nil] [(:kind mut) (:status mut) (:lines mut)]))))))

(deftest the-order-of-the-registry-does-not-change-the-reader
  ;; an inner locator no accepting language places is read only by the language
  ;; marked :reads-unaccepted (Markdown in the default registry), not by the first
  ;; one in the list: the reversed registry answers the same
  (let [ats ["(at \"a.txt\" [\"T\"])" "(at \"a.clj\" [\"T\"])" sec (para 2) "(at \"a.clj\" {:defn \"f\"})"]
        rd (fn [p] (get {"a.txt" "plain\n" "a.clj" "(ns a)\n(defn f [] 1)\n" "n.md" t0} p))
        rows (fn [langs] (da/states host/host (apply props ats) {:languages langs :read-now rd}))
        fwd (rows languages/default)]
    (is (= fwd (rows (vec (reverse languages/default)))))
    (is (= [[:unsupported :section] [:unsupported :section]] (mapv (juxt :status :kind) (take 2 fwd))))
    (testing "without a :reads-unaccepted language the anchor stays :inner"
      (let [plain (mapv #(dissoc % :reads-unaccepted) languages/default)
            x (first (da/states host/host (props "(at \"a.txt\" [\"T\"])") {:languages plain :read-now rd}))]
        (is (= [:unsupported :inner] ((juxt :status :kind) x)))))))

(deftest states-with-a-commit
  (let [then (m t0)
        cmp (fn [at now-text] (one at (m now-text) then #{"n.md"}))]
    (testing "editing the anchored paragraph mutates it; editing another leaves it anchored"
      (let [edited (.replace t0 "Dos." "Dos, editado.")
            r-p2 (cmp (para 2) edited)
            r-p1 (cmp (para 1) edited)
            r-sec (cmp sec edited)
            r-span (cmp "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" edited)]
        (is (= :mutated (:status r-p2)))
        (is (= [4 5] (:lines r-p2)))
        (is (= :anchored (:status r-p1)))
        (is (= [2 3] (:lines r-p1)))
        (is (= :anchored (:status r-sec))
            "the section Note/Sub does not hold that paragraph")
        (is (= [6 9] (:lines r-sec)))
        (is (= :anchored (:status r-span)))
        (is (= [2 3] (:lines r-span)))))
    (testing "a section moved to elsewhere in the title path is missing"
      (is (= :missing (:status (cmp sec "# Note\n\nUno.\n\nDos.\n")))))
    (testing "a range edited"
      (let [r-mut (cmp "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" (.replace t0 "Uno." "Xno."))
            r-anc (cmp "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" (.replace t0 "Uno." "Unx."))]
        (is (= :mutated (:status r-mut)))
        (is (= [2 3] (:lines r-mut)))
        (is (= :anchored (:status r-anc)))
        (is (= [2 3] (:lines r-anc)))))
    (testing "an inserted paragraph shifts the ordinal: ambiguous, with candidates and none chosen"
      (let [shifted "# Note\n\nCero.\n\nUno.\n\nDos.\n\n## Sub\n\nTres.\n\n## Sub\n\nCuatro.\n"
            x (cmp (para 1) shifted)
            sp (cmp "(at \"n.md\" [\"Note\"] {:type :paragraph :n 1} [0 2])" shifted)]
        (is (= :ambiguous (:status x)))
        (is (= [2 3] (:lines x)))
        (is (= #{[{:section [{:title "Note" :n 0}] :type :paragraph :n 0} :locator [2 3]]
                 [{:section [{:title "Note" :n 0}] :type :paragraph :n 1} :hash [4 5]]}
               (set (map (juxt :locator :reason :lines) (:candidates x)))))
        (is (not= (:before x) (:hash x)))
        (is (= :ambiguous (:status sp)))
        (is (= [2 3] (:lines sp)))
        (is (= #{[{:block {:section [{:title "Note" :n 0}] :type :paragraph :n 0} :range [0 2]} :locator [2 3]]
                 [{:block {:section [{:title "Note" :n 0}] :type :paragraph :n 1} :range [0 2]} :hash [4 5]]}
               (set (map (juxt :locator :reason :lines) (:candidates sp)))))))
    (testing "the whole file deleted: missing"
      (is (= :missing (:status (one sec (constantly nil) then #{"n.md"})))))))

(deftest unknown-when-the-commit-does-not-say
  (testing "the file was not at the commit"
    (let [x (one sec (m t0) (constantly nil) #{"n.md"})]
      (is (= [:unknown :file-not-at-since] ((juxt :status :reason) x)))))
  (testing "the locator did not resolve in the text of the commit"
    (let [x (one sec (m t0) (m "# Note\n\nUno.\n") #{"n.md"})]
      (is (= [:unknown :unresolved-at-since] ((juxt :status :reason) x))))))

(deftest a-file-git-does-not-report-is-not-opened
  (let [reads (atom [])
        rd (fn [p] (swap! reads conj p) (when (= p "n.md") t0))
        rows (do
               (da/states host/host (props sec "(at \"quiet.md\" [\"A\"])" "(at \"quiet.md\")")
                          {:languages languages/default :read-now rd :read-then rd :changed #{"n.md"}}))]
    (is (= [:anchored :anchored :anchored] (mapv :status rows)))
    (is (= [true false false] (mapv :opened rows)))
    (is (not-any? #{"quiet.md"} @reads) "neither the text now nor the text then of an unreported file")
    (is (seq @reads) "while the reported one was read")
    (testing "without comparison everything is opened"
      (reset! reads [])
      (do
        (da/states host/host (props "(at \"quiet.md\")") {:languages languages/default :read-now rd :changed nil}))
      (is (= ["quiet.md"] @reads)))))

(deftest badly-formed-locators-are-declared-with-file-and-line
  (let [err (fn [at]
              (try (states [at] (m t0) nil nil) nil
                   (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))]
    (doseq [at ["(at \"n.md\" [\"A\"] {:type :paragraph})"            ; no :n
                "(at \"n.md\" [\"A\"] {:type :nope :n 1})"            ; unknown type
                "(at \"n.md\" [\"A\"] {:type :paragraph :n 0})"       ; 0 is not 1-based
                "(at \"n.md\" [[\"A\" 0]])"                           ; bad sister ordinal
                "(at \"n.md\" \"A\")"                                 ; path is not a vector
                "(at \"n.md\" [\"A\"] {:type :paragraph :n 1} [3 3])" ; empty range
                "(at \"n.md\" [\"A\"] {:type :paragraph :n 1} [0 2] 1)"
                "(at \"n.md\" [])"                                    ; root section alone
                "(at \"../x.md\")" "(at \"/etc/passwd\")"]]
      (let [e (err at)]
        (is (= :declare/bad-locator (:type e)) at)
        (is (= "d.clj" (:file e)) at)
        (is (= 3 (:line e)) at)
        (is (re-find #"^d\.clj:3: " (:message e)) at)))))

(deftest every-row-carries-the-canonical-refs-of-its-endpoints
  (testing "`:ref` is the graph node id of the anchor and `:other-ref` that of the other end"
    (let [rows (states [(para 1) "(at \"n.md\")" "(at \"code.clj\" {:defn \"f\"})"] (m t0) nil nil)]
      (is (= ["at:n.md#[[\"Note\"] {:type :paragraph, :n 1}]" "at:n.md" "at:code.clj#[{:defn \"f\"}]"]
             (mapv :ref rows)))
      (is (= ["x0" "x1" "x2"] (mapv :other-ref rows))))))

;; ---------------------------------------------------------------- any language

(def ^:private lines-language
  "A toy language with no `:states`: a `.txt` file read as lines, a line selected by
   `{:line N}` (1-based). Nothing in the kernel knows it."
  {:id :lines
   :accepts? #(boolean (re-find #"\.txt$" %))
   :locator (fn [at path locator]
              (let [[v] locator]
                (if (and (map? v) (pos-int? (:line v)) (= 1 (count locator)))
                  {:kind :line :locator v}
                  (kimun.language-contract.interface/malformed at path locator "a line is {:line N}"))))
   :parts (fn [h text]
            (vec (map-indexed (fn [i l] {:locator {:line (inc i)} :kind :line :lines [i (inc i)]
                                         :hash (canon/digest h l)})
                              (clojure.string/split-lines text))))
   :find (fn [parts locator] (filterv #(= locator (:locator %)) parts))})

(defn- anchored
  "A proposition anchoring `[path locator]` (built by hand: the declaration reader checks
   locators with the default registry, which does not know the toy language)."
  [i [path locator]]
  {:id (str "p" i) :r "anchors" :at {:file "d.clj" :line (+ 3 i)}
   :a {:term (str "x" i)} :b {:anchor {:path path :locator locator}}})

(defn- toy
  "Rows of `anchors` (`[path locator]` pairs) read with `languages`."
  [languages anchors now then changed]
  (da/states host/host (vec (map-indexed anchored anchors))
             {:languages languages :read-now now :read-then then :changed changed}))

(deftest the-kernel-anchors-any-language-it-is-given
  (let [txt (fn [s] (fn [p] (when (= p "a.txt") s)))
        at ["a.txt" [{:line 2}]]
        one-toy (fn [now then changed] (first (toy [lines-language] [at] now then changed)))]
    (testing "resolved with the language's kind, hash and lines"
      (let [r (one-toy (txt "uno\ndos\n") nil nil)]
        (is (= [:line :resolved [1 2]] ((juxt :kind :status :lines) r)))
        (is (= (canon/digest host/host "dos") (:hash r)))))
    (testing "compared: anchored, mutated, missing, unknown"
      (is (= :anchored (:status (one-toy (txt "uno\ndos\n") (txt "cero\ndos\n") #{"a.txt"}))))
      (is (= :mutated (:status (one-toy (txt "uno\nDOS\n") (txt "uno\ndos\n") #{"a.txt"}))))
      (is (= :missing (:status (one-toy (txt "uno\n") (txt "uno\ndos\n") #{"a.txt"}))))
      (is (= [:unknown :unresolved-at-since]
             ((juxt :status :reason) (one-toy (txt "uno\ndos\n") (txt "uno\n") #{"a.txt"})))))
    (testing "a malformed locator of the language is declare/bad-locator"
      (is (= :declare/bad-locator
             (try (toy [lines-language] [["a.txt" [{:line 0}]]] (txt "x\n") nil nil) nil
                  (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))))
    (testing "without the language the same anchor is unsupported, and Markdown reads its own"
      (let [r (first (toy [] [at] (txt "uno\ndos\n") nil nil))]
        (is (= :unsupported (:status r)))
        (is (string? (:reason r))))
      (is (= :resolved (:status (first (toy languages/default [["n.md" [["Note"]]]] (m t0) nil nil))))))
    (testing "the whole file needs no language"
      (is (= :resolved (:status (first (toy [] [["a.txt" []]] (txt "x\n") nil nil))))))
    (testing ":languages is required and checked"
      (is (= :trees/bad-language
             (try (da/states host/host [(anchored 0 at)] {:read-now (txt "x\n")}) nil
                  (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))
      (is (= :trees/bad-language
             (try (toy [(dissoc lines-language :find)] [at] (txt "x\n") nil nil) nil
                  (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))))))

(deftest a-language-with-states-proposes-its-own-candidates
  (let [with-states (assoc lines-language
                           :states (fn [_before now target]
                                     {:status :ambiguous
                                      :candidates [{:locator {:line 1} :reason :hash}]
                                      :seen-target target :now-count (count now)}))
        txt (fn [s] (fn [p] (when (= p "a.txt") s)))
        r (first (toy [with-states] [["a.txt" [{:line 2}]]] (txt "dos\nuno\n") (txt "uno\ndos\n") #{"a.txt"}))]
    (is (= :ambiguous (:status r)))
    (is (= [{:locator {:line 1} :reason :hash}] (:candidates r)))
    (is (= (canon/digest host/host "dos") (:before r)))
    (is (= (canon/digest host/host "uno") (:hash r)) "the hash now is the part the locator finds")))
