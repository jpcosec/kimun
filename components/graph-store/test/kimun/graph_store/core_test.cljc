(ns kimun.graph-store.core-test
  "A store takes publications and writes them after the call returns, in order."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.graph-store.core :as core]
            [kimun.graph-store.interface :as graph-store]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.test-util.interface :as ktu]))

(defn- graph
  "A db saying `rel x b` for each `b`."
  [& bs]
  (db/transact (db/empty-db) host/host
               (into [{:op :def-relation :relation "rel" :doc "Rel"}]
                     (map (fn [b] {:op :assert :r "rel" :a 'x :b b}))
                     bs)))

(defn- held-publications
  "Calls `(f release!)` with every publication waiting until `release!` is called."
  [f]
  (let [gate (promise)
        publish database/publish!]
    (with-redefs [database/publish! (fn [conn m] (deref gate 60000 nil) (publish conn m))]
      (try (f #(deliver gate true))
           (finally (deliver gate true))))))

(defn- with-dir [f]
  (let [dir (str (ktu/temp-dir "kimun-graph-store-"))]
    (try (f dir)
         (finally (fs/delete-tree dir)))))

(defn- reread
  "`(f store)` over a store of `dir` opened anew."
  [dir f]
  (let [store (graph-store/open-store {:dir dir})]
    (try (f store)
         (finally (graph-store/release-store! store)))))

(deftest enqueue-returns-before-writing-and-releasing-waits
  (with-dir
    (fn [dir]
      (held-publications
       (fn [release!]
         (let [store (graph-store/open-store {:dir dir})
               _ (graph-store/enqueue! store (graph 'one) {:full-sync? true})
               _ (graph-store/enqueue! store (graph 'two) {:full-sync? true})
               _ (is (= (graph 'two) (graph-store/latest-db store)) "read as it will be")
               releasing (future (graph-store/release-store! store))]
           (is (= ::waiting (deref releasing 300 ::waiting)))
           (release!)
           (is (nil? (deref releasing 60000 ::waiting))))))
      (is (= (graph 'two) (reread dir graph-store/stored-db))))))

(deftest a-process-that-keeps-its-databases-open-does-not-wait-when-releasing
  (with-dir
    (fn [dir]
      (held-publications
       (fn [release!]
         (graph-store/keep-stores-open!)
         (let [store (graph-store/open-store {:dir dir})]
           (graph-store/enqueue! store (graph 'one) {:full-sync? true})
           (is (nil? (deref (future (graph-store/release-store! store)) 10000 ::waiting)))
           (release!)
           (graph-store/close-stores!))))
      (is (= (graph 'one) (reread dir graph-store/latest-db))))))

(deftest a-publication-cut-off-reads-as-nothing-written
  (with-dir
    (fn [dir]
      (testing "released before the deadline let it write"
        (let [woken (promise)]
          (held-publications
           (fn [release!]
             (let [held database/publish!]
               (with-redefs [core/close-wait-ms 100
                             database/publish! (fn [conn m] (try (held conn m) (finally (deliver woken true))))]
                 (let [store (graph-store/open-store {:dir dir})]
                   (graph-store/enqueue! store (graph 'one) {:full-sync? true})
                   (graph-store/release-store! store)
                   ;; the writer wakes up with the store already closed
                   (release!)
                   (is (true? (deref woken 60000 ::asleep)))
                   (Thread/sleep 200)))))))
        (is (re-find #"closed before" (str (graph-store/publish-error dir "main"))))
        (is (nil? (reread dir graph-store/latest-db))))
      (testing "a database left half written"
        (reread dir #(graph-store/enqueue! % (graph 'one) {:full-sync? true}))
        (with-redefs [database/complete? (constantly false)]
          (is (nil? (reread dir graph-store/latest-db))))))))

(deftest a-publication-that-fails-is-kept-until-one-succeeds
  (with-dir
    (fn [dir]
      (with-redefs [database/publish! (fn [_ _] (throw (ex-info "no room" {})))]
        (reread dir #(graph-store/enqueue! % (graph 'one) {:full-sync? true})))
      (is (= "no room" (graph-store/publish-error dir "main")))
      (let [store (graph-store/open-store {:dir dir})]
        (is (= "no room" (graph-store/store-error store)))
        (graph-store/enqueue! store (graph 'one) {:full-sync? true})
        (graph-store/release-store! store))
      (is (nil? (graph-store/publish-error dir "main"))))))

(deftest activities-of-a-failed-publication-go-with-the-next-one
  (with-dir
    (fn [dir]
      (let [publish database/publish!
            fail? (atom true)
            store (graph-store/open-store {:dir dir})]
        (with-redefs [database/publish! (fn [conn m]
                                          (if (compare-and-set! fail? true false)
                                            (throw (ex-info "once" {}))
                                            (publish conn m)))]
          (graph-store/enqueue! store (graph 'one)
                                {:full-sync? true :activity {:id "a1" :at "2026-12-24T00:00:00Z"}})
          (loop [n 0]
            (when (and (< n 600) (nil? (graph-store/store-error store)))
              (Thread/sleep 100)
              (recur (inc n))))
          (graph-store/enqueue! store (graph 'one) {:full-sync? true})
          (graph-store/release-store! store)))
      (reread dir (fn [store]
                    (is (= ["a1"] (map :id (graph-store/activities store))))
                    (is (nil? (graph-store/store-error store))))))))
