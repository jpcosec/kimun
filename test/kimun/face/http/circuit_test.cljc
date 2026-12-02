(ns kimun.face.http.circuit-test
  "The circuit's two read-only observations over HTTP: `GET /stores/sense` and
   `GET /stores/health` return the CLI's own `:data` and write nothing."
  (:require [babashka.fs :as fs]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is]]
            [kimun.face.http.support :as s]))

(defn- setup-decl
  "Declares one anchored claim against `doc.md` rewritten to `text`."
  [text]
  (fn [proj]
    (fs/create-dirs (str proj "/kimun"))
    (spit (str proj "/doc.md") text)
    (spit (str proj "/kimun/rules.clj")
          (str "(ns c.rules)\n"
               "(relation supports \"s\")\n"
               "(supports claim (at \"doc.md\" [\"T\"] {:type :paragraph :n 1}))\n"))))

(defn- as-json [x] (json/parse-string (json/generate-string x) true))

(deftest sense-over-http-is-the-cli-data
  (s/with-server (setup-decl "# T\n\npara two\n")
    (fn [base proj]
      (let [r (s/req :get (str base "/stores/sense"))
            cli (as-json (:data (s/run proj "stores" "sense")))]
        (is (= 200 (:status r)))
        (is (= "stores sense" (get-in r [:json :command])))
        (is (map? (get-in r [:json :data :certainty])))
        (is (vector? (get-in r [:json :data :consequences])))
        (is (= (dissoc cli :observed-at) (dissoc (get-in r [:json :data]) :observed-at)))))))

(deftest health-over-http-matches-cli-verdict
  (s/with-server (setup-decl "# T\n\npara one\n")
    (fn [base proj]
      (let [r (s/req :get (str base "/stores/health"))
            cli (as-json (:data (s/run proj "stores" "health")))]
        (is (= 200 (:status r)))
        (is (= "ok" (get-in r [:json :data :status])))
        (is (= "ok" (get-in r [:json :data :verdict])))
        (is (= cli (get-in r [:json :data]))))))
  (s/with-server (fn [proj]
                   (fs/create-dirs (str proj "/kimun"))
                   (spit (str proj "/kimun/rules.clj")
                         "(ns c.rules)\n(relation supports \"s\")\n(supports claim (at \"gone.md\" [\"T\"] {:type :paragraph :n 1}))\n"))
    (fn [base _]
      (let [r (s/req :get (str base "/stores/health"))]
        (is (= 200 (:status r)))
        (is (= "needs-human" (get-in r [:json :data :verdict])))
        (is (= 1 (count (get-in r [:json :data :missing]))))))))

(deftest observing-over-http-creates-no-store
  (s/with-server (setup-decl "# T\n\npara two\n")
    (fn [base proj]
      (is (= 200 (:status (s/req :get (str base "/stores/sense")))))
      (is (= 200 (:status (s/req :get (str base "/stores/health")))))
      (is (not (fs/exists? (str proj "/.kimun")))))))

(defn- status [method url & [token]]
  (:status (http/request (cond-> {:method method :uri url :throw false}
                           token (assoc :headers {"Authorization" (str "Bearer " token)})))))

(deftest the-circuit-routes-honor-the-token
  (s/with-server {:token "tok"} (setup-decl "# T\n\npara\n")
    (fn [base _]
      (doseq [path ["/stores/sense" "/stores/health"]]
        (is (= 401 (status :get (str base path))) path)
        (is (= 200 (status :get (str base path) "tok")) path)))))

(deftest the-circuit-routes-are-get-only
  (s/with-server (setup-decl "# T\n\npara\n")
    (fn [base _]
      (doseq [path ["/stores/sense" "/stores/health"]]
        (is (= 405 (status :post (str base path))) path)))))
