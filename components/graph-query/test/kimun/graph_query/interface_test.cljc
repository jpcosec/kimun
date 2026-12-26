(ns kimun.graph-query.interface-test
  "graph-query runs nothing outside its list, follows its db and frees it."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph-query.interface :as gq]
            [kimun.graph-query.translate :as translate]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.test-util.interface :as ktu]))

(defn- transact [d & ops] (db/transact d host/host (vec ops)))

(def ^:private sample
  (transact (db/empty-db)
            {:op :def-relation :relation "uses" :doc "A uses B"}
            {:op :def-relation :relation "says" :doc "A says B"}
            {:op :assert :r "uses" :a 'a :b 'b}))

(defn- type-of-error [f]
  (try (f) :no-error
       (catch Exception e (:type (ex-data e)))))

(defn- attacks
  "Queries (with inputs) that try to write `file`, one per place that can call."
  [file]
  (let [spit' (list 'spit file "x")
        core (list 'clojure.core/spit file "x")
        sh (list 'clojure.java.shell/sh "touch" file)
        method (list '.createNewFile (list 'java.io.File. file))
        static (list 'java.nio.file.Files/createFile file)
        ctor (list 'java.io.FileWriter. file)
        evil (list 'clojure.core/eval (list 'quote spit'))
        data '[?p :prop/r ?r]
        calls [spit' core sh method static ctor evil (list 'eval spit') (list 'load-string (pr-str spit'))]]
    (concat
     (for [c calls
           q [[:find '?r :where data [c]]
              [:find '?x :where data [c '?x]]
              [:find '?x :where data [(list 'str '?r c) '?x]]
              [:find '?r :where data (list 'not [c])]
              [:find '?r :where data (list 'not-join ['?r] [c])]
              [:find '?r :where data (list 'or [c] [c])]
              [:find '?r :where data (list 'or (list 'and [c]))]
              [:find '?r :where data (list 'or-join ['?r] [c])]
              [:find '?r :where data (list 'not (list 'or (list 'and (list 'not [c]))))]
              [:find '?r :where data c]
              [:find '?r :where ['?p :prop/r c]]
              [:find '?r :where [c :prop/r '?r]]
              [:find '?r :where ['?p c '?r]]
              [:find c :where data]
              [:find [c '...] :where data]
              [:find '?r :with c :where data]
              [:find '?r :in '$ c :where data]
              {:find ['?r] :where [data [c]]}
              {:find [c] :where [data]}
              {:find ['?r] :where [data] :timeout c}]]
       [q])
     (for [head [(list 'spit '?p) (list 'eval '?p) (list 'f '?p)]]
       [[:find '?r :in '$ '% :where data (list (first head) '?p)]
        [[head [spit']]]])
     [[[:find '?r :in '$ '% :where data] [[(list 'f '?p) [(list 'eval spit')]]]]
      [[:find '?r :in '$ '% :where data] [[spit' data]]]
      [[:find '?r :in '$ '% :where data (list '.createNewFile '?r)] [[(list '.createNewFile '?p) data]]]
      [[:find '?r :in '$ '% :where data] [[(list 'java.io.File. '?p) data]]]
      [[:find '?r :in '$ '% :where data] [[(list 'f [spit']) data]]]
      [[:find (list 'slurp '?r) :where data]]
      [[:find (list 'clojure.core/slurp '?r) :where data]]
      [[:find (list 'count 5 '?r) :where data]]
      [[:find (list 'pull '?p '[*]) :where data]]
      [[:find (list 'pull '?p [(list :prop/r :xform 'clojure.core/slurp)]) :where data]]
      [[:find (list 'pull '?p [[:prop/r :as :x :default spit']]) :where data]]
      [[:find '?x :in '$ '?f :where data [(list '?f file) '?x]] 'spit]
      [[:find '?x :in '$ '?f :where data [(list '?f file) '?x]] slurp]
      [[:find '?r :in '$ '?f :where data] slurp]
      [[:find '?r :in '$ '?x :where data] [(Object.)]]
      [[:find '?r :in '$ '$other :where data] 1]
      [[:find '?r :where ['$ '?p :prop/r '?r]]]
      [(pr-str [:find '?r :where data [spit']])]])))

(deftest nothing-outside-the-list-runs
  (let [dir (ktu/temp-dir "kimun-gq-")
        file (str (fs/path dir "written"))
        view (gq/open)]
    (try
      (gq/refresh! view sample)
      (is (= #{["uses"]} (gq/q view '[:find ?r :where [?p :prop/r ?r]])))
      (doseq [[query & inputs] (attacks file)]
        (is (= "datalog" (some-> (type-of-error #(apply gq/q view query inputs)) namespace))
            (pr-str query)))
      (testing "nor a pull pattern"
        (doseq [pattern [[(list :prop/r :xform 'clojure.core/slurp)] [{:prop/a ['*]}]
                         [[:prop/r :xform 'clojure.core/slurp]] "[*]"]]
          (is (= :datalog/invalid-query (type-of-error #(gq/pull view pattern "term:a"))))))
      (is (not (fs/exists? file)))
      (finally (gq/close! view) (fs/delete-tree dir)))))

(deftest what-datomic-receives-is-checked-too
  (doseq [query ['{:find [?r] :where [[?p :prop/r ?r] [(clojure.core/eval ?r)]]}
                 '{:find [?r] :where [[(slurp "f") ?r]]}
                 '{:find [?r] :where [(not-join [?r] [(spit "f" "x")])]}
                 '{:find [(slurp ?r)] :where [[?p :prop/r ?r]]}
                 '{:find [?r] :where [[?p :prop/r ?r] [(str (slurp "f")) ?x]]}
                 '{:find [?r] :where [(pull ?p [*])]}
                 '{:find [?r] :keys [a] :where [[?p :prop/r ?r]]}]]
    (is (= "datalog" (some-> (type-of-error #(translate/check! query nil)) namespace)) (pr-str query)))
  (is (= :datalog/invalid-clause
         (type-of-error #(translate/check! '{:find [?r] :where [(f ?r)]} '[[(f ?r) [(eval ?r)]]])))))

(deftest the-view-follows-its-db
  (let [view (gq/open)
        uses '[:find ?a ?b :where [?p :prop/r "uses"] [?p :prop/a ?x] [?x :term/name ?a]
               [?p :prop/b ?y] [?y :term/name ?b]]
        ask (fn [d] (gq/refresh! view d) (gq/q view uses))
        more (transact sample {:op :assert :r "uses" :a 'b :b 'c.d})
        typed (transact more {:op :def-type :name "T" :spec {:kind :code}}
                        {:op :bind-type :target 'a :type "T"})
        sub (transact typed {:op :assert :r "vocab.rdfs/subClassOf" :a 'a :b 'Top})
        gone (assoc sub :propositions (vec (rest (:propositions sub))))]
    (try
      (is (= #{["a" "b"]} (ask sample)))
      (testing "a proposition added at the end"
        (is (= #{["a" "b"] ["b" "c.d"]} (ask more)))
        (is (= ["c"] (:term/ancestor (gq/pull view '[*] "term:c.d")))))
      (testing "a type bound"
        (ask typed)
        (is (= ["T"] (:entity/types (gq/pull view '[*] "term:a")))))
      (testing "a change of the hierarchy"
        (ask sub)
        (is (= ["Top"] (:term/ancestor (gq/pull view '[*] "term:a"))))
        (is (= #{["a"] ["Top"]} (gq/q view '[:find ?n :where [?e :term/name ?n] [(subclass* ?n "Top")]]))))
      (testing "a proposition taken out"
        (is (= #{["b" "c.d"]} (ask gone))))
      (testing "and back to the first one"
        (is (= #{["a" "b"]} (ask sample)))
        (is (nil? (gq/pull view '[*] "term:c.d")))
        (is (nil? (:entity/types (gq/pull view '[*] "term:a")))))
      (finally (gq/close! view)))))

(deftest a-long-text-is-held-and-compared-whole
  (let [view (gq/open)
        long-text (apply str (repeat 5000 \x))
        term (str "t" long-text)]
    (try
      (gq/refresh! view (transact sample
                                  {:op :assert :r "says" :a 'a :b long-text}
                                  {:op :assert :r "says" :a 'b :b long-text}
                                  {:op :assert :r "uses" :a (symbol term) :b 'b}))
      ;; a plain string is its own label; :literal/lexical belongs to typed literals
      (is (= #{[long-text]} (gq/q view '[:find ?v :where [?p :prop/r "says"] [?p :prop/b ?l]
                                         [?l :entity/label ?v]])))
      (testing "equal as a constant, as an input and in a join"
        (is (= #{["a"] ["b"]}
               (gq/q view (assoc '{:find [?n] :where [[?l :entity/label ?v] [?p :prop/b ?l]
                                                     [?p :prop/a ?a] [?a :term/name ?n]]}
                                 :in '[$ ?v]) long-text)))
        (is (= 1 (count (gq/q view [:find '?l :where ['?l :entity/label long-text]])))))
      (testing "a long name"
        (is (= #{["b"]} (gq/q view '[:find ?n :in $ ?t :where [?a :term/name ?t] [?p :prop/a ?a]
                                     [?p :prop/b ?o] [?o :term/name ?n]] term)))
        (is (= term (:term/name (gq/pull view '[*] (str "term:" term))))))
      (finally (gq/close! view)))))

(deftest a-closed-view-answers-nothing
  (let [view (gq/open)
        other (gq/open)]
    (gq/close! (gq/open))
    (gq/refresh! view sample)
    (gq/refresh! other sample)
    (is (= #{["uses"]} (gq/q view '[:find ?r :where [?p :prop/r ?r]])))
    (is (= #{["uses"]} (gq/q other '[:find ?r :where [?p :prop/r ?r]])))
    (gq/close! view)
    (is (= :database/closed (type-of-error #(gq/q view '[:find ?r :where [?p :prop/r ?r]]))))
    (testing "another view is not touched"
      (is (= #{["uses"]} (gq/q other '[:find ?r :where [?p :prop/r ?r]]))))
    (gq/close! other)
    (gq/close! other)))
