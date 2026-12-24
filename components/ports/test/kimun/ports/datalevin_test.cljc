(ns kimun.ports.datalevin-test
  "Integration tests for `kimun.kernel.ports.datalevin` and `kimun.lib.session.session`
   backed by the `huahaiy/datalevin` Babashka pod: LMDB persistence, Datalog
   queries with recursive rules and negation, `pull`, and result parity with
   pure Ring 0 `kimun.kernel.query.datalog`."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.session.interface.session :as session]
            [kimun.ports.datalevin :as datalevin]
            [kimun.ports.default :as host]
            [kimun.query.interface.datalog :as datalog]
            [kimun.graph.interface.db :as db]
            [kimun.test-util.interface :as ktu]))

(defmacro ^:private with-datalevin
  "Runs `body` only when the local Datalevin pod binary is available."
  [name & body]
  `(if (datalevin/available?)
     (do ~@body)
     (println (str "SKIPPED (no local Datalevin pod): " ~name))))

(deftest datalevin-persistence-datalog-pull-and-parity
  (with-datalevin "datalevin-persistence-datalog-pull-and-parity"
    (let [dir (str (ktu/temp-dir "kimun-dtlv-"))
          kdb0 (db/transact (db/empty-db) host/host
                            [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                             {:op :def-relation :relation "tag" :doc "Tag proposition"}
                             {:op :def-type :name "Service" :spec {:kind :code}}
                             {:op :assert :r "depends-on" :a 'api :b 'auth}
                             {:op :assert :r "depends-on" :a 'auth :b 'db}
                             {:op :bind-type :target 'api :type "Service"}])
          p0 (first (:propositions kdb0))
          kdb (db/transact kdb0 host/host
                           [{:op :assert :r "tag" :a {:proposition (:id p0)} :b 'CoreProp}])
          rules '[[(reach ?x ?y)
                   [?p :prop/r "depends-on"]
                   [?p :prop/a ?x]
                   [?p :prop/b ?y]]
                  [(reach ?x ?y)
                   [?p :prop/r "depends-on"]
                   [?p :prop/a ?x]
                   [?p :prop/b ?z]
                   (reach ?z ?y)]]
          join-query '[:find ?al ?bl
                       :where
                       [?p :prop/r "depends-on"]
                       [?p :prop/a ?a]
                       [?a :term/name ?al]
                       [?p :prop/b ?b]
                       [?b :term/name ?bl]]
          rule-query '[:find ?al ?bl
                       :in $ %
                       :where
                       [?a :term/name "api"]
                       (reach ?a ?b)
                       [?a :term/name ?al]
                       [?b :term/name ?bl]]
          not-query '[:find ?n
                      :where
                      [?e :term/name ?n]
                      (not [?e :entity/types _])]
          conn1 (datalevin/open-conn dir datalog/kimun-schema)]
      (try
        (datalevin/transact! conn1 (datalog/db->tx-data host/host kdb))
        (is (= (datalog/q join-query (datalog/db->datoms host/host kdb))
               (datalevin/q join-query conn1)))
        (is (= #{["api" "auth"] ["api" "db"]}
               (datalevin/q rule-query conn1 rules)
               (datalog/datalog-q kdb rule-query rules)))
        (is (= (datalog/datalog-q kdb not-query)
               (datalevin/q not-query conn1)))
        (let [pulled (datalevin/pull conn1 '[*] [:entity/id "term:api"])]
          (is (= "term:api" (:entity/id pulled)))
          (is (= :term (:entity/kind pulled)))
          (is (= ["Service"] (:entity/types pulled))))
        (finally
          (datalevin/close-conn conn1)))
      (testing "LMDB persists across reopen"
        (let [conn2 (datalevin/open-conn dir datalog/kimun-schema)]
          (try
            (is (= #{["api" "auth"] ["api" "db"]}
                   (datalevin/q rule-query conn2 rules)))
            (finally
              (datalevin/close-conn conn2))))))))

(deftest session-synced-with-datalevin-backend
  (with-datalevin "session-synced-with-datalevin-backend"
    (let [dir (str (ktu/temp-dir "kimun-sess-dtlv-"))
          s (session/open {:datalevin-dir dir})]
      (try
        (is (= :datalevin (:value (session/eval! s "(d-backend)"))))
        (session/eval! s "(def-relation uses \"A uses B\")")
        (session/eval! s "(uses web auth)")
        (session/eval! s "(uses auth cache)")
        (is (= #{["web" "auth"] ["auth" "cache"]}
               (:value (session/eval! s "(q [:find ?a ?b :where [?p :prop/r \"uses\"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]])"))))
        (is (= "term:web"
               (:entity/id (:value (session/eval! s "(d-pull [*] [:entity/id \"term:web\"])")))))
        (finally
          (session/close! s))))
    (testing "ephemeral Datalevin session (:backend :datalevin) writes zero files"
      (let [s (session/open {:backend :datalevin})]
        (try
          (is (= :datalevin (:value (session/eval! s "(d-backend)"))))
          (session/eval! s "(def-type EphemeralDoc {:kind :markdown})")
          (session/eval! s "(type-of 'note EphemeralDoc)")
          (is (= #{["note"]}
                 (:value (session/eval! s "(q [:find ?t :where [?e :entity/types \"EphemeralDoc\"] [?e :term/name ?t]])"))))
          (finally
            (session/close! s)))))))

(deftest typed-literals-in-datalevin
  (with-datalevin "typed-literals-in-datalevin"
    (let [s (session/open {:backend :datalevin})]
      (try
        (session/eval! s "(def-relation nace \"A nace en B.\")")
        (session/eval! s "(def-relation nombre \"A se llama B.\")")
        (session/eval! s "(nace ana #xsd/date \"2026-11-30\")")
        (session/eval! s "(nace bea #inst \"2026-11-30T10:00:00Z\")")
        (session/eval! s "(nombre ana #lang/es \"creadora\")")
        (session/eval! s "(nombre luz \"plain\")")
        (is (= :datalevin (:value (session/eval! s "(d-backend)"))))
        (is (= #{["ana" "2026-11-30"]}
               (:value (session/eval! s "(q [:find ?a ?v :where [?p :prop/b ?b] [?b :literal/datatype \"xsd:date\"] [?b :literal/lexical ?v] [?p :prop/a ?ae] [?ae :term/name ?a]])"))))
        (is (= #{["ana" "creadora"]}
               (:value (session/eval! s "(q [:find ?a ?v :where [?b :literal/lang \"es\"] [?b :literal/lexical ?v] [?p :prop/b ?b] [?p :prop/a ?ae] [?ae :term/name ?a]])"))))
        (is (= {:literal/lexical "2026-11-30T10:00:00Z" :literal/datatype "xsd:dateTime" :entity/label "2026-11-30T10:00:00Z"}
               (:value (session/eval! s "(d-pull [:literal/lexical :literal/datatype :entity/label] [:entity/id \"lit:\\\"2026-11-30T10:00:00Z\\\"^^xsd:dateTime\"])"))))
        (finally
          (session/close! s))))))

(deftest ephemeral-stores-are-deleted-on-close-and-orphans-are-swept
  ;; 2026-12-07: `(create-conn nil …)` left one LMDB store per session in /tmp
  ;; and the full suite filled the disk.
  (with-datalevin "ephemeral-stores-are-deleted-on-close-and-orphans-are-swept"
    (let [root (datalevin/ephemeral-root)
          ;; a store left by a process that no longer exists (pids are < 2^22)
          orphan (str (fs/path root "99999999-orphan"))]
      (fs/create-dirs orphan)
      (let [before (set (map str (fs/list-dir root)))
            conn (datalevin/open-conn nil datalog/kimun-schema)
            mine (remove (conj before orphan) (map str (fs/list-dir root)))]
        (is (not (fs/exists? orphan)) "an orphan store is swept on the next ephemeral open")
        (is (= 1 (count mine)) "the open connection has its own store")
        (datalevin/close-conn conn)
        (is (not (fs/exists? (first mine))) "closing an ephemeral connection deletes its store")))))

(deftest the-pinned-pod-is-the-one-loaded
  ;; A machine with only 1.1.0 cached ran it, and 1.1.0 corrupts stores (next test).
  (with-datalevin "the-pinned-pod-is-the-one-loaded"
    (let [f (datalevin/pod-file)]
      (is (or (some? (System/getenv "KIMUN_DATALEVIN_POD"))
              (re-find (re-pattern (str "/" (java.util.regex.Pattern/quote datalevin/pod-version) "/")) (str f)))
          (str "loaded pod " f " is not " datalevin/pod-version)))))

(deftest overflow-values-survive-delete-and-put
  ;; Datalevin 1.1.0 failed these with MDB_PROBLEM (datalevin#390, prefix overflow page
  ;; deletion, fixed in 1.2.0): kimun-files values over ~2 KB in a prefix-compressed DBI,
  ;; deleted and put back in one transaction, as every incremental sync does.
  (with-datalevin "overflow-values-survive-delete-and-put"
    (let [dir (str (ktu/temp-dir "kimun-dtlv-overflow-") "/store")
          conn (datalevin/open-conn dir {})
          kv (datalevin/datalog-kv conn)
          ks (vec (for [a ["src/kimun/ops/" "src/kimun/lib/" "desk/tasks/task-"] i (range 60)]
                    (str a "file-" i ".cljc")))
          val-of (fn [i] {:direct-datoms (vec (repeat (+ 5 (mod (* i 37) 90))
                                                      ["entity-id-long-string" :prop/r "some value text"]))})
          fails (atom 0)]
      (try
        (datalevin/open-dbi! kv "t")
        (dotimes [round 12]
          (datalevin/transact-kv! kv (mapv (fn [k] [:put "t" k (val-of (+ round (hash k)))]) ks))
          (doseq [k (take 12 (shuffle ks))]
            (try (datalevin/transact-kv! kv [[:del "t" k] [:put "t" k (val-of round)]])
                 (catch Exception _ (swap! fails inc)))))
        (is (zero? @fails) (str @fails " delete+put transactions failed"))
        (finally (datalevin/close-conn conn) (fs/delete-tree (fs/parent dir)))))))
