(ns kimun.service.close-test
  "A service that ends closes the databases of its sessions."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.service.core :as service]
            [kimun.service-link.interface :as link]
            [kimun.test-util.interface :as ktu]))

(defn- ask
  "The answer of the service at `socket` to the request `req`, waiting for it to listen."
  [socket req]
  (let [deadline (+ (System/currentTimeMillis) 30000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- closed-by
  "How many databases a service of a project closes when `end!` of its socket makes it
   end, after it ran one command over its database."
  [idle-ms end!]
  (let [root (ktu/temp-dir "kimun-close-")
        rdir (ktu/temp-dir "kc-")
        socket (str (fs/path rdir "s"))
        closed (atom 0)
        close database/close!]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "m.clj"))
            "(ns eng.m)\n(relation isa \"A is a B.\")\n(isa a B)\n")
      (with-redefs [database/close! (fn [conn] (swap! closed inc) (close conn))]
        (let [running (future (service/serve-loop {:root (str root) :socket-path socket
                                                   :lock-path (str (fs/path rdir "l"))
                                                   :idle-ms idle-ms :build "test"}))
              ran (ask socket {:op "run" :cwd (str root) :env {}
                               :argv ["eval" "--engine" "database" "(d-backend)"]})]
          (is (= 0 (:exit ran)) (:output ran))
          (is (= "database" (get-in (json/parse-string (:output ran) true) [:data :backend])) (:output ran))
          (is (= 0 @closed) "open while the service lives")
          (end! socket)
          (is (= 0 (deref running 30000 :still-running)))
          @closed))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(deftest a-service-that-ends-closes-its-databases
  (testing "when stopped"
    (is (= 1 (closed-by 60000 #(ask % {:op "stop"})))))
  (testing "when idle"
    (is (= 1 (closed-by 2000 (fn [_]))))))
