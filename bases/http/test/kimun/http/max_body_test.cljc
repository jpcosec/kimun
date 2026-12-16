(ns kimun.http.max-body-test
  "The SERVE-4 knob: `serve --max-body BYTES` reaches http-kit's `:max-body`;
   unset, the library default (8 MiB) stands. A body over the cap is a 413
   before the handler runs; under it, the request answers normally."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.core :as http]
            [kimun.http.routes :as routes]
            [org.httpkit.client :as client]))

(defn- stub-run [_argv _env _cwd] {:envelope {:ok true :command "eval" :data {}}})

(deftest max-body-is-enforced-by-the-server
  (let [srv (http/start! routes/routes {:host "127.0.0.1" :port 0 :max-body 64
                                        :run stub-run :env {}})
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
