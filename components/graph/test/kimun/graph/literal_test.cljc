(ns kimun.kernel.graph.literal-test
  "Tests for `kimun.kernel.graph.literal`: the lexical checks of every admitted
   XSD datatype, texts with a language, the tag readers, and how a typed literal
   enters `kimun.kernel.graph.db` (ids, `:graph/bad-literal`) and
   `kimun.kernel.base.ref/node-id`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.base.interface.canon :as canon]
            [kimun.base.interface.ref :as ref]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.graph.literal :as literal]
            [kimun.kernel.graph.types :as types]
            [kimun.ports.interface.default :as host]))

(def h host/host)

(defn- error-of
  "The ex-data of what `f` throws, or `::none`."
  [f]
  (try (f) ::none
       (catch #?(:clj clojure.lang.ExceptionInfo :cljs :default) e (ex-data e))))

(def valid
  "Datatype → lexical forms its XSD 1.1 lexical space admits."
  {"xsd:string"             ["" "hola" "  con espacios\n"]
   "xsd:boolean"            ["true" "false" "1" "0"]
   "xsd:integer"            ["0" "-12" "+7" "0042"]
   "xsd:nonNegativeInteger" ["0" "+3" "120" "-0"]
   "xsd:decimal"            ["37.5" "-1" "+.5" "3." "0.000"]
   "xsd:double"             ["1e3" "-1.5E-7" "INF" "-INF" "NaN" ".5" "12"]
   "xsd:date"               ["2026-11-30" "2026-02-30" "-0044-03-15" "2026-11-30Z" "2026-11-30-03:00" "12026-01-01"]
   "xsd:dateTime"           ["2026-11-30T10:00:00" "2026-11-30T10:00:00Z" "2026-11-30T10:00:00.123+05:30" "2026-11-30T24:00:00"]
   "xsd:dateTimeStamp"      ["2026-11-30T10:00:00Z" "2026-11-30T10:00:00.5-14:00"]
   "xsd:time"               ["10:00:00" "23:59:59.999Z" "24:00:00"]
   "xsd:duration"           ["P3D" "PT1H" "P1Y2M3DT4H5M6.5S" "-P1M" "PT0.5S" "P0Y"]
   "xsd:gYear"              ["2026" "-0001" "2026Z"]
   "xsd:gYearMonth"         ["2026-11" "2026-01+01:00"]
   "xsd:anyURI"             ["http://www.w3.org/ns/prov#" "urn:isbn:0451450523" "../rel/path"]})

(def invalid
  "Datatype → lexical forms outside its lexical space."
  {"xsd:boolean"            ["TRUE" "yes" ""]
   "xsd:integer"            ["1.0" "" "1e3" " 1"]
   "xsd:nonNegativeInteger" ["-1" "1.5"]
   "xsd:decimal"            ["1e3" "." "" "1,5" "INF"]
   "xsd:double"             ["e3" "inf" "1e" ""]
   "xsd:date"               ["2026-1-30" "2026-13-01" "2026-11-32" "26-11-30" "2026-11-30T10:00:00" "2026-11-30+15:00"]
   "xsd:dateTime"           ["2026-11-30" "2026-11-30T25:00:00" "2026-11-30 10:00:00" "2026-11-30T10:00"]
   "xsd:dateTimeStamp"      ["2026-11-30T10:00:00"]
   "xsd:time"               ["24:00:01" "10:00" "1:00:00"]
   "xsd:duration"           ["P" "PT" "3D" "P1D2Y" "P1.5D" "PT1H-2M"]
   "xsd:gYear"              ["26" "2026-11"]
   "xsd:gYearMonth"         ["2026" "2026-13"]
   "xsd:anyURI"             ["" "http://x y"]})

(deftest every-datatype-checks-its-lexical-form
  (is (= (set (keys literal/datatypes)) (set (keys valid))) "every admitted datatype has valid examples")
  (doseq [[dt forms] valid, f forms]
    (is (= {:literal f :datatype dt} (literal/typed dt f)) (str dt " admits " (pr-str f))))
  (doseq [[dt forms] invalid, f forms]
    (let [d (error-of #(literal/typed dt f))]
      (is (= {:type :graph/bad-literal :datatype dt :lexical f} d) (str dt " rejects " (pr-str f))))))

(deftest the-calendar-is-not-parsed
  (testing "DECISION (c): a valid form passes even when the day does not exist"
    (is (= "2026-02-30" (literal/lexical (literal/typed "xsd:date" "2026-02-30"))))))

(deftest bad-literals-name-the-datatype-and-the-form
  (let [msg (fn [f] (try (f) nil (catch #?(:clj clojure.lang.ExceptionInfo :cljs :default) e (ex-message e))))]
    (is (re-find #"xsd:date.*2026-1-30" (msg #(literal/typed "xsd:date" "2026-1-30")))))
  (testing "an unknown datatype"
    (is (= {:type :graph/bad-literal :datatype "xsd:foo" :lexical "x"} (error-of #(literal/typed "xsd:foo" "x")))))
  (testing "a form that is not a string"
    (is (= {:type :graph/bad-literal :datatype "xsd:integer" :lexical "5"} (error-of #(literal/typed "xsd:integer" 5)))))
  (testing "a map with other keys is not a literal"
    (is (= :graph/bad-literal (:type (error-of #(literal/check {:literal "x" :datatype "xsd:string" :lang "es"})))))
    (is (= :graph/bad-literal (:type (error-of #(literal/check {:literal "x"}))))))
  (testing "a malformed BCP 47 tag carries :lang"
    (is (= {:type :graph/bad-literal :datatype "rdf:langString" :lexical "x" :lang "e s"}
           (error-of #(literal/with-lang "e s" "x"))))
    (is (= :graph/bad-literal (:type (error-of #(literal/with-lang "toolongsubtag" "x")))))))

(deftest texts-with-a-language
  (is (= {:literal "creador" :lang "es"} (literal/with-lang "es" "creador")))
  (is (= {:literal "colour" :lang "en-GB"} (literal/with-lang "en-GB" "colour")))
  (is (= {:literal "x" :lang "zh-Hant-TW"} (literal/with-lang "zh-Hant-TW" "x"))))

(deftest tag-readers
  (is (= {:literal "2026-11-30" :datatype "xsd:date"} ((literal/tag-reader 'xsd/date) "2026-11-30")))
  (is (= {:literal "P3D" :datatype "xsd:duration"} ((literal/tag-reader 'xsd/duration) "P3D")))
  (is (= {:literal "creador" :lang "es"} ((literal/tag-reader 'lang/es) "creador")))
  (testing "#inst is an xsd:dateTime kept as written"
    (is (= {:literal "2026-11-30T10:00:00Z" :datatype "xsd:dateTime"} ((literal/tag-reader 'inst) "2026-11-30T10:00:00Z")))
    (is (= :graph/bad-literal (:type (error-of #((literal/tag-reader 'inst) "2026"))))))
  (testing "an unknown #xsd/ type is a bad literal; other tags are not ours"
    (is (= :graph/bad-literal (:type (error-of #((literal/tag-reader 'xsd/foo) "x")))))
    (is (nil? (literal/tag-reader 'uuid)))
    (is (nil? (literal/tag-reader 'foo/bar))))
  (testing "#iri and #typed tag readers"
    (is (= {:term "http://xmlns.com/foaf/0.1/Person" :iri true}
           ((literal/tag-reader 'iri) "http://xmlns.com/foaf/0.1/Person")))
    (is (= :graph/bad-iri (:type (error-of #((literal/tag-reader 'iri) "not-an-iri")))))
    (is (= {:literal "42" :datatype "http://qudt.org/schema/qudt/Quantity"}
           ((literal/tag-reader 'typed) ["42" "http://qudt.org/schema/qudt/Quantity"])))
    (is (= :graph/bad-literal (:type (error-of #((literal/tag-reader 'typed) ["2026-11-30" "xsd:date"])))))
    (is (= :graph/bad-literal (:type (error-of #((literal/tag-reader 'typed) ["bad"])))))
    (is (= :graph/bad-literal (:type (error-of #((literal/tag-reader 'typed) ["x" "not-an-iri"])))))))

(deftest form-writes-the-tag-back
  (is (= "#xsd/date \"2026-11-30\"" (literal/form {:literal "2026-11-30" :datatype "xsd:date"})))
  (is (= "#typed [\"42\" \"http://qudt.org/schema/qudt/Quantity\"]"
         (literal/form {:literal "42" :datatype "http://qudt.org/schema/qudt/Quantity"})))
  (is (= "#lang/es \"creador\"" (literal/form {:literal "creador" :lang "es"}))))

(deftest typed-literals-in-the-kernel-db
  (let [date {:literal "2026-11-30" :datatype "xsd:date"}
        es {:literal "creador" :lang "es"}
        d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "demo/nace" :doc "A nace en B."}
                        {:op :assert :r "demo/nace" :a 'ana :b date :context "demo"}
                        {:op :assert :r "demo/nace" :a 'luz :b "plain" :context "demo"}
                        {:op :assert :r "demo/nace" :a es :b 'ana :context "demo"}])
        [p-date p-plain p-es] (:propositions d)]
    (testing "node-kind sees a literal"
      (is (= :literal (types/node-kind date)))
      (is (= :literal (types/node-kind es))))
    (testing "the map is stored as written, on B and on A"
      (is (= date (:b p-date)))
      (is (= es (:a p-es))))
    (testing "ids: the canonical digest; frozen (checked independently with Python's sha256)"
      (is (= "cb5f9c4b87c4090b66ae416f13014fc2b808b13f8cc1c5b6a985d20050c2bd71" (:id p-date)))
      (is (= (canon/digest h {:r "demo/nace" :a {:term "ana"} :b date :context "demo"}) (:id p-date))))
    (testing "DECISION (a)/(b): an untyped scalar keeps the id it had"
      (is (= "plain" (:b p-plain)))
      (is (= "0bd2f18591cc3ac6868db38a923b3e11b8a2a7770ff759934171b29646c73c09" (:id p-plain))))
    (testing "a typed literal is not the same node as the plain string, and key order does not matter"
      (is (not= (:id p-date) (db/proposition-id h {:r "demo/nace" :a 'ana :b "2026-11-30" :context "demo"})))
      (is (= (:id p-date) (db/proposition-id h {:r "demo/nace" :a 'ana :b {:datatype "xsd:date" :literal "2026-11-30"} :context "demo"}))))
    (testing "a bad form is :graph/bad-literal, not :db/invalid-node"
      (is (= {:type :graph/bad-literal :datatype "xsd:date" :lexical "30/11/2026"}
             (error-of #(db/transact (db/empty-db) h [{:op :assert :r "nace" :a 'ana :b {:literal "30/11/2026" :datatype "xsd:date"}}])))))
    (testing "ref: endpoint-ref stays nil, node-id writes it the RDF way"
      (is (nil? (ref/endpoint-ref date)))
      (is (= "lit:\"2026-11-30\"^^xsd:date" (ref/node-id date)))
      (is (= "lit:\"2026-11-30\"^^xsd:date" (ref/node-id {:datatype "xsd:date" :literal "2026-11-30"})))
      (is (= "lit:\"creador\"@es" (ref/node-id es)))
      (is (= "lit:\"plain\"" (ref/node-id "plain"))))))
