(ns kimun.http.serve-safe-test
  "`serve` is safe by default: routes confined to the project, a token outside
   loopback, and Host/Origin/Content-Type checks without a token. Every refusal
   is checked against the disk: nothing created or changed inside or outside."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.serve :as serve]
            [kimun.service.in-process :as main]
            [kimun.http.core :as h]
            [kimun.http.guard :as guard]
            [kimun.http.support :as s :refer [req with-server]]
            [kimun.test-util.interface :as ktu])
  (:import (java.net Socket)))

(def ^:private decls
  "(ns s.safe
  \"Safe projection fixture.\"
  {:iri \"urn:kimun:test:safe:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})

(rdf/type s.safe/PlainClass rdfs/Class)

(sh/NodeShape s.safe/PlainShape
  {sh/targetClass s.safe/PlainClass
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection PlainBook
  \"Plain book projection.\"
  {:class s.safe/PlainClass
   :shape s.safe/PlainShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})

(isa (files \"*.md\") s.safe/PlainClass)
")

(defn- setup [proj]
  (fs/create-dirs (fs/path proj "kimun"))
  (spit (str (fs/path proj "kimun" "safe.clj")) decls)
  (spit (str (fs/path proj "loose.md")) "# Loose\n"))

(defn- tree
  "Every file under `dir` as path -> bytes."
  [dir]
  (into {} (for [f (file-seq (fs/file dir)) :when (.isFile f)]
             [(str (fs/relativize dir (.getPath f))) (vec (fs/read-all-bytes f))])))

(defn- refused
  ([f] (refused (fn [_ _] nil) f))
  ([prep f]
   (let [outside (str (ktu/temp-dir "kimun-outside-"))]
     (spit (str (fs/path outside "secret.md")) "# Secret\n")
     (with-server setup
       (fn [base proj]
         (let [prepared (prep proj outside)
               before [(tree proj) (tree outside)]
               r (f base prepared outside)]
           {:r r :same? (= before [(tree proj) (tree outside)]) :outside outside}))))))

(defn- outside-error? [r]
  (and (= 400 (:status r)) (= "serve/path-outside-project" (get-in r [:json :error :type]))))

;; ------------------------------------------------------------ 1. confinement

(deftest vectors-2a-2b-author-save-path-outside-is-refused
  (doseq [mk [(fn [_ o] (str o "/created-abs.md"))
              (fn [_ _] "../created-dots.md")
              (fn [_ _] "sub/../../x.md")
              (fn [_ _] ".kimun/seen.edn")
              (fn [_ _] ".git/hooks/pre-commit")]]
    (let [{:keys [r same?]} (refused (fn [base proj o] (req :post (str base "/api/author/save") {:path (mk proj o) :content "# X\n"})))]
      (is (outside-error? r) (pr-str (:json r)))
      (is same? "nothing created or changed, inside or outside"))))

(deftest vector-2c-and-8-read-outside-or-through-a-symlink-is-refused
  (doseq [mk [(fn [_ o] (str o "/secret.md"))
              (fn [_ _] "../anything.md")
              (fn [proj o] (fs/create-sym-link (fs/path proj "link.md") (fs/path o "secret.md")) "link.md")
              (fn [proj o] (fs/create-sym-link (fs/path proj "dir") (fs/path o)) "dir/secret.md")
              (fn [proj o] (fs/create-sym-link (fs/path proj "dangling.md") (fs/path o "nope.md")) "dangling.md")]]
    (let [{:keys [r same?]} (refused mk (fn [base p _]
                                          (req :get (str base "/api/author/document?path=" (java.net.URLEncoder/encode p "UTF-8")))))]
      (is (outside-error? r) (pr-str (:json r)))
      (is (every? #(not (str/includes? (or (:body r) "") %)) ["Secret"]) "the outside text is not echoed")
      (is same?))))

(deftest a-symlink-directory-cannot-be-written-through
  (let [{:keys [r outside]} (refused (fn [proj o] (fs/create-sym-link (fs/path proj "out") (fs/path o)))
                                     (fn [base _ _] (req :post (str base "/api/author/save") {:path "out/new.md" :content "# X\n"})))]
    (is (outside-error? r))
    (is (not (fs/exists? (fs/path outside "new.md"))) "nothing written through the link")))

(deftest vector-2d-save-ids-that-leave-the-project-are-refused
  (doseq [id ["../viasave" "a/../../b" "..\\x" ".." "/tmp/abs" ".git/x"]]
    (let [{:keys [r same?]} (refused (fn [base _ _]
                                       (req :post (str base "/save")
                                            {:changes [{:id id :action "create" :payload {:title "T"}}]})))]
      (is (outside-error? r) id)
      (is same? id))))

(deftest legitimate-paths-inside-the-project-still-work
  (with-server setup
    (fn [base proj]
      (let [r (req :post (str base "/api/author/save") {:path "sub/dir/ok.md" :content "# Ok\n"})]
        (is (= 200 (:status r)) (pr-str (:json r)))
        (is (fs/exists? (fs/path proj "sub/dir/ok.md"))))
      (let [seen (some #(when (= "loose.md" (:path %)) (:version %))
                       (get-in (req :get (str base "/graph")) [:json :data :documents]))]
        (is (= 200 (:status (req :post (str base "/save") {:changes [{:id "loose.md" :action "update" :payload {:title "T"}
                                                                      :expected seen}]})))))
      (is (str/includes? (slurp (str (fs/path proj "loose.md"))) "# T")))))

(deftest confine-resolves-against-the-real-root
  (let [root (str (ktu/temp-dir "kimun-root-"))
        out (str (ktu/temp-dir "kimun-out-"))]
    (fs/create-sym-link (fs/path root "l") (fs/path out))
    (is (nil? (guard/confine root "a/b.md")))
    (is (some? (guard/confine root "l/x.md")))
    (is (some? (guard/confine root "/etc/passwd")))
    (is (some? (guard/confine root "a/../../b")))
    (is (some? (guard/confine root ".GIT/config")))
    (is (nil? (guard/confine (str root "/l/../") "ok.md")) "the root itself is whatever the server was started in")))

;; ------------------------------------------------------------ 2. startup

(deftest startup-needs-a-token-outside-loopback-and-for-cors
  (doseq [host ["0.0.0.0" "192.168.1.5" "::" "example.org" "128.0.0.1"]]
    (is (= :cli/usage (:type (ex-data (try (guard/check-config! {:host host}) (catch Exception e e))))) host))
  (doseq [host [nil "127.0.0.1" "127.9.9.9" "localhost" "LOCALHOST" "::1" "[::1]"]]
    (is (= {:host host} (guard/check-config! {:host host})) (str host)))
  (is (= {:host "0.0.0.0" :token "t"} (guard/check-config! {:host "0.0.0.0" :token "t"})) "a token lifts the host rule")
  (is (= :cli/usage (:type (ex-data (try (guard/check-config! {:cors? true}) (catch Exception e e))))) "--cors without a token")
  (is (= {:cors? true :token "t"} (guard/check-config! {:cors? true :token "t"})))
  (is (= :cli/usage (:type (ex-data (try (guard/check-config! {:token ""}) (catch Exception e e))))) "empty token"))

(defn- dispatch-failure [opts env]
  (let [f (future (try (serve/dispatch nil [] opts {:env env :cwd "."}) (catch Exception e e)))
        r (deref f 4000 ::started)]
    (if (instance? Throwable r) {:data (ex-data r) :message (ex-message r)} {:data r})))

(deftest the-serve-command-refuses-before-opening-any-socket
  (let [{:keys [data message]} (dispatch-failure {:host "192.0.2.1" :port "0"} {})]
    (is (= :cli/usage (:type data)))
    (is (str/includes? message "--token") "the message says how to fix it"))
  (is (= :cli/usage (:type (:data (dispatch-failure {:token "" :port "0"} {})))))
  (is (= :cli/usage (:type (:data (dispatch-failure {:token "" :port "0"} {"KIMUN_SERVE_TOKEN" "real"})))) "an empty flag does not fall back to the env")
  (is (= :cli/usage (:type (:data (dispatch-failure {:port "0"} {"KIMUN_SERVE_TOKEN" ""})))))
  (is (= :cli/usage (:type (:data (dispatch-failure {:cors true :port "0"} {}))))))

(deftest loopback-names
  (doseq [h ["127.0.0.1" "127.255.255.255" "localhost" "::1" "[::1]"]] (is (guard/loopback-host? h) h))
  (doseq [h ["0.0.0.0" "127.0.0.256" "127.0.0" "10.0.0.1" "localhost.evil.com" "127.0.0.1.evil.com" "" nil]]
    (is (not (guard/loopback-host? h)) (str h))))

(deftest token-comparison-is-exact-and-length-blind
  (let [eq @#'h/constant-time=]
    (is (true? (eq "s3cret" "s3cret")))
    (is (true? (eq "señal-ñ" "señal-ñ")))
    (is (false? (eq "s3cret" "s3creT")))
    (is (false? (eq "s3cret" "s3cre")))
    (is (false? (eq "s3cret" "s3cretx")))
    (is (false? (eq "" "x")))))

;; ------------------------------------------------------------ 3. Host / Origin / Content-Type

(defn- raw [port {:keys [method path headers body] :or {method "GET" path "/"}}]
  (with-open [sock (Socket. "127.0.0.1" (int port))]
    (let [out (.getOutputStream sock)
          bs (when body (.getBytes ^String body "UTF-8"))]
      (.write out (.getBytes (str method " " path " HTTP/1.1\r\n"
                                  (str/join (for [[k v] headers] (str k ": " v "\r\n")))
                                  (when bs (str "Content-Length: " (count bs) "\r\n"))
                                  "Connection: close\r\n\r\n") "UTF-8"))
      (when bs (.write out bs))
      (.flush out)
      (let [resp (slurp (.getInputStream sock))
            [head body] (str/split resp #"\r\n\r\n" 2)]
        {:status (parse-long (second (re-find #"^HTTP/1.1 (\d+)" head))) :body body}))))

(defn- port-of [base] (parse-long (re-find #"\d+$" base)))

(deftest vector-7c-a-foreign-host-is-refused-without-a-token
  (with-server setup
    (fn [base proj]
      (let [port (port-of base)
            create (fn [host] (raw port {:method "POST" :path "/api/author/save" :body "{\"path\":\"rb.md\",\"content\":\"# T\\n\"}"
                                         :headers {"Host" host "Content-Type" "application/json"}}))
            before (tree proj)]
        (doseq [host ["evil.example" (str "evil.example:" port) "localhost.evil.com" (str "127.0.0.1:" (inc port)) "127.0.0.1"]]
          (let [r (create host)]
            (is (= 403 (:status r)) host)
            (is (str/includes? (:body r) "serve/host-not-allowed") host)))
        (is (= before (tree proj)) "no document written")
        (doseq [host [(str "127.0.0.1:" port) (str "localhost:" port) (str "[::1]:" port)]]
          (is (= 200 (:status (raw port {:path "/health" :headers {"Host" host}}))) host))))))

(defn- http-post [base origin]
  (s/req* :post (str base "/api/author/save") {"Origin" origin} "{\"path\":\"csrf.md\",\"content\":\"# T\\n\"}"))

(deftest vector-7b-a-foreign-origin-is-refused-for-reads-and-writes
  (with-server setup
    (fn [base proj]
      (let [port (port-of base)
            evil {"Origin" "http://evil.example"}
            before (tree proj)]
        (doseq [o ["http://evil.example" "null" (str "http://127.0.0.1:" (inc port)) "https://127.0.0.1" "http://127.0.0.1.evil.com"]]
          (let [post (http-post base o)
                get (:status (s/req* :get (str base "/stores/health") {"Origin" o}))]
            (is (= 403 (:status post)) o)
            (is (= "serve/origin-not-allowed" (get-in post [:json :error :type])) o)
            (is (= 403 get) o)))
        (is (= before (tree proj)) "the cross-origin write did not happen")
        (testing "own origin, no origin and /health pass"
          (is (= 200 (:status (s/req* :get (str base "/stores/health") {"Origin" (str "http://127.0.0.1:" port)}))))
          (is (= 200 (:status (s/req* :get (str base "/stores/health") {"Origin" (str "http://localhost:" port)}))))
          (is (= 200 (:status (s/req* :get (str base "/stores/health") {}))))
          (is (= 200 (:status (s/req* :get (str base "/health") evil)))))))))

(deftest vector-7b-a-simple-form-post-is-refused-by-content-type
  (with-server setup
    (fn [base proj]
      (let [before (tree proj)
            r (s/req* :post (str base "/api/author/save") {"Content-Type" "text/plain"} "{\"path\":\"csrf.md\",\"content\":\"# T\\n\"}")]
        (is (= 415 (:status r)))
        (is (= "serve/unsupported-media-type" (get-in r [:json :error :type])))
        (is (= 415 (:status (s/req* :post (str base "/api/author/save") {"Content-Type" "application/x-www-form-urlencoded"} "name=a"))))
        (is (= 415 (:status (s/req* :post (str base "/api/author/save") {} "{\"path\":\"csrf.md\",\"content\":\"# T\\n\"}"))) "no content type")
        (is (= before (tree proj)))
        (is (= 200 (:status (s/req* :post (str base "/api/author/save") {"Content-Type" "Application/JSON; charset=utf-8"} "{\"path\":\"ok.md\",\"content\":\"# T\\n\"}"))))))))

(deftest with-a-token-and-cors-the-origin-rule-relaxes-only-as-cors-did
  (with-server {:token "tok" :cors? true} setup
    (fn [base _]
      (let [auth {"Authorization" "Bearer tok" "Origin" "http://app.example"}]
        (is (= 200 (:status (s/req* :get (str base "/stores/health") auth))) "cors + token: a foreign origin with the token passes")
        (is (= 401 (:status (s/req* :get (str base "/stores/health") (dissoc auth "Authorization")))) "...and without it is still 401"))))
  (with-server {:token "tok"} setup
    (fn [base _]
      (is (= 403 (:status (s/req* :get (str base "/stores/health") {"Authorization" "Bearer tok" "Origin" "http://app.example"})))
          "token without --cors: still no foreign origin")
      (is (= 200 (:status (s/req* :get (str base "/stores/health") {"Authorization" "Bearer tok"})))))))
