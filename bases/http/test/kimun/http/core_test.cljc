(ns kimun.http.core-test
  "The HTTP surface (`kimun.face.http.core`): real requests against a server on a
   free port over a temporary projection project, plus direct calls of the handler."
  (:require [babashka.fs :as fs]
            [kimun.command.interface :as command]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.serve :as serve]
            [kimun.service.in-process :as main]
            [kimun.http.core :as h]
            [kimun.test-util.interface :as ktu]))

(def ^:private env {"USER" "tester"})
(def ^:private token "s3cret-token")

(def ^:private decl-source
  "(ns s.rules
  \"Note projection fixture.\"
  {:iri \"urn:kimun:test:s:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})

(rdf/type s.rules/Note rdfs/Class)

(sh/NodeShape s.rules/NoteShape
  {sh/targetClass s.rules/Note
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection NoteDoc
  \"Note doc projection.\"
  {:class s.rules/Note
   :shape s.rules/NoteShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})

(isa (files \"notes/*.md\") s.rules/Note)
")

(defn- project
  "A temp project with declarations and one note `notes/doc.md`."
  []
  (let [proj (str (ktu/temp-dir "kimun-serve-test-"))]
    (fs/create-dirs (fs/path proj "kimun"))
    (fs/create-dirs (fs/path proj "notes"))
    (spit (str (fs/path proj "kimun" "rules.clj")) decl-source)
    (spit (str (fs/path proj "notes" "doc.md")) "# T\n")
    proj))

(defn- with-server
  "Calls `(f base-url proj)` against a running server; always stops it."
  [config f]
  (let [proj (project)
        server (h/start! (merge {:cwd proj :env env :token nil :sdk 'kimun.service.sdk/fns} config))]
    (try (f (str "http://127.0.0.1:" (:port server)) proj)
         (finally (h/stop! server)))))

(defn- req
  ([method url] (req method url nil nil))
  ([method url tok body]
   (let [r (http/request (cond-> {:method method :uri url :throw false}
                           tok (assoc :headers {"Authorization" (str "Bearer " tok)})
                           body (-> (assoc :body body) (assoc-in [:headers "Content-Type"] "application/json"))))]
     (assoc r :json (when-not (str/blank? (:body r)) (try (json/parse-string (:body r) true) (catch Exception _ nil)))))))

(deftest port-zero-picks-a-free-port
  (with-server {} (fn [base _] (is (re-find #":\d{4,5}$" base)) (is (not (str/ends-with? base ":0"))))))

(deftest health-reports-sosten-verdict
  (with-server {} (fn [base _]
                    (let [r (req :get (str base "/health"))]
                      (is (= 200 (:status r)))
                      (is (true? (get-in r [:json :ok])))
                      (is (= {:verdict "ok" :status "ok" :moved [] :loose [] :missing [] :unreadable 0}
                             (get-in r [:json :data])))))))

(deftest retired-and-unknown-routes-are-404
  (with-server {} (fn [base _]
                    (doseq [p ["/nope" "/stores" "/stores/check" "/stores/links" "/docs" "/models" "/find" "/edges"]]
                      (let [r (req :get (str base p))]
                        (is (= 404 (:status r)) p)
                        (is (= "serve/unknown-route" (get-in r [:json :error :type])) p))))))

(deftest content-type-is-json
  (with-server {} (fn [base _]
                    (is (= "application/json; charset=utf-8" (get-in (req :get (str base "/stores/health")) [:headers "content-type"])))
                    (is (= "application/json; charset=utf-8" (get-in (req :get (str base "/nope")) [:headers "content-type"]))))))

(deftest method-not-allowed-is-405
  (with-server {} (fn [base _]
                    (let [r (req :post (str base "/health"))]
                      (is (= 405 (:status r)))
                      (is (= "GET" (get-in r [:headers "allow"])))
                      (is (= "serve/method-not-allowed" (get-in r [:json :error :type]))))
                    (is (= 405 (:status (req :put (str base "/health"))))))))

(deftest bad-json-body-is-400
  (with-server {} (fn [base _]
                    (doseq [b ["{not json" "[1,2]" "\"s\""]]
                      (let [r (req :post (str base "/api/author/save") nil b)]
                        (is (= 400 (:status r)) b)
                        (is (= "serve/bad-json" (get-in r [:json :error :type]))))))))

(deftest malformed-write-body-is-400
  (with-server {} (fn [base _]
                    (doseq [b [{} {:path ""} {:path "notes/doc.md"}]]
                      (let [r (req :post (str base "/api/author/save") nil (json/generate-string b))]
                        (is (= 400 (:status r)) (pr-str b)))))))

;; ------------------------------------------------------------------ auth

(deftest serve-without-token-stays-open
  (with-server {} (fn [base _]
                    (is (= 200 (:status (req :get (str base "/health")))))
                    (is (= 200 (:status (req :get (str base "/schema")))))
                    (is (= 200 (:status (req :post (str base "/api/author/save") nil
                                             (json/generate-string {:path "notes/second.md" :content "# Second\n"}))))))))

(deftest serve-with-token-requires-the-bearer-token
  (with-server {:token token} (fn [base _]
                                (let [r (req :get (str base "/health"))]
                                  (is (= 401 (:status r)))
                                  (is (= {:ok false :error {:type "serve/unauthorized" :message "unauthorized" :data {}} :exit 6} (:json r))))
                                (is (= 401 (:status (req :get (str base "/health") "wrong" nil))))
                                (is (= 200 (:status (req :get (str base "/health") token nil))))
                                (is (= 200 (:status (req :get (str base "/stores/health") token nil)))))))

(deftest token-blocks-writes-and-leaves-project-untouched
  (with-server {:token token}
    (fn [base proj]
      (let [body (json/generate-string {:path "notes/created.md" :content "# Created\n"})]
        (is (= 401 (:status (req :post (str base "/api/author/save") nil body))))
        (is (not (fs/exists? (fs/path proj "notes" "created.md"))))
        (is (= 200 (:status (req :post (str base "/api/author/save") token body))))
        (is (fs/exists? (fs/path proj "notes" "created.md")))))))

(deftest options-preflight-is-exempt-from-auth
  (with-server {:token token :cors? true}
    (fn [base _]
      (let [r (req :options (str base "/api/author/save"))]
        (is (= 204 (:status r)))
        (is (= "*" (get-in r [:headers "access-control-allow-origin"])))))))

(deftest env-var-configures-the-token-when-the-flag-is-absent
  (is (= "KIMUN_SERVE_TOKEN" h/env-var))
  (is (nil? (h/resolve-token nil {})))
  (is (= token (h/resolve-token nil {"KIMUN_SERVE_TOKEN" token})))
  (is (= "flag-wins" (h/resolve-token "flag-wins" {"KIMUN_SERVE_TOKEN" token})))
  (doseq [[flag e] [["" {}] ["" {"KIMUN_SERVE_TOKEN" token}] [nil {"KIMUN_SERVE_TOKEN" ""}]]]
    (is (= :cli/usage (:type (ex-data (try (h/resolve-token flag e) (catch Exception x x))))) (pr-str flag e))))

;; ------------------------------------------------------------------ CORS

(deftest cors-headers-when-enabled-and-404-preflight-when-not
  (with-server {:cors? true :token token}
    (fn [base _]
      (let [r (req :get (str base "/health") token nil)]
        (is (= "*" (get-in r [:headers "access-control-allow-origin"])))
        (is (= "GET, POST, OPTIONS" (get-in r [:headers "access-control-allow-methods"])))
        (is (str/includes? (get-in r [:headers "access-control-allow-headers"]) "Authorization")))))
  (with-server {}
    (fn [base _]
      (is (nil? (get-in (req :get (str base "/health")) [:headers "access-control-allow-origin"])))
      (let [r (req :options (str base "/health"))]
        (is (= 404 (:status r)))
        (is (= "CORS disabled" (get-in r [:json :error :message])))))))

;; ------------------------------------------------------------ handler, no socket

(defn- stub-run [argv _env _cwd _base] {:envelope {:ok true :command "stub" :data {:argv argv}}})

(defn- call [routes config request]
  (let [resp ((h/handler routes config) request)]
    (assoc resp :json (when (seq (:body resp)) (json/parse-string (:body resp) true)))))

(deftest status-mapping
  (is (= 200 (h/status-of {:ok true})))
  (is (= {1 404 2 409 3 422 4 409 5 500 6 400 7 403 70 500 99 500}
         (into {} (for [e [1 2 3 4 5 6 7 70 99]] [e (h/status-of {:ok false :exit e})])))))

(deftest a-new-route-is-one-table-entry
  (let [rs (conj h/routes
                 {:method :get :path "/things/:id" :handler (fn [r _] {:ok true :data {:id (get-in r [:path-params :id])}})}
                 {:method :get :path "/files/*" :handler (fn [r _] {:ok true :data (get-in r [:path-params :*])})}
                 {:method :get :path "/boom" :handler (fn [_ _] (throw (ex-info "bad" {})))}
                 {:method :get :path "/teapot" :handler (fn [_ _] {:status 418 :body "{}"})})]
    (is (= {:id "a b"} (:data (:json (call rs {} {:request-method :get :uri "/things/a%20b"})))))
    (is (= "x/y" (:data (:json (call rs {} {:request-method :get :uri "/files/x/y"})))))
    (is (= 500 (:status (call rs {} {:request-method :get :uri "/boom"}))))
    (is (= 418 (:status (call rs {} {:request-method :get :uri "/teapot"}))))))

(deftest command-route-builds-argv-from-the-request
  (with-redefs [command/run stub-run]
    (let [cfg {:env {} :cwd "."}
          argv #(get-in (call h/routes cfg %) [:json :data :argv])]
      (is (= ["stores" "health" "--format" "json"]
             (argv {:request-method :get :uri "/stores/health"})))
      (is (= ["plugins" "list" "--format" "json"]
             (argv {:request-method :get :uri "/plugins"})))
      (is (= ["extract" "NoteDoc" "--input" "notes/doc.md" "--format" "json"]
             (argv {:request-method :get :uri "/extract" :query-string "model=NoteDoc&doc=notes%2Fdoc.md"}))))))

(deftest api-routes-are-one-sdk-call-each
  (with-redefs [command/run stub-run]
    (let [cfg {:env {} :cwd "."}
          expr #(second (drop-while (partial not= "--") (get-in (call h/routes cfg %) [:json :data :argv])))
          post (fn [uri body] {:request-method :post :uri uri :headers {"content-type" "application/json"}
                               :body (json/generate-string body)})]
      (is (= "(write-file! \"notes/a.md\" \"# A\\n\" {:expected-hash \"absent\"})"
             (expr (post "/api/author/save" {:path "notes/a.md" :content "# A\n"}))))
      (is (= "(save-blocks! \"notes/a.md\" [{:content \"# A\"}] {:expected-hash \"abc\"})"
             (expr (post "/api/author/save" {:path "notes/a.md" :blocks [{:content "# A"}] :expected_hash "abc"}))))
      (let [e (expr (post "/api/author/edit" {:path "notes/a.md" :edits [{:old "A" :new "B"}] :expected_hash "abc" :actor "alice"}))]
        (is (str/starts-with? e "(edit-file! \"notes/a.md\" ["))
        (is (str/includes? e "\"A\""))
        (is (str/includes? e "\"B\""))
        (is (str/includes? e ":expected-hash \"abc\""))
        (is (str/includes? e ":actor \"alice\"")))
      (is (= "(type-report)" (expr {:request-method :get :uri "/api/types"}))))))

(deftest handler-auth-and-errors-without-a-socket
  (with-redefs [command/run stub-run]
    (let [cfg {:token token}]
      (is (= 401 (:status (call h/routes cfg {:request-method :get :uri "/nope"}))) "auth runs before routing")
      (is (= 404 (:status (call h/routes cfg {:request-method :get :uri "/nope" :headers {"authorization" (str "Bearer " token)}}))))
      (is (= 401 (:status (call h/routes cfg {:request-method :get :uri "/stores/health" :headers {"authorization" token}}))) "scheme required")
      (is (= 204 (:status (call h/routes (assoc cfg :cors? true) {:request-method :options :uri "/stores/health"}))))
      (is (= 405 (:status (call h/routes {} {:request-method :delete :uri "/stores/health"}))))
      (is (= 400 (:status (call h/routes {} {:request-method :post :uri "/api/author/save" :headers {"content-type" "application/json"} :body "nope"})))))))

;; ------------------------------------------------------------ the serve group

(deftest serve-group-usage-failures
  (let [ctx {:env env :cwd "."}]
    (is (= 6 (:exit (serve/dispatch "stop" [] {} ctx))))
    (is (= "cli/usage" (get-in (serve/dispatch "stop" [] {} ctx) [:error :type])))
    (doseq [p ["x" "-1" "70000" "1.5"]]
      (is (= :cli/usage (:type (ex-data (try (serve/dispatch nil [] {:port p} ctx) (catch Exception e e))))) p))
    (doseq [mb ["x" "0" "-5"]]
      (is (= :cli/usage (:type (ex-data (try (serve/dispatch nil [] {:max-body mb} ctx) (catch Exception e e))))) mb))
    (is (= #{:port :host :token :cors :max-body} (set (keys serve/spec))))))
