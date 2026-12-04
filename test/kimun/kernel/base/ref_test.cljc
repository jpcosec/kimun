(ns kimun.kernel.base.ref-test
  "Tests for `kimun.kernel.base.ref`: parse, render and label of the eight
   reference kinds (docs/v2/drafts/diseno-vistas-y-grafo.md §3.1) and their
   round trip."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [kimun.kernel.base.ref :as ref]
            [kimun.kernel.base.test-util :refer [defspec]]))

(def table
  "Canonical string → parsed map, one row per kind (two for anchors)."
  [["RingZeroNamespace" {:kind :term :name "RingZeroNamespace"}]
   ["UI.view" {:kind :term :name "UI.view"}]
   ["at:src/kimun/kernel/graph/db.cljc#[{:ns \"kimun.kernel.graph.db\"}]"
    {:kind :anchor :path "src/kimun/kernel/graph/db.cljc" :locator [{:ns "kimun.kernel.graph.db"}]}]
   ["at:docs/api.md#[[\"Auth\"] {:type :paragraph, :n 1}]"
    {:kind :anchor :path "docs/api.md" :locator [["Auth"] {:type :paragraph :n 1}]}]
   ["at:README.md" {:kind :anchor :path "README.md" :locator []}]
   ["doc:README.md" {:kind :doc :path "README.md"}]
   ["files:src/**/*.cljc" {:kind :files :pattern "src/**/*.cljc"}]
   ["generated:docs/guia.md" {:kind :generated :path "docs/guia.md"}]
   ["prop:ab12cd34ef56" {:kind :proposition :id "ab12cd34ef56"}]
   ["rel:requires-ns" {:kind :relation :name "requires-ns"}]
   ["view:arquitectura" {:kind :view :name "arquitectura"}]])

(deftest parse-and-render-every-kind
  (doseq [[s m] table]
    (testing s
      (is (= m (ref/parse s)))
      (is (= s (ref/render m))))))

(deftest term-prefix-is-optional-and-dropped
  (is (= {:kind :term :name "UI.view"} (ref/parse "term:UI.view")))
  (is (= "UI.view" (ref/render (ref/parse "term:UI.view"))))
  (testing "a term whose bare name looks like another kind keeps the prefix"
    (is (= {:kind :term :name "at:x"} (ref/parse "term:at:x")))
    (is (= "term:at:x" (ref/render {:kind :term :name "at:x"})))))

(deftest namespaced-terms-parse-render-and-preserve-prefixes
  (is (= {:kind :term :ns "dcterms" :name "creator"} (ref/parse "dcterms:creator")))
  (is (= "dcterms:creator" (ref/render {:kind :term :ns "dcterms" :name "creator"})))
  (is (= "kimun:RingZeroNamespace" (ref/label (ref/parse "kimun:RingZeroNamespace"))))
  (testing "built-in ref prefixes win over ns:name"
    (is (= :anchor (:kind (ref/parse "at:README.md"))))
    (is (= :relation (:kind (ref/parse "rel:requires-ns"))))
    (is (= :proposition (:kind (ref/parse "prop:abc123")))))
  (testing "invalid namespace syntax stays bare term and round-trips cleanly"
    (is (= {:kind :term :name "BadNs:Foo"} (ref/parse "BadNs:Foo")))
    (is (= {:kind :term :name "a:b"} (ref/parse "term:a:b")))
    (is (= "term:a:b" (ref/render {:kind :term :name "a:b"})))))

(deftest invalid-references-raise
  (doseq [bad ["" "  " "at:" "doc:" "rel:" "at:a.md#[unclosed" nil]]
    (is (= :ref/invalid
           (try (ref/parse bad) nil (catch Exception e (:type (ex-data e)))))
        (pr-str bad)))
  (is (= :ref/invalid
         (try (ref/render {:kind :bogus :name "x"}) nil (catch Exception e (:type (ex-data e)))))))

(deftest labels
  (is (= "src/kimun/kernel/graph/db.cljc [{:ns \"kimun.kernel.graph.db\"}]"
         (ref/label (ref/parse "at:src/kimun/kernel/graph/db.cljc#[{:ns \"kimun.kernel.graph.db\"}]"))))
  (is (= "README.md" (ref/label (ref/parse "at:README.md"))))
  (is (= "ab12cd34ef" (ref/label (ref/parse "prop:ab12cd34ef56"))))
  (is (= "arquitectura" (ref/label (ref/parse "view:arquitectura")))))

(def ^:private gen-name
  "Non-blank names without `#[` (where an anchor path would end)."
  (gen/fmap #(apply str %) (gen/not-empty (gen/vector (gen/elements "abcz.:/-_* 9") 1 12))))

(def ^:private gen-ref
  "Any well-formed reference map."
  (gen/one-of
   [(gen/fmap (fn [n] {:kind :term :name n}) (gen/such-that #(not= "" (str/trim %)) gen-name))
    (gen/fmap (fn [[p loc]] {:kind :anchor :path p :locator loc})
              (gen/tuple (gen/such-that #(not= "" (str/trim %)) gen-name)
                         (gen/vector (gen/one-of [gen/string-alphanumeric
                                                  (gen/vector gen/string-alphanumeric 0 2)
                                                  (gen/map (gen/elements [:ns :defn :type :n]) gen/small-integer)])
                                     0 3)))
    (gen/fmap (fn [[k v]] {:kind k ({:doc :path :files :pattern :generated :path
                                     :proposition :id :relation :name :view :name} k) v})
              (gen/tuple (gen/elements [:doc :files :generated :proposition :relation :view])
                         (gen/such-that #(not= "" (str/trim %)) gen-name)))]))

(defspec parse-render-round-trip 300
  (prop/for-all [m gen-ref]
    (let [s (ref/render m)]
      (and (= m (ref/parse s))
           (= s (ref/render (ref/parse s)))))))
