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

(deftest publications-keep-history
  (let [conn (mem)
        {t1 :t} (database/publish! conn {:ops (into (prop "a" "f.md") (prop "b" "g.md"))})
        {t2 :t} (database/publish! conn {:basis t1 :retract-files ["f.md"] :ops (prop "c" "f.md")})]
    (is (= #{"b" "c"} (ids (database/db conn))))
    (is (= #{"a" "b"} (ids (database/db conn t1))))
    (is (< t1 t2))
    (is (database/complete? (database/db conn)))
    (testing "find scalar and collection"
      (is (= "b" (database/q '[:find ?id . :where [?f :anchor/path "g.md"] [?p :prop/source ?f] [?p :prop/id ?id]]
                             (database/db conn))))
      (is (= #{"b" "c"} (set (database/q '[:find [?id ...] :where [?p :prop/r _] [?p :prop/id ?id]]
                                         (database/db conn))))))
    (testing "a publication over a stale basis is rejected"
      (is (= :database/conflict
             (error-type #(database/publish! conn {:basis t1 :ops (prop "d" "f.md")})))))
    (testing "with-ops writes nothing"
      (is (= #{"b" "c" "d"} (ids (core/with-ops (database/db conn) (prop "d" "f.md")))))
      (is (= #{"b" "c"} (ids (database/db conn)))))
    (database/close! conn)))

(deftest long-strings-are-a-typed-error-and-write-nothing
  (let [conn (mem)]
    (is (= :database/string-too-long
           (error-type #(database/publish! conn {:ops (prop "a" (apply str (repeat 4097 "x")))}))))
    (is (= #{} (ids (database/db conn))))
    (database/close! conn)))

(deftest a-big-publication-is-written-in-several-transactions
  (let [conn (mem)]
    (database/publish! conn {:ops (into [] (mapcat #(prop (str %) "f.md")) (range 9000))})
    (is (= 9000 (count (ids (database/db conn)))))
    (is (database/complete? (database/db conn)))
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
