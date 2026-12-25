(ns kimun.declaration.project-test
  "A set of declaration files whose contexts require each other
   (docs/v2/drafts/diseno-evaluar.md §9, cut 3a): imports with `:refer` and
   `:as`, the relation belonging to the context that defines it, dependency
   order, and every declared error with file and line."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.declaration.core :as declare]))

(def a-file {:file "kimun/a.clj" :text "(ns a)\n(relation isa \"A is of class B.\")\n(relation anchors \"A is in B.\")\n(def z 5)\n(isa own Thing)"})

(def c-file {:file "kimun/c.clj" :text "(ns c (:require a))\n(relation isa \"another sense of isa\")\n(relation rel \"A relates to B.\")"})

(def b-file {:file "kimun/b.clj"
             :text "(ns b\n  (:require [a :refer [isa anchors]]\n            [c :as c]))\n(relation mine \"own\")\n(isa x Y)\n(c/isa x Y)\n(c/rel x (isa x Y))\n(mine x z)"})

(defn- by-file [results] (into {} (map (juxt :file identity)) results))

(defn- failure [files]
  (try (declare/read-project files) nil
       (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))

(deftest requires-with-refer-and-as-bring-relations
  (let [r (by-file (declare/read-project [b-file a-file c-file]))
        b (get r "kimun/b.clj")]
    (is (= ["kimun/b.clj" "kimun/a.clj" "kimun/c.clj"] (mapv :file (declare/read-project [b-file a-file c-file]))) "results in input order")
    (is (= {"mine" {:doc "own" :kind :property :how :declared :by nil}} (:relations b)) ":relations are the ones the file defines, not the imported")
    (is (= ["a/isa" "c/isa" "c/rel" "b/mine"] (mapv :r (:propositions b))))
    (is (= ["b" "b" "b" "b"] (mapv :context (:propositions b))) ":context is the context that writes the proposition")
    (is (= {:term "z"} (:b (last (:propositions b)))) "z is a term here: the def of context a is not shared")
    (is (= "a/isa" (:r (first (:propositions (get r "kimun/a.clj"))))) "a relation used by its own context is qualified by it")))

(deftest the-same-relation-name-in-two-contexts-is-two-relations
  (let [props (:propositions (get (by-file (declare/read-project [b-file a-file c-file])) "kimun/b.clj"))
        [p q] props]
    (is (= [(:a p) (:b p)] [(:a q) (:b q)]) "same arguments")
    (is (= ["a/isa" "c/isa"] [(:r p) (:r q)]))
    (is (not= (:id p) (:id q)) "the defining context enters the id")))

(deftest dependency-order-does-not-depend-on-the-input-order
  (let [d {:file "kimun/d.clj" :text "(ns d (:require [b :refer [mine]] [a :refer [isa]]))\n(mine k l)\n(isa k l)"}
        expected (by-file (declare/read-project [a-file c-file b-file d]))]
    (doseq [order [[d b-file c-file a-file] [b-file d a-file c-file] [c-file d a-file b-file]]]
      (is (= expected (by-file (declare/read-project order))) (str (mapv :file order))))
    (is (= ["b/mine" "a/isa"] (mapv :r (:propositions (get expected "kimun/d.clj")))))))

(deftest a-required-context-is-evaluated-once
  (let [calls (atom [])
        real @#'declare/evaluate-file]
    (with-redefs [declare/evaluate-file (fn [host text file & more] (swap! calls conj file) (apply real host text file more))]
      (declare/read-project [b-file a-file c-file]))
    (is (= 1 (count (filter #{"kimun/a.clj"} @calls))) "a is required by b and by c")
    (is (= 3 (count @calls)))))

(deftest only-relations-are-shared
  (testing "the def of another context is not a relation to refer"
    (let [f (failure [a-file {:file "kimun/b.clj" :text "(ns b (:require [a :refer [z]]))"}])]
      (is (= [:declare/unknown-relation "kimun/b.clj" 1] ((juxt :type :file :line) f)))))
  (testing "nor does it resolve through an alias"
    (let [f (failure [a-file {:file "kimun/b.clj" :text "(ns b (:require [a :as a]))\n(a/z x y)"}])]
      (is (= [:declare/unresolved "kimun/b.clj" 2] ((juxt :type :file :line) f)))))
  (testing "a relation the context only imported is not its own"
    (let [f (failure [a-file c-file {:file "kimun/b.clj" :text "(ns b (:require [c :refer [anchors]]))"}])]
      (is (= :declare/unknown-relation (:type f))))))

(deftest every-error-of-a-set-names-file-and-line
  (testing "unknown context, at the line of the libspec"
    (let [f (failure [a-file {:file "kimun/b.clj" :text "(ns b\n  (:require [a]\n            [nope :as n]))"}])]
      (is (= [:declare/unknown-context "kimun/b.clj" 3] ((juxt :type :file :line) f)))
      (is (re-find #"^kimun/b\.clj:3: " (:message f)))))
  (testing "unknown relation, at the line of the libspec"
    (let [f (failure [a-file {:file "kimun/b.clj" :text "(ns b\n  (:require\n            [a :refer [isa nada]]))"}])]
      (is (= [:declare/unknown-relation "kimun/b.clj" 3] ((juxt :type :file :line) f)))))
  (testing "a cycle, at the ns of the file where it is detected"
    (let [f (failure [{:file "kimun/x.clj" :text "\n(ns x (:require y))"} {:file "kimun/y.clj" :text "(ns y (:require [z]))"} {:file "kimun/z.clj" :text "(ns z (:require x))"}])]
      (is (= [:declare/require-cycle "kimun/x.clj" 2 ["x" "y" "z" "x"]] ((juxt :type :file :line :cycle) f))))
    (is (= :declare/require-cycle (:type (failure [{:file "s.clj" :text "(ns s (:require s))"}]))) "a context requiring itself"))
  (testing "two files with the same context, at the second"
    (let [f (failure [{:file "kimun/p.clj" :text "(ns same)"} {:file "kimun/q.clj" :text "\n\n(ns same)"}])]
      (is (= [:declare/duplicate-context "kimun/q.clj" 3 "kimun/p.clj"] ((juxt :type :file :line :other) f)))))
  (testing "every other form of requiring is an ns-clauses error"
    (doseq [t ["(ns b (:require [\"x.js\" :as x]))" "(ns b (:require [a :refer :all]))" "(ns b (:require [a :refer [isa] :rename {isa i}]))"
               "(ns b (:require [a :as]))" "(ns b (:require (a b)))" "(ns b (:require a.b/c))" "(ns b (:use a))" "(ns b (:import java.io.File))"
               "(ns b (:refer-clojure :only []))"]]
      (let [f (failure [a-file {:file "kimun/b.clj" :text (str "\n" t)}])]
        (is (= [:declare/ns-clauses "kimun/b.clj" 2] ((juxt :type :file :line) f)) t)))))

(deftest evaluation-stays-pinned-to-its-own-namespace
  (let [in-other (binding [*ns* (create-ns 'some.other.ns)] (declare/read-project [b-file a-file c-file]))]
    (is (= (declare/read-project [b-file a-file c-file]) in-other))
    (is (= 4 (count (:propositions (first in-other)))))))

(deftest eval-cache-and-affected-evaluation-skip-unrelated-files
  (let [leaf-file {:file "kimun/leaf.clj" :text "(ns leaf)\n(relation note \"A note.\")\n(note x \"v1\")"}
        leaf-v2 {:file "kimun/leaf.clj" :text "(ns leaf)\n(relation note \"A note.\")\n(note x \"v1\")\n(note x \"v2\")"}
        cache (atom {})
        calls (atom [])
        real @#'declare/evaluate-file]
    (with-redefs [declare/evaluate-file (fn [host text file & more] (swap! calls conj file) (apply real host text file more))]
      (declare/read-project host/host [a-file c-file b-file leaf-file] {:eval-cache cache})
      (is (= 4 (count @calls)))
      (reset! calls [])
      (let [{:keys [results affected-files]}
            (declare/read-project-affected host/host [a-file c-file b-file leaf-v2] ["kimun/leaf.clj"] {:eval-cache cache})]
        (is (= ["kimun/leaf.clj"] @calls) "only the changed leaf file is evaluated")
        (is (= #{"kimun/leaf.clj"} affected-files))
        (is (= 2 (count (:propositions (first results)))))))))

(deftest local-decl-graph-validates-neighborhood-without-unrelated-files
  (let [leaf {:file "kimun/leaf.clj" :text "(ns leaf)\n(relation note \"A note.\")\n(note x \"v1\")"}
        gen1 {:file "kimun/g1.clj" :text "(ns g1)\n(generated \"out/a.md\" (fn [_] \"a\"))"}
        sn1 {:file "kimun/sn1.clj" :text "(ns sn1)\n(store-namespace demo {:iri \"https://example.org/demo\"})"}
        graph (declare/build-decl-graph host/host [a-file c-file b-file leaf gen1 sn1] {})
        calls (atom [])
        real @#'declare/evaluate-file]
    (with-redefs [declare/evaluate-file (fn [host text file & more] (swap! calls conj file) (apply real host text file more))]
      (testing "adding a proposition to a parent context evaluates ONLY that file (no downstream, no siblings)"
        (reset! calls [])
        (let [res (declare/validate-file-in-graph host/host graph "kimun/a.clj"
                                                  (str (:text a-file) "\n(isa extra Thing)") {})]
          (is (= ["kimun/a.clj"] @calls))
          (is (= #{"kimun/a.clj"} (:affected-files res)))
          (is (= 2 (count (:propositions (:after res)))))))
      (testing "adding a proposition to a leaf evaluates ONLY that leaf"
        (reset! calls [])
        (let [res (declare/validate-file-in-graph host/host graph "kimun/leaf.clj"
                                                  (str (:text leaf) "\n(note x \"v2\")") {})]
          (is (= ["kimun/leaf.clj"] @calls))
          (is (= 2 (count (:propositions (:after res))))))))
    (testing "graph checks duplicate-context, unknown-context, require-cycle, duplicate-namespace, generated-conflict, and broken relations"
      (is (= :declare/duplicate-context
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/new.clj" "(ns a)\n" {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e))))))
      (is (= :declare/unknown-context
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/new.clj" "(ns n (:require missing))\n" {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e))))))
      (is (= :declare/require-cycle
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/a.clj" "(ns a (:require b))\n(relation isa \"A is of class B.\")\n" {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e))))))
      (is (= :declare/duplicate-namespace
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/new.clj" "(ns n)\n(store-namespace demo2 {:iri \"https://example.org/2\"})\n" {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e))))))
      (is (= :declare/generated-conflict
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/new.clj" "(ns n)\n(generated \"out/a.md\" (fn [_] \"b\"))\n" {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e))))))
      (is (= :declare/relation-redefined
             (:type (try (declare/validate-file-in-graph host/host graph "kimun/a.clj" (str (:text a-file) "\n(relation isa \"conflict\")") {})
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))

(deftest the-caller-supplies-the-queries-a-file-sees
  (let [src [{:file "c.clj" :text "(ns c)\n(def-plugin p {})\n(def-command p ask {} (fn [_] [(terms) (q {}) (d-q [:find ?e :where [?e :a]]) (d-pull [:a] 1)]))"}]
        ask (fn [results] ((get (declare/command-handlers results) "p/ask") {}))
        fns (fn [who] {'terms (fn [] [who]) 'q (fn [& _] [:q who]) 'd-q (fn [& _] [:d-q who]) 'd-pull (fn [_ _] [:d-pull who])})
        cache (atom {})]
    (testing "without them each query answers from the file alone"
      (is (= [[] [] #{} nil] (ask (declare/read-project host/host src {:eval-cache cache})))))
    (testing "with them the handler calls those of its own caller, whatever the cache holds"
      (doseq [who ["one" "two"]]
        (is (= [[who] [:q who] [:d-q who] [:d-pull who]]
               (ask (declare/read-project host/host src {:eval-cache cache :query-fns (fns who)}))))))
    (testing "and the cache still holds only the evaluation without them"
      (is (= 1 (count (filter #(= "c.clj" (first %)) (keys @cache)))))
      (is (= [[] [] #{} nil] (ask (declare/read-project host/host src {:eval-cache cache})))))))

(deftest a-query-takes-bare-names-and-datalog
  (let [src [{:file "c.clj" :text "(ns c)\n(relation dep \"D.\")\n(def-plugin p {})\n(def-command p ask {} (fn [{:keys [r]}] [(q {:r dep :requires [other.ctx]}) (q {:r r}) (d-q [:find ?e :in $ % :where (up ?e)] [[(up ?e) [?e :a]]])]))"}]
        results (declare/read-project host/host src {:query-fns {'q vector 'd-q vector}})]
    (is (= '[[{:r dep :requires [other.ctx]}] [{:r "x"}] [[:find ?e :in $ % :where (up ?e)] [[(up ?e) [?e :a]]]]]
           ((get (declare/command-handlers results) "p/ask") {:r "x"})))))

(defn- failed-at [sources]
  (try (declare/read-project host/host sources) nil
       (catch clojure.lang.ExceptionInfo e (select-keys (ex-data e) [:type :file :line]))))

(deftest what-an-imported-helper-declares-belongs-to-its-caller
  (let [base {:file "base.clj" :text "(ns base)\n(relation label \"L.\" {:kind :datatype})\n(defn named [x s] (label x s))\n(defn typed-as [x] (def-type Thing {:kind :term}) (type-of x Thing))"}
        app (fn [body] {:file "app.clj" :text (str "(ns app {:by \"ana\"} (:require [base :as b]))\n" body)})
        [in-base in-app] (declare/read-project host/host [base (app "(doseq [x ['a 'b]]\n  (b/named x \"n\"))\n(b/typed-as 'a)")])
        where (juxt :context :by (comp (juxt :file :line) :at))]
    (testing "at the line of the top-level form that calls it, said by the caller"
      (is (= [["app" "ana" ["app.clj" 2]] ["app" "ana" ["app.clj" 2]] ["app" "ana" ["app.clj" 4]]]
             (mapv where (:propositions in-app))))
      (is (= [["app" "ana" ["app.clj" 4]]] (mapv where (vals (:types in-app))) (mapv where (:type-bindings in-app)))))
    (testing "and nothing is left in the file that defines it"
      (is (= [[] nil] [(:propositions in-base) (:types in-base)])))
    (testing "an invalid one points at the call"
      (is (= {:type :graph/bad-object-kind :file "app.clj" :line 3}
             (failed-at [base (app "\n(b/named 'a 'not-a-literal)")]))))))

(deftest a-declaration-does-not-query-while-it-loads
  (doseq [query ["(q {})" "(d-q [:find ?e :where [?e :a]])" "(d-pull [:a] 1)" "(terms)" "(relations)" "(def names (summary))"]]
    (testing query
      (is (= {:type :declare/query-at-load :file "c.clj" :line 2} (failed-at [{:file "c.clj" :text (str "(ns c)\n" query)}])))))
  (testing "nor through a helper of another file"
    (is (= {:type :declare/query-at-load :file "app.clj" :line 2}
           (failed-at [{:file "base.clj" :text "(ns base)\n(defn all [] (terms))"}
                     {:file "app.clj" :text "(ns app (:require [base :as b]))\n(b/all)"}])))))
