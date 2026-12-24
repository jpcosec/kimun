(ns kimun.http.max-body-test
  "The SERVE-4 knob: `serve --max-body BYTES` reaches http-kit's `:max-body`;
   unset, the library default (8 MiB) stands. A body over the cap is a 413
   before the handler runs; under it, the request answers normally."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.command.interface :as command]
            [kimun.http.core :as http]
            [kimun.http.routes :as routes]
            [org.httpkit.client :as client]))

(defn- stub-run [_argv _env _cwd _base] {:envelope {:ok true :command "eval" :data {}}})

(use-fixtures :each (fn [t] (with-redefs [command/run stub-run] (t))))

(deftest max-body-is-enforced-by-the-server
  (let [srv (http/start! routes/routes {:host "127.0.0.1" :port 0 :max-body 64
                                        :env {} :sdk 'kimun.service.sdk/fns})
        url (str "http://127.0.0.1:" (:port srv) "/api/eval")
        post (fn [code] @(client/post url {:body (json/generate-string {"code" code})
                                           :headers {"content-type" "application/json"}}))]
    (try
      (testing "a body under the cap answers normally"
        (is (= 200 (:status (post "(summary)")))))
      (testing "a body over the cap is rejected with 413"
        (let [r (post (apply str "(summary) " (repeat 200 "x")))]
          (is (= 413 (:status r)) (str r))
          (is (re-find #"max request body 64" (str (:body r))))))
      (finally (http/stop! srv)))))

(deftest the-default-cap-is-2-mib
  (is (= (* 2 1024 1024) http/default-max-body))
  (let [srv (http/start! routes/routes {:host "127.0.0.1" :port 0 :env {} :sdk 'kimun.service.sdk/fns})
        url (str "http://127.0.0.1:" (:port srv) "/api/eval")]
    (try
      (let [r @(client/post url {:body (json/generate-string {"code" (apply str (repeat (+ 10 http/default-max-body) "x"))})
                                 :headers {"content-type" "application/json"}})]
        ;; the server answers 413 and closes; a client still uploading may see the reset
        ;; instead of the status. Either way the handler never ran (it would answer 200).
        (is (or (= 413 (:status r)) (some? (:error r))) (str (select-keys r [:status :error])))
        (is (not= 200 (:status r)) "a body over 2 MiB is rejected without --max-body"))
      (finally (http/stop! srv)))))
