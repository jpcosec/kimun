(ns kimun.proposition.validity-test
  "Whether a statement is in force on a date (JP, 2026-12-29: the date indexes contexts).
   The cases are those of the prototype of the methodology
   (runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/metodologia.clj, 1d to
   1f and 3a to 3e), read here as what is left out before judging: which statements, and
   why. Not in force is never false: nothing here says whether a statement holds."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.proposition.validity :as v]))

(defn- id [c] (apply str (repeat 64 c)))

(defn- p [i r a b & {:as more}]
  (merge {:id i :r r :a a :b b :context "frontend" :how :declared :by "jp" :at {:file "kimun/frontend.clj" :line 3}} more))

(def ^:private moment (id "a"))      ; frontend uses moment
(def ^:private datefns (id "b"))     ; the calendar uses date-fns
(def ^:private rule (id "c"))        ; «dates are formatted with moment», the statement that says the rule

(def ^:private base
  [(p moment "frontend/usa" {:term "frontend"} {:term "moment"})
   (p datefns "frontend/usa" {:term "calendario"} {:term "date-fns"})
   (p rule "vocab.rdf/type" {:term "frontend/FechasConMoment"} {:term "vocab.sh/NodeShape"})])

(def ^:private pubs
  "moment and the rule are said since publication 1 (March 2025), date-fns since 2 (July 2026)."
  {1 {:n 1 :at "2025-03-10T12:00:00Z" :commit "1111111aaa"}
   2 {:n 2 :at "2026-07-01T12:00:00Z" :commit "2222222bbb"}
   3 {:n 3 :at "2026-12-20T12:00:00Z" :commit "3333333ccc"}})

(defn- history
  "A history that says each of `since` (`{id n}`) since that publication."
  [since]
  (fn [ids] (into {} (for [i ids :let [n (get since i)] :when n] [i {:said-now true :said-since (pubs n)}]))))

(def ^:private now (v/instant "2026-12-28T12:00:00Z"))

(defn- out
  ([props] (out props nil {}))
  ([props as-of since]
   (v/validity props {:as-of as-of :now now :history (history (merge {moment 1 rule 1 datefns 2} since))})))

(def ^:private until-june (p (id "d") "vocab.prov/invalidatedAtTime" {:proposition rule} {:literal "2026-06-01" :datatype "xsd:date"}))

(deftest a-date-or-an-instant
  (is (= "2026-06-01T00:00:00Z" (str (v/instant "2026-06-01"))))
  (is (= "2026-06-01T23:59:59.999Z" (str (v/instant "2026-06-01" true))))
  (is (= "2026-06-01T10:00:00Z" (str (v/instant "2026-06-01T10:00:00Z"))))
  (is (= "2026-06-01T10:00:00Z" (str (v/instant "2026-06-01T12:00:00+02:00"))))
  (is (= "2026-06-01T10:00:00Z" (str (v/instant "2026-06-01T10:00:00"))))
  (is (nil? (v/instant "junio")))
  (is (= :cli/usage (:type (ex-data (try (out base "junio" {}) (catch Exception e e)))))))

(deftest with-no-validity-written-nothing-is-left-out-and-nothing-is-read
  (testing "3a. no index of validity: the rule and every fact count"
    (let [asked (atom 0)
          res (v/validity base {:now now :history (fn [_] (swap! asked inc) {})})]
      (is (= {} (:statements res)))
      (is (= [] (:unread res)))
      (is (zero? @asked) "the publications are not even asked")
      (is (nil? (v/left-out base res)))
      (is (= base (v/in-force base res))))))

(deftest a-rule-that-holds-until-a-date
  (let [props (conj base until-june)]
    (testing "3c. asked today, the rule is not in force, and the answer says by which property and who wrote it"
      (let [res (out props nil {(id "d") 3})
            why (get-in res [:statements rule])]
        (is (= [rule] (keys (:statements res))))
        (is (= {:reason :valid-until :property "vocab.prov/invalidatedAtTime" :until "2026-06-01" :by "jp"
                :declared-at {:file "kimun/frontend.clj" :line 3} :id (id "d") :since (pubs 3)}
               (select-keys why [:reason :property :until :by :declared-at :id :since])))
        (is (= [(id "a") (id "b") (id "d")] (map :id (v/in-force props res))) "it is left out, not deleted")
        (is (= "it held until 2026-06-01 (vocab.prov/invalidatedAtTime); written by jp at kimun/frontend.clj:3, said since publication 3 (commit 3333333) (dddddddddddd)"
               (v/why-text why)))))
    (testing "3d. asked as it was on 2026-05-01: the rule was in force, and the component had not been said yet"
      (let [res (out props "2026-05-01" {(id "d") 3})]
        (is (= "2026-05-01" (:as-of res)))
        (is (nil? (get-in res [:statements rule])))
        (is (= {:reason :not-yet-said :since (pubs 2)} (get-in res [:statements datefns])))
        (is (str/starts-with? (v/why-text (get-in res [:statements datefns])) "not said yet then: kimun saw it in publication 2 (commit 2222222)"))))
    (testing "the day it ends it is already out; the day before it is in"
      (is (some? (get-in (out props "2026-06-01" {}) [:statements rule])))
      (is (nil? (get-in (out props "2026-05-31" {}) [:statements rule]))))
    (testing "a past date without publications cannot be answered: nobody knows what kimun had seen"
      (is (= :publication/no-database
             (:type (ex-data (try (v/validity props {:as-of "2026-05-01" :now now :history (constantly nil)}) (catch Exception e e))))))
      (is (= [rule] (keys (:statements (v/validity props {:now now :history (constantly nil)}))))
          "today it can: everything said now has been seen"))))

(deftest a-rule-that-holds-while-another-statement-does
  (let [while-moment (p (id "e") "vocab.kimun/validWhile" {:proposition rule} {:proposition moment})
        moment-ends (p (id "f") "vocab.prov/invalidatedAtTime" {:proposition moment} {:literal "2026-06-01T00:00:00Z"})
        props (conj base while-moment moment-ends)]
    (testing "3b. «valid while we use moment», and moment stopped on 2026-06-01: the rule is not in force"
      (let [res (out props)
            why (get-in res [:statements rule])]
        (is (= #{rule moment} (set (keys (:statements res)))))
        (is (= :valid-while (:reason why)))
        (is (= moment (:while why)))
        (is (= :valid-until (get-in why [:because :reason])))
        (is (str/includes? (v/why-text why) "it held while aaaaaaaaaaaa did (vocab.kimun/validWhile), and that one is not in force: it held until 2026-06-01T00:00:00Z"))))
    (testing "while moment was in force, so was the rule"
      (is (nil? (get-in (out props "2026-05-01" {}) [:statements rule]))))
    (testing "and when the other one is not said at all"
      (let [res (out (conj (vec (remove #(= moment (:id %)) base)) while-moment))]
        (is (= {:reason :not-said} (get-in res [:statements rule :because])))
        (is (str/includes? (v/why-text (get-in res [:statements rule])) "the project does not say that one"))))))

(deftest a-deprecated-rule
  (let [depr (p (id "9") "vocab.owl/deprecated" {:proposition rule} true :by "ana")
        props (conj base depr)]
    (testing "3e. deprecated, with no date: not in force"
      (let [res (out props nil {(id "9") 3})]
        (is (= :deprecated (get-in res [:statements rule :reason])))
        (is (= "ana" (get-in res [:statements rule :by])))
        (is (= [{:id rule :rule "frontend/FechasConMoment"}]
               (map #(select-keys % [:id :rule]) (:rules (v/left-out props res)))))
        (is (= 1 (:count (v/left-out props res))))))
    (testing "deprecated counts from the publication where kimun saw it: before that, the rule judged"
      (is (nil? (get-in (out props "2026-12-01" {(id "9") 3}) [:statements rule])))
      (is (some? (get-in (out props "2026-12-21" {(id "9") 3}) [:statements rule]))))
    (testing "written now and in no publication yet: it counts today, and not on a past date"
      (is (some? (get-in (out props nil {}) [:statements rule])))
      (is (str/includes? (v/why-text (get-in (out props nil {}) [:statements rule])) "in no publication yet"))
      (is (nil? (get-in (out props "2026-12-27" {}) [:statements rule]))))
    (testing "false deprecates nothing"
      (is (= {} (:statements (out (conj base (p (id "9") "vocab.owl/deprecated" {:proposition rule} false)))))))
    (testing "a property counts only while the statement that writes it is in force: deprecating the deprecation brings the rule back"
      (let [res (out (conj props (p (id "8") "vocab.owl/deprecated" {:proposition (id "9")} true)))]
        (is (= [(id "9")] (keys (:statements res))))))))

(deftest a-statement-replaced-by-another
  (let [oauth (id "1") saml (id "2")
        facts [(p oauth "despliegue/modo" {:term "api"} {:term "OAuth"} :context "qa")
               (p saml "despliegue/modo" {:term "api"} {:term "SAML"} :context "qa")]
        replaced (p (id "3") "vocab.dcterms/isReplacedBy" {:proposition oauth} {:proposition saml})
        ends (p (id "4") "vocab.prov/invalidatedAtTime" {:proposition oauth} {:literal "2026-12-02"})
        said (fn [props as-of] (v/validity props {:as-of as-of :now now :history (history {oauth 1 saml 2 (id "3") 3 (id "4") 3})}))]
    (testing "1d. what the README says was overwritten by what the configuration says: only the old one is out"
      (let [res (said (conj facts replaced) nil)]
        (is (= [oauth] (keys (:statements res))))
        (is (= saml (get-in res [:statements oauth :replaced-by])))
        (is (str/starts-with? (v/why-text (get-in res [:statements oauth])) "replaced by 222222222222 (vocab.dcterms/isReplacedBy), which is in force; written by jp"))))
    (testing "if the new one falls, the old one is back"
      (let [res (said (conj facts replaced (p (id "5") "vocab.owl/deprecated" {:proposition saml} true)) nil)]
        (is (= [saml] (keys (:statements res))))))
    (testing "1e, 1f. «holds until 2026-12-02»: asked as it was on 2026-12-01 both count; asked today the old one is out"
      (is (= [(id "4")] (keys (:statements (said (conj facts ends) "2026-12-01"))))
          "only the property itself, which kimun saw later; «until» is read whenever it was written")
      (is (= [oauth] (keys (:statements (said (conj facts ends) nil))))))
    (testing "two statements that replace each other: nobody is taken out by a cycle"
      (is (= {} (:statements (said (conj facts replaced (p (id "6") "vocab.dcterms/isReplacedBy" {:proposition saml} {:proposition oauth})) nil)))))))

(deftest what-is-written-and-not-read-is-said
  (let [props (conj base
                    (p (id "1") "vocab.owl/deprecated" {:term "frontend/FechasConMoment"} true)
                    (p (id "2") "vocab.owl/deprecated" {:proposition "cccccccccccc"} true)
                    (p (id "3") "vocab.prov/invalidatedAtTime" {:proposition rule} {:literal "en junio"})
                    (p (id "4") "vocab.dcterms/isReplacedBy" {:proposition rule} {:term "otra"})
                    (p (id "5") "vocab.dcterms/isReplacedBy" {:proposition rule} {:proposition (id "0")}))
        res (out props)
        why (into {} (map (juxt :id :why)) (:unread res))]
    (is (= {} (:statements res)) "none of them takes anything out")
    (is (= (str "it is about the name `frontend/FechasConMoment`, and validity is read of a statement (prop:ID, the id whole): "
                "the rule frontend/FechasConMoment is the statement prop:" rule)
           (why (id "1"))))
    (is (str/starts-with? (why (id "2")) "the project says no statement with the id cccccccccccc"))
    (is (str/starts-with? (why (id "3")) "`en junio` is not a date"))
    (is (= "it names no statement (prop:ID, the id whole)" (why (id "4"))))
    (is (str/ends-with? (why (id "5")) "nothing replaces it"))
    (is (= 5 (count (:unread (v/left-out props res)))) "and the answer brings them even when nothing was left out")
    (is (some #(str/includes? % "not read: (vocab.owl/deprecated frontend/Fec") (v/left-out-lines (v/left-out props res))))))

(deftest the-answer-says-what-was-left-out
  (let [props (conj base until-june (p (id "7") "vocab.owl/deprecated" {:proposition moment} true))
        res (out props nil {(id "d") 3 (id "7") 3})
        left (v/left-out props res)
        lines (v/left-out-lines left {moment "(frontend/usa frontend moment)"})]
    (is (= 2 (:count left)))
    (is (= [rule] (map :id (:rules left))))
    (is (= [moment] (map :id (:statements left))))
    (is (= "not in force today (2 left out: still said, not counted when judging; not in force is not false):" (first lines)))
    (is (some #(str/starts-with? % "  rule frontend/FechasConMoment cccccccccccc — it held until 2026-06-01") lines))
    (is (some #(str/starts-with? % "  (frontend/usa frontend moment) aaaaaaaaaaaa — deprecated (vocab.owl/deprecated true); written by jp") lines))
    (testing "only the ones asked about"
      (is (= 1 (:count (v/left-out props res #(= rule (:id %)))))))
    (testing "with a date asked the answer says it even when nothing was left out"
      (let [left (v/left-out base (out base "2027-01-01" {}))]
        (is (= {:as-of "2027-01-01" :count 0} (select-keys left [:as-of :count])))
        (is (= "not in force on 2027-01-01 (0 left out: still said, not counted when judging; not in force is not false):"
               (first (v/left-out-lines left))))))
    (testing "never true or false"
      (is (not (re-find #"(?i)\b(is|are|was) (true|false)\b|\bfalse\b(?!\))" (str/replace (str/join "\n" lines) "not in force is not false" "")))))))

(deftest what-replaces-takes-out-does-not-stand
  (let [a (p (id "e") "frontend/usa" {:term "frontend"} {:term "moment"})
        h (p (id "f") "frontend/usa" {:term "frontend"} {:term "haciendo"} :replaces (id "e"))
        z (p (id "g") "frontend/usa" {:term "frontend"} {:term "cerrada"} :replaces (id "f"))
        ;; going back to the first value: the same statement asserted again, with a :rev,
        ;; replacing the last one
        back (p (id "e") "frontend/usa" {:term "frontend"} {:term "moment"}
                :replaces (id "g") :rev 3 :also-at [{:rev 3 :replaces (id "g")}])
        a-rev (assoc a :rev 0)
        h-rev (assoc h :rev 1)
        z-rev (assoc z :rev 2)
        dep (p (id "9") "vocab.owl/deprecated" {:proposition (id "b")} true)
        props (fn [& ps] (into base (vec ps)))]
    (testing "one :replaces: the old one does not stand, and the why names what replaces it"
      (let [ps [a h]
            v (v/not-standing ps {:now now})]
        (is (= [(id "e")] (keys (:statements v))))
        (is (= {:reason :replaced :replaced-by (id "f")}
               (select-keys (get-in v [:statements (id "e")]) [:reason :replaced-by])))
        (is (str/starts-with? (v/why-text (get-in v [:statements (id "e")])) "replaced by ffffffffffff"))
        (is (= [h] (v/in-force ps v)))))
    (testing "two :replaces in a chain: both earlier ones do not stand"
      (let [ps [a h z]
            v (v/not-standing ps {:now now})]
        (is (= #{(id "e") (id "f")} (set (keys (:statements v)))))
        (is (= [z] (v/in-force ps v)))))
    (testing "back to the first value: only the first assertion stands again"
      (let [ps [a-rev h-rev z-rev back]
            v (v/not-standing ps {:now now})]
        (is (= #{(id "f") (id "g")} (set (keys (:statements v)))))
        (is (= [a-rev back] (v/in-force ps v)))))
    (testing "a deprecated statement does not stand either, and both reasons compose"
      (let [ps (props a h dep)
            v (v/not-standing ps {:now now :seen {(id "9") (pubs 3)}})]
        (is (= #{(id "e") (id "b")} (set (keys (:statements v)))))
        (is (= :deprecated (get-in v [:statements (id "b") :reason])))
        (is (= :replaced (get-in v [:statements (id "e") :reason])))
        (is (= 2 (:count (v/left-out ps v))))))
    (testing "standing-validity composes the same as a command asks it"
      (let [ps (props a h dep)
            v (v/standing-validity ps {:now now :history (history {(id "f") 2 (id "9") 3})})]
        (is (= #{(id "e") (id "b")} (set (keys (:statements v)))))
        (is (= (pubs 3) (get-in v [:statements (id "b") :since])))
        (is (= (pubs 2) (get-in v [:statements (id "e") :since])) "the replacer's publication is read too")))
    (testing "without any :replaces and no validity written, nothing is out"
      (let [v (v/not-standing base {:now now})]
        (is (= {} (:statements v)))
        (is (= base (v/in-force base v)))))))
