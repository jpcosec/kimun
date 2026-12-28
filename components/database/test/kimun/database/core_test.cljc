(ns kimun.database.core-test
  "Tests of the database: publications, history, speculation and limits."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.database.core :as core]))

(defn- mem
  "A new in-memory database."
  []
  (database/open {:storage-dir :mem :project (str "test-" (random-uuid))}))

(defn- prop
  "The ops of an `:observed` proposition `id` of relation `r`, read from `file`."
  [id file]
  [{:entity/id "term:r" :entity/kind :term :term/name "r" :rel/name "r"}
   {:entity/id (str "anchor:" file) :entity/kind :anchor :anchor/path file}
   {:prop/id id :prop/r [:entity/id "term:r"] :prop/source [:entity/id (str "anchor:" file)]
    :proposition/how :observed}])

(def ^:private ids-query '[:find ?id :where [?p :prop/r _] [?p :prop/id ?id]])

(defn- ids [db]
  (set (map first (database/q ids-query db))))

(defn- error-type [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(defn- halves
  "The entities of `db` left with the name of a proposition and nothing else."
  [db]
  (database/q '[:find ?id :where [?p :prop/id ?id] (not [?p :prop/r _])] db))

(defn- published
  "The ids of the database of `conn` as its head says it is published."
  [conn]
  (when-let [{:keys [t]} (database/head conn)]
    (ids (database/db conn t))))

(defn- watching
  "Calls `(f)` with every transaction going through `(before n)`, `n` counting them."
  [before f]
  (let [transact @#'core/transact*
        n (atom 0)]
    (with-redefs-fn {#'core/transact* (fn [c tx] (before (swap! n inc)) (transact c tx))}
      f)
    @n))

(deftest publications-keep-history
  (let [conn (mem)
        _ (is (nil? (database/head conn)) "nothing published yet")
        {t1 :t b1 :batch} (database/publish! conn {:ops (into (prop "a" "f.md") (prop "b" "g.md"))})
        {t2 :t} (database/publish! conn {:basis t1 :batch "second"
                                         :ops (into [[:db/retractEntity [:prop/id "a"]]] (prop "c" "f.md"))})]
    (is (= #{"b" "c"} (ids (database/db conn))))
    (is (= #{"a" "b"} (ids (database/db conn t1))))
    (is (< t1 t2))
    (is (string? b1) "a publication without a batch is given one")
    (is (= {:t t2 :batch "second"} (database/head conn)))
    (is (= t2 (:t (database/db conn))) "it was one transaction, and the head says which")
    (is (empty? (halves (database/db conn))) "what is taken out leaves nothing behind")
    (testing "find scalar and collection"
      (is (= "b" (database/q '[:find ?id . :where [?f :anchor/path "g.md"] [?p :prop/source ?f] [?p :prop/id ?id]]
                             (database/db conn))))
      (is (= #{"b" "c"} (set (database/q '[:find [?id ...] :where [?p :prop/r _] [?p :prop/id ?id]]
                                         (database/db conn))))))
    (testing "with-ops writes nothing"
      (is (= #{"b" "c" "d"} (ids (core/with-ops (database/db conn) (prop "d" "f.md")))))
      (is (= #{"b" "c"} (ids (database/db conn)))))
    (database/close! conn)))

(deftest two-publications-over-the-same-head-do-not-lose-one
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:ops (prop "a" "f.md")})
        now @#'core/now
        read-before (now (:conn conn))
        {t2 :t} (database/publish! conn {:basis t1 :ops (prop "b" "f.md")})
        unmoved (fn []
                  (is (= #{"a" "b"} (ids (database/db conn))) "it left no datoms")
                  (is (= t2 (:t (database/db conn)) (:t (database/head conn)))))]
    (testing "the second one over the same head is rejected"
      (is (= :database/conflict (error-type #(database/publish! conn {:basis t1 :ops (prop "c" "f.md")}))))
      (unmoved))
    (testing "and so is one that says there was nothing"
      (is (= :database/conflict (error-type #(database/publish! conn {:ops (prop "c" "f.md")}))))
      (unmoved))
    (testing "the transaction itself compares the head, whatever was read before it"
      ;; a writer that read the database before the other one published
      (let [stale (atom true)]
        (with-redefs-fn {#'core/now (fn [c] (if (compare-and-set! stale true false) read-before (now c)))}
          #(is (= :database/conflict
                  (error-type (fn [] (database/publish! conn {:basis t1 :ops (prop "c" "f.md")}))))))
        (is (false? @stale) "the stale value was the one read")
        (unmoved)))
    (testing "a transaction that was refused does not move what the next one writes"
      (let [{t3 :t} (database/publish! conn {:basis t2 :ops (prop "c" "f.md")})]
        (is (= t3 (:t (database/db conn)) (:t (database/head conn))))
        (is (= #{"a" "b" "c"} (published conn)))))
    (database/close! conn)))

(deftest the-same-batch-twice-is-the-publication-already-written
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:batch "one" :ops (prop "a" "f.md")})
        two (database/publish! conn {:basis t1 :batch "two" :ops (prop "b" "f.md")})
        t (:t (database/db conn))]
    (is (= {:t t :batch "two"} two))
    (is (= two (database/publish! conn {:basis t1 :batch "two" :ops (prop "c" "f.md")}))
        "sent again as it was")
    (is (= {:t t1 :batch "one"} (database/publish! conn {:batch "one" :ops (prop "c" "f.md")}))
        "and one from before")
    (is (= t (:t (database/db conn))) "nothing was written")
    (is (= #{"a" "b"} (ids (database/db conn))))
    (database/close! conn)))

(deftest long-strings-are-a-typed-error-and-write-nothing
  (let [conn (mem)]
    (is (= :database/string-too-long
           (error-type #(database/publish! conn {:ops (prop "a" (apply str (repeat 4097 "x")))}))))
    (is (= #{} (ids (database/db conn))))
    (database/close! conn)))

(defn- props
  "The ops of the propositions `ids`, each read from a file of its own."
  [ids]
  (into [] (mapcat #(prop (str %) (str % ".md"))) ids))

(deftest a-first-publication-that-does-not-fit-is-written-by-phases
  (let [conn (mem)
        seen (atom #{})
        txs (watching (fn [_] (swap! seen conj (database/head conn)))
                      #(database/publish! conn {:ops (props (range 9000))}))]
    (is (< 1 txs) "more datoms than a transaction takes")
    (is (= #{nil} @seen) "the head does not move before the last one")
    (is (= 9000 (count (published conn))))
    (is (= (:t (database/db conn)) (:t (database/head conn))))
    (database/close! conn)))

(deftest a-load-by-phases-is-not-seen-until-its-last-transaction
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:ops (props (range 5))})
        seen (atom #{})]
    (with-redefs-fn {#'core/tx-room 12}
      (fn []
        (testing "a publication that is not whole is one transaction"
          (is (= 1 (watching (fn [_]) #(database/publish! conn {:basis t1 :batch "delta" :ops (props (range 5 30))})))))
        (let [t2 (:t (database/head conn))
              txs (watching (fn [_] (swap! seen conj [(database/head conn) (published conn)]))
                            #(database/publish! conn {:basis t2 :batch "whole" :whole? true
                                                      :ops (props (range 20 40))}))]
          (is (< 3 txs))
          (is (= #{[{:t t2 :batch "delta"} (set (map str (range 30)))]} @seen)
              "who reads what is published sees the publication before, whole")
          (is (= (set (map str (range 20 40))) (published conn) (ids (database/db conn)))
              "and then only what the load said")
          (is (= (:t (database/db conn)) (:t (database/head conn))))
          (is (= (set (map str (range 30))) (ids (database/db conn t2))) "the one before is still there to read"))))
    (database/close! conn)))

(defn- cut-off
  "Calls `(f)`, which fails at its transaction number `n`."
  [n f]
  (is (= "cut" (try (watching (fn [i] (when (= n i) (throw (ex-info "cut" {})))) f)
                    (catch clojure.lang.ExceptionInfo e (ex-message e))))))

(deftest a-load-that-was-cut-off-leaves-the-head-where-it-was
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-database-"}))
        config {:storage-dir dir}]
    (try
      (with-redefs-fn {#'core/tx-room 12}
        (fn []
          (testing "the first one"
            (let [conn (database/open config)]
              (cut-off 4 #(database/publish! conn {:ops (props (range 20))}))
              (is (seq (ids (database/db conn))) "some of it was written")
              (database/close! conn))
            (let [conn (database/open config)]
              (is (nil? (database/head conn)) "opened again, nothing is published")
              (database/publish! conn {:ops (props (range 10 15))})
              (is (= (set (map str (range 10 15))) (published conn) (ids (database/db conn)))
                  "what the one cut off left is taken out")
              (database/close! conn)))
          (testing "one over a publication"
            (let [conn (database/open config)
                  {t1 :t :as before} (database/head conn)]
              (cut-off 4 #(database/publish! conn {:basis t1 :whole? true :ops (props (range 40 60))}))
              (database/close! conn)
              (let [conn (database/open config)]
                (is (= before (database/head conn)))
                (is (= (set (map str (range 10 15))) (published conn)))
                (is (= :database/needs-whole
                       (error-type #(database/publish! conn {:basis t1 :ops (props [70])})))
                    "a publication cannot build on what was left")
                (database/publish! conn {:basis t1 :whole? true :ops (props [70 71])})
                (is (= #{"70" "71"} (published conn) (ids (database/db conn))))
                (database/close! conn))))))
      (finally (fs/delete-tree dir)))))

(deftest a-publication-that-does-not-fit-in-a-transaction-writes-nothing
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:ops (prop "a" "f.md")})]
    (is (= :database/needs-whole
           (error-type #(database/publish! conn {:basis t1
                                                 :ops (for [i (range 60000)]
                                                        {:blob/id (str i) :blob/part i})}))))
    (is (= t1 (:t (database/db conn)) (:t (database/head conn))))
    (database/close! conn)))

(deftest reopens-from-disk-and-survives-interrupts
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-database-"}))]
    (try
      (let [config {:storage-dir dir :branch "feat/x"}
            conn (database/open config)
            second-conn (database/open config)]
        (database/publish! conn {:ops (prop "a" "f.md")})
        (database/close! conn)
        (testing "the store stays open while a connection is"
          (.interrupt (Thread/currentThread))
          ;; the flag is read before `is`: clojure.test's counters consume it
          (let [found (ids (database/db second-conn))
                interrupted (Thread/interrupted)]
            (is (= #{"a"} found))
            (is interrupted "the interrupt stays with the caller")))
        (database/close! second-conn)
        (is (= :database/closed (error-type #(database/db second-conn))))
        (let [again (database/open config)]
          (is (= #{"a"} (ids (database/db again))))
          (database/close! again)))
      (finally (fs/delete-tree dir)))))

(deftest a-store-that-cannot-be-opened-is-set-aside-and-made-again
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-database-"}))
        config {:storage-dir dir}]
    (try
      (let [conn (database/open config)]
        (database/publish! conn {:ops (prop "a" "f.md")})
        (database/close! conn))
      (doseq [f (fs/glob dir "kimun/main/{db.log,log.idx}")]
        (spit (str f) "not a database"))
      (let [conn (database/open config)]
        (is (= #{} (ids (database/db conn))))
        (is (seq (fs/glob dir "kimun/main.unreadable-*")))
        (database/close! conn))
      (finally (fs/delete-tree dir)))))

(deftest the-relation-of-a-proposition-is-an-entity
  (let [conn (mem)]
    (database/publish! conn {:ops (prop "a" "f.md")})
    (is (= #{["a" "r"]}
           (set (database/q '[:find ?id ?name :where [?p :prop/id ?id] [?p :prop/r ?r] [?r :rel/name ?name]]
                            (database/db conn)))))
    (is (= :db.type/ref
           (database/q '[:find ?t . :where [?a :db/ident :prop/context] [?a :db/valueType ?vt] [?vt :db/ident ?t]]
                       (database/db conn))))
    (is (empty? (database/q '[:find ?a :in $ [?i ...] :where [?a :db/ident ?i]]
                            (database/db conn)
                            [:prop/extra-edn :anchoring/extra-edn :prop/source-file]))
        "nothing is kept as EDN beside a proposition")
    (database/close! conn)))

(def ^:private version-1
  "What a database of schema version 1 said of itself, and one of its attributes."
  (vec (for [[ident type unique] [[:schema/key :string true] [:schema/version :long false]
                                  [:prop/id :string true] [:prop/r :string false]]]
         (cond-> {:db/ident ident
                  :db/valueType (keyword "db.type" (name type))
                  :db/cardinality :db.cardinality/one}
           unique (assoc :db/unique :db.unique/identity)))))

(deftest a-database-of-an-earlier-schema-is-set-aside-and-made-again
  (let [dir (str (fs/create-temp-dir {:prefix "kimun-database-"}))
        config {:storage-dir dir}]
    (try
      (let [old (database/open (assoc config :schema version-1))]
        (database/transact! old [{:schema/key "version" :schema/version 1}
                                 {:prop/id "a" :prop/r "r"}])
        (database/close! old))
      (let [conn (database/open config)]
        (is (= #{} (ids (database/db conn))) "nothing of the earlier one is read")
        (is (seq (fs/glob dir "kimun/main.unreadable-*")) "it is kept aside")
        (database/publish! conn {:ops (prop "b" "f.md")})
        (is (= #{"b"} (ids (database/db conn))))
        (database/close! conn))
      (let [again (database/open config)]
        (is (= #{"b"} (ids (database/db again))) "the new one opens as it is")
        (is (= 1 (count (fs/glob dir "kimun/main.unreadable-*"))))
        (database/close! again))
      (finally (fs/delete-tree dir)))))

(deftest babashka-is-told-to-use-the-service
  ;; Datomic does not run on Babashka: a real `bb` process says why and what to do
  (let [code (str "(require '[kimun.database.interface :as database])"
                  "(try (database/open {:storage-dir :mem})"
                  "     (catch clojure.lang.ExceptionInfo e (prn (:type (ex-data e)) (ex-message e))))")
        {:keys [out err]} (process/shell {:out :string :err :string :continue true}
                                         "bb" "-cp" (System/getProperty "java.class.path") "-e" code)]
    (is (str/starts-with? out ":database/needs-jvm ") err)
    (is (str/includes? out "kimun service"))))

;; ---------------------------------------------------------------------------
;; The publications there are, and what each one wrote

(defn- read-from
  "The ops saying proposition `id` was also read from `file`, as its sourcing `i`."
  [id i file]
  [{:entity/id (str "anchor:" file) :entity/kind :anchor :anchor/path file}
   {:sourcing/id (str id "@" i) :sourcing/prop [:prop/id id] :sourcing/seq i
    :sourcing/source [:entity/id (str "anchor:" file)]}])

(defn- said-at
  "The ops saying proposition `id` is said at `line` of `file`, as its anchoring `i`."
  [id i file line]
  [{:anchoring/id (str id "#" i) :anchoring/prop [:prop/id id] :anchoring/seq i
    :anchoring/file file :anchoring/line line}])

(defn- as-it-was
  "`{id #{file}}` and `{id #{[file line]}}` of the propositions of `db`: what a
   difference between two publications is a difference of."
  [db]
  {:ids (ids db)
   :read (set (database/q '[:find ?id ?path
                            :where [?s :sourcing/prop ?p] [?p :prop/id ?id]
                            [?s :sourcing/source ?f] [?f :anchor/path ?path]]
                          db))
   :said (set (database/q '[:find ?id ?file ?line
                            :where [?a :anchoring/prop ?p] [?p :prop/id ?id]
                            [?a :anchoring/file ?file] [?a :anchoring/line ?line]]
                          db))})

(defn- differing
  "The ids that `as-it-was` says differently of in `a` and `b`."
  [a b]
  (let [of (fn [m id] [(contains? (:ids m) id)
                       (set (filter #(= id (first %)) (:read m)))
                       (set (filter #(= id (first %)) (:said m)))])]
    (set (filter #(not= (of a %) (of b %))
                 (into (:ids a) (:ids b))))))

(deftest publications-are-listed-in-order-with-what-each-said-of-itself
  (let [conn (mem)]
    (is (= [] (database/publications conn)) "none before the first one")
    (let [{t1 :t} (database/publish! conn {:batch "one" :head "aaa111" :files-root "r1" :rules "d1"
                                           :ops (prop "a" "f.md")})
          {t2 :t} (database/publish! conn {:basis t1 :batch "two" :head "bbb222" :files-root "r2" :rules "d1"
                                           :ops (prop "b" "f.md")})
          {t3 :t} (database/publish! conn {:basis t2 :batch "three" :ops (prop "c" "f.md")})
          pubs (database/publications conn)]
      (is (= [{:n 1 :t t1 :batch "one" :head "aaa111" :files-root "r1" :rules "d1"}
              {:n 2 :t t2 :batch "two" :head "bbb222" :files-root "r2" :rules "d1"}
              {:n 3 :t t3 :batch "three"}]
             (mapv #(dissoc % :at) pubs))
          "one that said no commit has none")
      (is (every? #(instance? java.util.Date (:at %)) pubs))
      (is (= (sort-by :at pubs) pubs))
      (testing "each is read as it was"
        (is (= [#{"a"} #{"a" "b"} #{"a" "b" "c"}]
               (mapv #(ids (database/db conn (:t %))) pubs))))
      (testing "one refused is not a publication"
        (is (= :database/conflict (error-type #(database/publish! conn {:basis t1 :ops (prop "z" "f.md")}))))
        (is (= 3 (count (database/publications conn))))))
    (database/close! conn)))

(deftest a-load-by-phases-is-one-publication
  (let [conn (mem)]
    (with-redefs-fn {#'core/tx-room 5}
      #(database/publish! conn {:batch "big" :ops (into [] (mapcat (fn [i] (prop (str "p" i) "f.md"))) (range 6))}))
    (is (= ["big"] (mapv :batch (database/publications conn))))
    (is (= 6 (count (database/touched conn nil (:t (database/head conn))))))
    (database/close! conn)))

(deftest what-was-touched-between-two-publications-is-what-differs-between-them
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:ops (concat (prop "stays" "f.md") (said-at "stays" 0 "k.clj" 1)
                                                      (prop "goes" "f.md") (read-from "goes" 0 "f.md")
                                                      (prop "loses" "f.md") (read-from "loses" 0 "f.md")
                                                      (read-from "loses" 1 "g.md")
                                                      (prop "moves" "f.md") (said-at "moves" 0 "k.clj" 3)
                                                      (prop "swaps" "f.md") (read-from "swaps" 0 "f.md")
                                                      (read-from "swaps" 1 "g.md"))})
        {t2 :t} (database/publish! conn {:basis t1
                                         :ops (concat [[:db/retractEntity [:sourcing/id "goes@0"]]
                                                       [:db/retractEntity [:prop/id "goes"]]
                                                       [:db/retractEntity [:sourcing/id "loses@1"]]]
                                                      (said-at "moves" 0 "k.clj" 7)
                                                      ;; the same two files, said in the other order
                                                      (read-from "swaps" 0 "g.md")
                                                      (read-from "swaps" 1 "f.md")
                                                      (prop "comes" "g.md"))})
        {t3 :t} (database/publish! conn {:basis t2 :ops (prop "last" "f.md")})
        at #(as-it-was (database/db conn %))]
    (testing "it names what is no longer there, and what only changed where it is said or read"
      (is (= #{"goes" "loses" "moves" "swaps" "comes"} (database/touched conn t1 t2))))
    (testing "nothing that differs between the two is left out"
      (is (= #{"goes" "loses" "moves" "comes"} (differing (at t1) (at t2))))
      (is (empty? (remove (database/touched conn t1 t2) (differing (at t1) (at t2)))))
      (is (empty? (remove (database/touched conn t1 t3) (differing (at t1) (at t3))))))
    (testing "the range is of the publications after the first and up to the second"
      (is (= #{"last"} (database/touched conn t2 t3)))
      (is (= #{"goes" "loses" "moves" "swaps" "comes" "last"} (database/touched conn t1 t3)))
      (is (= #{} (database/touched conn t3 t3))))
    (database/close! conn)))
