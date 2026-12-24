(ns kimun.declaration.helpers-test
  "Tests for shared `defn`/`fn?` helpers across governed declaration contexts
   and optional `def-type`, `type-of`, `def-plugin`, and `def-command` forms in
   `kimun.declaration.core`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.declaration.core :as declare]
            [kimun.doc-generator.interface.doc-generator :as generate]
            [kimun.source-reading.interface.reading :as reading]))

(def lib-file
  {:file "kimun/base.clj"
   :text "(ns lib.base)
(relation isa \"A is B.\")
(def scalar-const 42)
(defn- priv-fmt [s] (str \"norm.\" s))
(defn mk-term [s] (symbol (priv-fmt s)))
(def fn-val (fn [s] (symbol (str \"fn.\" s))))"})

(deftest shared-fn-helpers-work-via-refer-and-as
  (let [consumer {:file "kimun/app.clj"
                  :text "(ns app.core
  (:require [lib.base :refer [isa mk-term fn-val]]
            [lib.base :as lb]))
(relation uses \"A uses B.\")
(isa (mk-term \"auth\") Service)
(isa (lb/mk-term \"db\") Service)
(uses (fn-val \"cache\") (lb/fn-val \"redis\"))
(doseq [t (map mk-term [\"a\" \"b\"])]
  (uses t Component))"}
        res (declare/read-project [lib-file consumer])
        app (second res)]
    (is (= [{:term "norm.auth"} {:term "norm.db"} {:term "fn.cache"} {:term "norm.a"} {:term "norm.b"}]
           (mapv :a (:propositions app))))
    (is (= {:term "fn.redis"} (:b (nth (:propositions app) 2))))
    (is (= ["lib.base/isa" "lib.base/isa" "app.core/uses" "app.core/uses" "app.core/uses"]
           (mapv :r (:propositions app))))))

(deftest helper-only-context-and-private-or-missing-errors
  (testing "a helper-only file with zero relations can be required"
    (let [helpers-only {:file "kimun/helpers.clj"
                        :text "(ns lib.helpers)\n(defn slug [s] (symbol (str \"slug-\" s)))"}
          user {:file "kimun/use.clj"
                :text "(ns use.ctx (:require [lib.helpers :refer [slug]] [lib.helpers :as h]))\n(relation tag \"A has B\")\n(tag (slug \"x\") (h/slug \"y\"))"}
          res (declare/read-project [helpers-only user])]
      (is (= [{:term "slug-x"} {:term "slug-y"}]
             ((juxt :a :b) (first (:propositions (second res))))))))
  (testing "private defn-, non-fn def, unknown helper, and non-reexport raise expected errors"
    (let [fail-type (fn [files]
                      (try (declare/read-project files) nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e))))]
      (is (= :declare/unknown-relation (:type (fail-type [lib-file {:file "k/b.clj" :text "(ns b (:require [lib.base :refer [priv-fmt]]))"}]))))
      (is (= :declare/unknown-relation (:type (fail-type [lib-file {:file "k/b.clj" :text "(ns b (:require [lib.base :refer [scalar-const]]))"}]))))
      (is (= :declare/unknown-relation (:type (fail-type [lib-file {:file "k/b.clj" :text "(ns b (:require [lib.base :refer [missing]]))"}]))))
      (is (= :declare/unresolved (:type (fail-type [lib-file {:file "k/b.clj" :text "(ns b (:require [lib.base :as lb]))\n(lb/priv-fmt \"x\")"}]))))
      (is (= :declare/unknown-relation
             (:type (fail-type [lib-file
                                {:file "k/mid.clj" :text "(ns mid (:require [lib.base :refer [mk-term]]))"}
                                {:file "k/leaf.clj" :text "(ns leaf (:require [mid :refer [mk-term]]))"}])))))))

(deftest shared-helpers-work-in-reading-and-generated-recipes
  (let [reader-file {:file "kimun/readers.clj"
                     :text "(ns app.readers (:require [lib.base :refer [isa mk-term]]))\n(reading (files \"docs/*.md\") (fn [doc] (isa (mk-term (get (:front doc) \"id\")) Doc)))"}
        gen-file {:file "kimun/gen.clj"
                  :text "(ns app.gen (:require [lib.base :refer [mk-term]]))\n(generated \"out/summary.md\" (fn [_ask] (str \"term=\" (mk-term \"ok\"))))"}
        results (declare/read-project [lib-file reader-file gen-file])
        read-out (reading/run (declare/readers results) ["docs/a.md"]
                              {:read-now (constantly "---\nid: alpha\n---\n# Body\n")})
        gen-out (generate/preview host/host (declare/recipes results)
                                  {:propositions [] :paths [] :read-now (constantly nil)})]
    (is (= [{:term "norm.alpha"}] (mapv :a (:emitted read-out))))
    (is (= "term=norm.ok" (:text (first gen-out))))))

(deftest governed-types-plugins-and-commands-in-declare
  (let [src "(ns app.gov)
(relation supports \"A supports B.\")
(def-type TaskDoc {:kind :markdown :required-keys [\"id\"] :sections [\"Goal\"]})
(def-plugin audit {:doc \"Audit plugin\" :version \"1.0\"})
(defn status [args opts ctx] {:ok true :cmd :status :args args})
(def-command audit status {:doc \"Run status\"} status)
(def-command audit check {:doc \"Run audit\" :read-only true} (fn [args opts ctx] {:ok true :args args}))
(def-command audit/summary {:doc \"Summary\"} (fn [ctx] {:summary true}))
(def-command audit spec-only {:doc \"Descriptor only\"})
(supports (type-of (files \"desk/tasks/task-*.md\") TaskDoc) owner-2026)"
        r (declare/read-declarations src "gov.clj")]
    (is (= {:kind :markdown :required-keys ["id"] :sections ["Goal"]}
           (get-in r [:types "TaskDoc" :spec])))
    (is (= 1 (count (:type-bindings r))))
    (is (= :files (get-in r [:type-bindings 0 :kind])))
    (is (= "isa" (get-in r [:propositions 0 :r])))
    (is (= "app.gov/supports" (get-in r [:propositions 1 :r])))
    (is (= "Audit plugin" (get-in r [:plugins "audit" :spec :doc])))
    (is (= #{"audit/status" "audit/check" "audit/summary" "audit/spec-only"} (set (keys (:commands r)))))
    (is (nil? (get-in r [:commands "audit/check" :spec :handler])) "handler functions stay in metadata")
    (let [hs (declare/command-handlers [r])]
      (is (= {:ok true :cmd :status :args ["s"]} ((get hs "audit/status") ["s"] {} {})))
      (is (= {:ok true :args ["x"]} ((get hs "audit/check") ["x"] {} {})))
      (is (= {:summary true} ((get hs "audit/summary") {})))
      (is (nil? (get hs "audit/spec-only")))))
  (testing "existing declarations without governed vocabulary keep output keys clean"
    (let [plain (declare/read-declarations "(ns plain)\n(relation r \"d\")\n(r a b)" "p.clj")]
      (is (= #{:context :relations :propositions :generated :readings} (set (keys plain))))))
  (testing "invalid def-type, def-plugin, def-command report :declare/bad-* with file and line"
    (doseq [[text expected-type line]
            [["(ns p)\n(def-type T {:min-length -5})" :declare/bad-type 2]
             ["(ns p)\n(def-plugin P {:doc \"\"})" :declare/bad-plugin 2]
             ["(ns p)\n(def-command P c {:handler :nope})" :declare/bad-command 2]]]
      (let [d (try (declare/read-declarations text "bad.clj") nil
                   (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= [expected-type "bad.clj" line] ((juxt :type :file :line) d)) text)))))
