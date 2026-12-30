(ns kimun.cli.sdk.core-test
  "Tests for Ring 3 S-expression SDK, authoring block decomposition/recomposition,
   CLI `eval --stdin`/`-f`, MCP tools, and HTTP `/api/*` endpoints."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.service.sdk :as service-sdk]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.http.core :as http]
            [kimun.mcp.mcp :as mcp]
            [kimun.session-command.interface :as plugin]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.support.interface.support :as support]))

(def ^:private test-sdk
  "The SDK of the sessions under test."
  service-sdk/fns)

(defn- setup-sample-project []
  (let [dir (fs/create-temp-dir {:prefix "kimun-sexpr-sdk-"})]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "src"))
    (spit (str (fs/path dir "guide.md"))
          "# Guia\n\nParrafo inicial.\n\n## Detalles\n\nSegundo bloque.\n")
    (spit (str (fs/path dir "src" "core.clj"))
          "(ns demo.core\n  \"Modulo principal.\")\n\n(defn greet\n  \"Saluda.\"\n  [who]\n  (str \"hola \" who))\n")
    (spit (str (fs/path dir "kimun" "model.clj"))
          (str "(ns demo.model)\n"
               "(def-type DocNote {:kind :document :sections [\"Detalles\"]})\n"
               "(def-type PureFn {:kind :defn :has-docstring? true})\n"
               "(type-of (at \"guide.md\") DocNote)\n"
               "(type-of (at \"src/core.clj\" {:defn \"greet\"}) PureFn)\n"
               "(generated \"out/resumen.md\"\n"
               "  (fn [ask]\n"
               "    [{:id \"intro\"\n"
               "      :text ((:text ask) (at \"guide.md\" [\"Guia\"] {:type :paragraph :n 1}))\n"
               "      :anchor (at \"guide.md\" [\"Guia\"] {:type :paragraph :n 1})}]))\n"))
    dir))

(deftest authoring-decomposes-markdown-and-clojure-blocks
  (let [dir (setup-sample-project)]
    (try
      (project-session/with-project-session (str dir) {:memory true}
        (fn [{:keys [session]}]
          (let [doc-md (authoring/decompose-document host/host (str dir) (:db session) nil nil "guide.md")
                md-res (plugin/eval-command ["(decompose-doc \"guide.md\")"] {:sdk test-sdk :memory true} {:cwd (str dir)})
                clj-res (plugin/eval-command ["(decompose-doc \"src/core.clj\")"] {:sdk test-sdk :memory true} {:cwd (str dir)})
                md-data (get-in md-res [:data :value])
                clj-data (get-in clj-res [:data :value])]
            (is (true? (:ok md-res)))
            (is (= "markdown" (:kind md-data)))
            (is (= 4 (count (:blocks md-data))))
            (is (= ["Guia"] (get-in md-data [:blocks 0 :locator 0])))
            (is (= [["Guia"] {:type :paragraph :n 1}] (get-in md-data [:blocks 1 :locator])))
            (is (= "clojure" (:kind clj-data)))
            (is (= ["ns" "defn"] (mapv :kind (:blocks clj-data))))
            (is (= [{:defn "greet"}] (get-in clj-data [:blocks 1 :locator])))
            (is (= [{:docstring "greet"}] (get-in clj-data [:blocks 1 :docstring-locator])))
            (is (= "PureFn" (get-in clj-data [:blocks 1 :types 0 :type]))))))
      (finally
        (fs/delete-tree dir)))))

(deftest sexpr-sdk-read-graph-types-and-write-roundtrip
  (let [dir (setup-sample-project)]
    (try
      (let [res-ro (main/run ["eval" "--read-only" "--" "(write-file! \"guide.md\" \"x\")"] {} (str dir))
            res-cat (main/run ["eval" "--read-only" "--" "(sdk-catalog)"] {} (str dir))
            res-graph (main/run ["eval" "--read-only" "--" "(graph-data {:limit 50})"] {} (str dir))
            res-types (main/run ["eval" "--read-only" "--" "(check-types)"] {} (str dir))
            res-save (main/run ["eval" "--" "(save-blocks! \"guide.md\" [{:content \"# Guia\"} {:content \"Parrafo editado.\"} {:content \"## Detalles\"} {:content \"Segundo editado.\"}])"]
                               {} (str dir))
            res-decl (main/run ["eval" "--" "(declare-add! \"kimun/extra.clj\" '(type-of (at \"src/core.clj\" {:ns \"demo.core\"}) PureFn))"]
                               {} (str dir))
            file-res (let [f (str (fs/path dir "script.clj"))]
                       (spit f "(do (list-files) (count (list-files)))")
                       (main/run ["eval" "-f" f] {} (str dir)))
            stdin-res (with-in-str "(+ 20 22)"
                        (main/run ["eval" "--stdin" "--read-only"] {} (str dir)))]
        (is (false? (get-in res-ro [:envelope :ok])))
        (is (= "eval/read-only" (get-in res-ro [:envelope :error :type])))
        (is (true? (get-in res-cat [:envelope :ok])))
        (is (some #(= "decompose-doc" (:name %)) (get-in res-cat [:envelope :data :value :sdk])))
        (is (true? (get-in res-graph [:envelope :ok])))
        (is (pos? (count (get-in res-graph [:envelope :data :value :nodes]))))
        (is (true? (get-in res-types [:envelope :ok])))
        (is (true? (get-in res-types [:envelope :data :value :ok?])))
        (is (true? (get-in res-save [:envelope :ok])))
        (is (str/includes? (slurp (str (fs/path dir "guide.md"))) "Segundo editado."))
        (is (true? (get-in res-decl [:envelope :ok])))
        (is (true? (get-in res-decl [:envelope :data :value :added])))
        (is (str/includes? (slurp (str (fs/path dir "kimun" "extra.clj"))) "(ns kimun.extra)"))
        (is (= 5 (get-in file-res [:envelope :data :value])))
        (is (= 42 (get-in stdin-res [:envelope :data :value]))))
      (finally
        (fs/delete-tree dir)))))

(deftest http-and-mcp-expose-unified-sexpr-and-authoring-endpoints
  (let [dir (setup-sample-project)]
    (try
      (let [h (http/handler http/routes {:cwd (str dir) :env {"KIMUN_AUTHOR" "Http Autor"} :sdk 'kimun.service.sdk/fns})
            get-json (fn [uri]
                       (let [[path qs] (str/split uri #"\?" 2)
                             r (h (cond-> {:request-method :get :uri path :headers {"host" "127.0.0.1"}}
                                    qs (assoc :query-string qs)))]
                         {:status (:status r) :body (json/parse-string (:body r) true)}))
            post-json (fn [uri payload]
                        (let [r (h {:request-method :post
                                    :uri uri
                                    :headers {"host" "127.0.0.1" "content-type" "application/json"}
                                    :body (json/generate-string payload)})]
                          {:status (:status r) :body (json/parse-string (:body r) true)}))
            g-res (get-json "/api/graph")
            d-res (get-json "/api/author/document?path=src/core.clj")
            e-ro (post-json "/api/eval" {:code "(write-file! \"guide.md\" \"nope\")" :write false})
            s-res (post-json "/api/author/save" {:path "guide.md"
                                                 :expected_hash (get-in (get-json "/api/author/document?path=guide.md") [:body :data :value :content-hash])
                                                 :blocks [{:id "b-0" :content "# Guia"}
                                                          {:id "b-1" :content "Nuevo."}
                                                          {:id "b-2" :content "## Detalles"}
                                                          {:id "b-3" :content "Cierre."}]})
            dec-res (post-json "/api/author/declare" {:to "kimun/model.clj"
                                                      :form "(type-of (at \"guide.md\" [\"Guia\" \"Detalles\"]) DocNote)"})
            mcp-ctx {:env {} :cwd (str dir) :version "test" :sdk 'kimun.service.sdk/fns}
            mcp-cat (json/parse-string
                     (mcp/handle-line (json/generate-string {"jsonrpc" "2.0" "id" 1 "method" "tools/call"
                                                             "params" {"name" "kimun_sexpr_catalog" "arguments" {}}})
                                      mcp-ctx))]
        (is (= 200 (:status g-res)))
        (is (pos? (count (get-in g-res [:body :data :value :edges]))))
        (is (= 200 (:status d-res)))
        (is (= "clojure" (get-in d-res [:body :data :value :kind])))
        (is (= 422 (:status e-ro)))
        (is (= 200 (:status s-res)))
        (is (str/includes? (slurp (str (fs/path dir "guide.md"))) "Cierre."))
        (is (= 200 (:status dec-res)))
        (is (true? (get-in dec-res [:body :data :value :added])))
        (is (re-find #"\n\^\{:by \"Http Autor\" :at \"[^\"]+\"\} \(type-of \(at \"guide.md\"" (slurp (str (fs/path dir "kimun" "model.clj"))))
            "the HTTP entry signs what it writes with its author")
        (is (false? (get-in mcp-cat ["result" "isError"]))))
      (finally
        (fs/delete-tree dir)))))

(defn- sha256-of-file
  "Hex SHA-256 of the exact bytes of `f`, computed independently of kimun."
  [f]
  (let [d (.digest (java.security.MessageDigest/getInstance "SHA-256") (fs/read-all-bytes f))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) d))))

(deftest web-save-over-an-existing-file-needs-the-hash-of-what-was-read
  (let [dir (setup-sample-project)
        guide (str (fs/path dir "guide.md"))]
    (try
      (let [h (http/handler http/routes {:cwd (str dir) :env {} :sdk 'kimun.service.sdk/fns})
            save (fn [payload]
                   (let [r (h {:request-method :post
                               :uri "/api/author/save"
                               :headers {"host" "127.0.0.1" "content-type" "application/json"}
                               :body (json/generate-string payload)})]
                     {:status (:status r) :body (json/parse-string (:body r) true)}))
            read-hash (sha256-of-file guide)
            before (slurp guide)]
        (doseq [body [{:content "pisado"} {:blocks [{:content "pisado"}]}
                      {:content "pisado" :expected_hash (apply str (repeat 64 "0"))}
                      {:blocks [{:content "pisado"}] :expected-hash (apply str (repeat 64 "0"))}]]
          (let [r (save (assoc body :path "guide.md"))]
            (is (= 409 (:status r)) (pr-str body (:body r)))
            (is (= "authoring/conflict" (get-in r [:body :error :type])))
            (is (= before (slurp guide)) "nothing written")))
        (is (= 200 (:status (save {:path "guide.md" :content "# Uno\n" :expected_hash read-hash}))))
        (is (= "# Uno\n" (slurp guide)))
        (is (= 409 (:status (save {:path "guide.md" :content "# Dos\n" :expected_hash read-hash}))) "the second save of one read")
        (is (= 200 (:status (save {:path "nuevo.md" :content "# Nuevo\n"}))) "a new file needs none")
        (is (= 409 (:status (save {:path "nuevo.md" :content "# Otro\n"})))))
      (finally
        (fs/delete-tree dir)))))

(deftest authoring-writes-reject-stale-expected-hash
  (let [dir (setup-sample-project)
        guide (str (fs/path dir "guide.md"))
        rules (str (fs/path dir "kimun" "model.clj"))
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (let [read-hash (get-in (run-eval "(decompose-doc \"guide.md\")") [:data :value :content-hash])
            _ (is (= (sha256-of-file guide) read-hash))
            external "# Guia\n\nCambiado por otra sesion.\n"
            _ (spit guide external)
            stale-blocks (run-eval (str "(save-blocks! \"guide.md\" [{:content \"# Guia\"} {:content \"Mi borrador.\"}] {:expected-hash \"" read-hash "\"})"))
            stale-write (run-eval (str "(write-file! \"guide.md\" \"pisado\" {:expected-hash \"" read-hash "\"})"))]
        (testing "a stale hash fails with authoring/conflict and leaves the file untouched"
          (is (= "authoring/conflict" (get-in stale-blocks [:error :type])))
          (is (= 4 (:exit stale-blocks)))
          (is (= {:path "guide.md" :expected read-hash :actual (sha256-of-file guide)}
                 (select-keys (get-in stale-blocks [:error :data]) [:path :expected :actual])))
          (is (= "authoring/conflict" (get-in stale-write [:error :type])))
          (is (= external (slurp guide))))
        (testing "the current hash writes, and the returned hash allows a second save"
          (let [fresh (sha256-of-file guide)
                ok1 (run-eval (str "(save-blocks! \"guide.md\" [{:content \"# Guia\"} {:content \"Mi borrador.\"}] {:expected-hash \"" fresh "\"})"))
                h2 (get-in ok1 [:data :value :document :content-hash])
                _ (is (= (sha256-of-file guide) h2) "save-blocks! returns the hash of what it wrote")
                ok2 (run-eval (str "(write-file! \"guide.md\" \"# Guia\\n\\nSegunda.\\n\" {:expected-hash \"" h2 "\"})"))]
            (is (true? (:ok ok1)))
            (is (true? (:ok ok2)))
            (is (= "# Guia\n\nSegunda.\n" (slurp guide)))))
        (testing "declare-add! with a stale hash appends to the file as it is now"
          ;; docs/v2/principios.md, Editar: adding is only appending, so a
          ;; change made elsewhere in the file is kept, not a reason to refuse.
          (let [h0 (sha256-of-file rules)
                external (str (slurp rules) "(def-type Otro {:kind :document})\n")
                _ (spit rules external)
                res (run-eval (str "(declare-add! \"kimun/model.clj\" '(type-of (at \"src/core.clj\" {:ns \"demo.core\"}) PureFn) {:expected-hash \"" h0 "\"})"))]
            (is (true? (:ok res)) (pr-str (:error res)))
            (is (true? (get-in res [:data :value :merged])))
            (is (= (str external "(type-of (at \"src/core.clj\" {:ns \"demo.core\"}) PureFn)\n") (slurp rules)))))
        (testing "declare-add! with a stale hash over a file that no longer reads writes nothing"
          (let [h0 (sha256-of-file rules)
                broken (str (slurp rules) "(def-type Roto\n")
                _ (spit rules broken)
                res (run-eval (str "(declare-add! \"kimun/model.clj\" '(def-type Nuevo {:kind :document}) {:expected-hash \"" h0 "\"})"))]
            (is (= "declare/syntax" (get-in res [:error :type])) (pr-str res))
            (is (= broken (slurp rules))))))
      (finally
        (fs/delete-tree dir)))))

(deftest stale-saves-with-base-merge-or-show-the-clash
  ;; docs/v2/principios.md, Editar: a change is applied over the version that
  ;; was seen, keeps what someone else touched elsewhere and shows the clash
  ;; only when both touched the same lines.
  (let [dir (setup-sample-project)
        guide (str (fs/path dir "guide.md"))
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))
        seen-doc (fn [] (get-in (run-eval "(decompose-doc \"guide.md\")") [:data :value]))]
    (try
      (testing "a change in another paragraph is kept: the merge is written"
        (let [{base :content h :content-hash} (seen-doc)
              _ (spit guide "# Guia\n\nParrafo inicial.\n\n## Detalles\n\nSegundo bloque, de fuera.\n")
              res (run-eval (str "(save-blocks! \"guide.md\" [{:content \"# Guia\"} {:content \"Parrafo mio.\"} {:content \"## Detalles\"} {:content \"Segundo bloque.\"}]"
                                 " {:expected-hash \"" h "\" :base " (pr-str base) "})"))
              v (get-in res [:data :value])]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (true? (:merged v)))
          (is (= "# Guia\n\nParrafo mio.\n\n## Detalles\n\nSegundo bloque, de fuera.\n" (slurp guide)))
          (is (= (sha256-of-file guide) (get-in v [:document :content-hash])))))
      (testing "a change in the same paragraph fails with the clash and writes nothing"
        (let [{base :content h :content-hash} (seen-doc)
              external "# Guia\n\nParrafo de fuera.\n\n## Detalles\n\nSegundo bloque, de fuera.\n"
              _ (spit guide external)
              res (run-eval (str "(write-file! \"guide.md\" " (pr-str (str/replace base "Parrafo mio." "Parrafo mio otra vez."))
                                 " {:expected-hash \"" h "\" :base " (pr-str base) "})"))]
          (is (= "authoring/conflict" (get-in res [:error :type])) (pr-str res))
          (is (= [{:base-from 2 :base-to 3 :ours ["Parrafo mio otra vez."] :theirs ["Parrafo de fuera."]}]
                 (get-in res [:error :data :conflicts])))
          (is (= external (slurp guide)))))
      (finally
        (fs/delete-tree dir)))))

(deftest writes-to-declarations-are-checked-before-writing
  ;; docs/v2/principios.md, Editar: a change is proposed, checked and only
  ;; written if it passes. A write that would leave kimun/*.clj unreadable
  ;; fails with the declare/* error and leaves the file as it was.
  (let [dir (setup-sample-project)
        model (str (fs/path dir "kimun" "model.clj"))
        before (slurp model)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (testing "save-blocks! that would not read: declare/unresolved, nothing written"
        (let [res (run-eval "(save-blocks! \"kimun/model.clj\" [{:content \"(ns demo.model)\"} {:content \"(explica a b)\"}])")]
          (is (= "declare/unresolved" (get-in res [:error :type])) (pr-str res))
          (is (= before (slurp model)))))
      (testing "write-file! is checked the same way: declare/syntax"
        (let [res (run-eval "(write-file! \"kimun/model.clj\" \"(ns demo.model)\\n(def-type Broken\")")]
          (is (= "declare/syntax" (get-in res [:error :type])) (pr-str res))
          (is (= before (slurp model)))))
      (testing "the check reads the whole project: a new file reusing a context fails"
        (let [res (run-eval "(write-file! \"kimun/sub/otro.clj\" \"(ns demo.model)\\n\")")]
          (is (= "declare/duplicate-context" (get-in res [:error :type])) (pr-str res))
          (is (not (fs/exists? (fs/path dir "kimun" "sub" "otro.clj"))))))
      (testing "a readable write passes and answers {:path :written :document}"
        (let [res (run-eval "(write-file! \"kimun/sub/otro.clj\" \"(ns demo.otro)\\n(relation explica \\\"A explica B.\\\")\\n\")")
              v (get-in res [:data :value])]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (= ["kimun/sub/otro.clj" true "clojure"] [(:path v) (:written v) (get-in v [:document :kind])]))
          (is (= (sha256-of-file (str (fs/path dir "kimun" "sub" "otro.clj"))) (get-in v [:document :content-hash])))))
      (finally
        (fs/delete-tree dir)))))

(deftest declare-add-creates-the-file-and-chains-on-its-hash
  ;; A new relation and its first proposition from the graph: two declare-add!
  ;; calls into a file that does not exist yet, the second guarded by the hash
  ;; the first returned.
  (let [dir (setup-sample-project)
        notas (str (fs/path dir "kimun" "notas.clj"))
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (let [r1 (run-eval "(declare-add! \"kimun/notas.clj\" \"(relation explica \\\"A explica B.\\\")\")")
            h1 (get-in r1 [:data :value :content-hash])]
        (is (true? (:ok r1)) (pr-str (:error r1)))
        (is (= "(ns kimun.notas)\n(relation explica \"A explica B.\")\n" (slurp notas)))
        (is (= (sha256-of-file notas) h1) "declare-add! returns the hash of the file it wrote")
        (let [r2 (run-eval (str "(declare-add! \"kimun/notas.clj\" \"(explica guia.intro demo.core)\" {:expected-hash \"" h1 "\"})"))]
          (is (true? (:ok r2)) (pr-str (:error r2)))
          (is (= [{:r "kimun.notas/explica" :a {:term "guia.intro"} :b {:term "demo.core"}}]
                 (mapv #(select-keys % [:r :a :b]) (get-in r2 [:data :value :propositions]))))
          (is (= (sha256-of-file notas) (get-in r2 [:data :value :content-hash])))))
      (finally
        (fs/delete-tree dir)))))

(deftest declare-add-with-an-author-says-who-wrote-it
  ;; docs/v2/principios.md, principle 6: what an entry writes carries its author;
  ;; what a reading produces is observed by that reading.
  (let [dir (setup-sample-project)
        notas (str (fs/path dir "kimun" "notas.clj"))
        run-eval (fn [expr] (:envelope (main/run ["eval" "--memory" "--" expr] {} (str dir))))]
    (try
      (spit (str (fs/path dir "kimun" "leer.clj"))
            "(ns demo.leer)\n(relation menciona \"A menciona B.\")\n(reading (files \"*.md\") (fn [doc] (menciona guia.intro (symbol (:path doc)))))\n")
      (let [r1 (run-eval "(declare-add! \"kimun/notas.clj\" \"(relation explica \\\"A explica B.\\\")\" {:by \"jp\"})")
            r2 (run-eval "(declare-add! \"kimun/notas.clj\" \"(explica guia.intro demo.core)\" {:by \"jp\"})")
            r3 (run-eval "(declare-add! \"kimun/notas.clj\" \"(explica demo.core guia.intro)\")")
            text (slurp notas)]
        (is (every? #(true? (:ok %)) [r1 r2 r3]) (pr-str (map :error [r1 r2 r3])))
        (is (re-matches #"\(ns kimun\.notas\)\n\^\{:by \"jp\" :at \"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ\"\} \(relation explica \"A explica B\.\"\)\n\^\{:by \"jp\" :at \"[^\"]+\"\} \(explica guia\.intro demo\.core\)\n\(explica demo\.core guia\.intro\)\n" text)
            (pr-str text))
        (is (= [["declared" "jp"]] (mapv (juxt (comp name :how) :by) (get-in r2 [:data :value :propositions]))))
        (is (= [["declared" nil]] (mapv (juxt (comp name :how) :by) (get-in r3 [:data :value :propositions])))
            "without :by nothing is written: declared, no author")
        (let [id (:id (first (get-in r2 [:data :value :propositions])))
              env (run-eval (str "[(view-data {:focus \"guia.intro\" :edges \"all\"}) (resolve-ref \"prop:" id "\") (relations) (decompose-doc \"src/core.clj\")]"))
              [vd prop rels doc] (get-in env [:data :value])
              by-edge (into {} (map (juxt (juxt :relation :source :target) (juxt :how :by))) (:edges vd))]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= ["declared" "jp"] (get by-edge ["kimun.notas/explica" "guia.intro" "demo.core"])) "the live session carries it too")
          (is (= ["declared" nil] (get by-edge ["kimun.notas/explica" "demo.core" "guia.intro"])))
          (is (= ["observed" "reading kimun/leer.clj:3"] (get by-edge ["demo.leer/menciona" "guia.intro" "guide.md"]))
              "a reading's proposition is observed by that reading")
          (is (= {:how :declared :by "jp"} (select-keys prop [:how :by])) "resolve-ref of prop: says who said it")
          (is (= "jp" (get-in rels ["kimun.notas/explica" :by])))
          (is (= #{[:declared nil]} (set (map (juxt :how :by) (mapcat :anchors (:blocks doc)))))
              "the anchor rows the document hover shows say who said them")))
      (finally
        (fs/delete-tree dir)))))

(deftest assert-all-writes-several-propositions-in-one-activity-per-file
  ;; one write (and one reload) per declaration file, whatever the number of propositions
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
      (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
      (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
      (is (true? (:ok (run-eval "(declare-add! \"kimun/model.clj\" \"(relation explica \\\"A explica B.\\\")\")"))))
      (let [res (run-eval (str "(assert-all! [{:r 'explica :a 'guia.intro :b 'demo.core}"
                               "              {:r 'explica :a 'guia.uso :b 'demo.core :reason \"second\"}"
                               "              {:r 'demo.model/explica :a 'guia.otra :b 'demo.core :context \"notas.aparte\"}]"
                               "             {:by \"alice\" :reason \"reviewed\" :group \"batch-test\"})"))
            v (get-in res [:data :value])
            model (slurp (str (fs/path dir "kimun" "model.clj")))]
        (is (true? (:ok res)) (pr-str (:error res)))
        (is (= 3 (count (:ids v))) (pr-str v))
        (is (= #{"kimun/model.clj" "kimun/notas/aparte.clj"} (set (:files v))))
        (is (= 2 (count (:activities v))) "one activity per file, not per proposition")
        (is (re-find #":reason \"reviewed\"\} \(explica guia\.intro demo\.core\)" model))
        (is (re-find #":reason \"second\"\} \(explica guia\.uso demo\.core\)" model))
        (is (str/includes? (slurp (str (fs/path dir "kimun" "notas" "aparte.clj"))) "guia.otra"))
        (let [id (first (:ids v))
              res2 (run-eval (str "(assert-all! [{:r 'explica :a 'guia.intro :b 'demo.cli :replaces \"" id "\"}] {:by \"alice\" :group \"batch-test\"})"))]
          (is (true? (:ok res2)) (pr-str (:error res2)))
          (is (str/includes? (slurp (str (fs/path dir "kimun" "model.clj"))) (str ":replaces \"" id "\"")))))
      (testing "a form that does not evaluate writes nothing"
        (let [before (slurp (str (fs/path dir "kimun" "model.clj")))
              bad (run-eval "(assert-all! [{:r 'explica :a 'guia.x :b 'demo.core} {:r 'no-existe :a 'guia.y :b 'demo.core}] {:by \"alice\"})")]
          (is (false? (:ok bad)))
          (is (= before (slurp (str (fs/path dir "kimun" "model.clj")))))))
      (finally
        (fs/delete-tree dir)))))

(deftest going-back-with-replaces-stands-after-reading-the-files-again
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))
        value (fn [expr] (let [env (run-eval expr)]
                           (is (true? (:ok env)) (pr-str (:error env)))
                           (get-in env [:data :value])))
        fase "(assert! {:r 'demo.model/fase :a 't1 :b '%s} {:by \"alice\" :replaces %s})"
        read-stands (fn []
                      (project-session/with-project-session (str dir) {:memory true :read-only true}
                        (fn [{:keys [session]}]
                          (let [props (filterv #(= "demo.model/fase" (:r %)) (:propositions (:db (session/snapshot session))))
                                gone (support/replaced-ids props)]
                            (vec (for [p props :when (not (gone (:id p)))] (:term (:b p))))))))]
    (try
      (value "(declare-add! \"kimun/model.clj\" \"(relation fase \\\"A esta en B.\\\")\")")
      (let [a (:id (value (format fase "abierta" "nil")))
            h (:id (value (format fase "haciendo" (pr-str a))))]
        (is (= ["haciendo"] (read-stands)))
        (is (true? (:added (value (format fase "abierta" (pr-str h))))) "going back is written")
        (is (= ["abierta"] (read-stands)))
        (let [text (slurp (str (fs/path dir "kimun" "model.clj")))]
          (is (false? (:added (value (format fase "abierta" (pr-str h))))) "saying it again changes nothing")
          (is (= text (slurp (str (fs/path dir "kimun" "model.clj"))))))
        (let [res (value (str "(do (assert-all! [{:r 'demo.model/fase :a 't1 :b 'haciendo :replaces \"" a "\"}] {:by \"alice\"})"
                              "    (let [key (juxt :id :replaces :also-at) live (set (map key (q {}))) _ (reload!)]"
                              "      {:same (= live (set (map key (q {}))))}))"))]
          (is (true? (:same res)) "the session that wrote and the one that reads hold the same"))
        (is (= ["haciendo"] (read-stands)))
        (value (str "(retract! \"" h "\")"))
        (is (= ["abierta"] (read-stands)) "removing the last repetition goes one step back"))
      (finally
        (fs/delete-tree dir)))))

(deftest declare-add-goes-back-with-replaces
  (let [dir (setup-sample-project)
        run (fn [& argv] (:envelope (main/run (vec argv) {} (str dir))))
        add (fn [form] (get (run "declare" "add" "--to" "kimun/model.clj" form) :data))
        step (fn [b target] (add (str "^{:replaces \"" target "\"} (fase t1 " b ")")))
        stands (fn []
                 (let [env (run "eval" "--" "(q {:r \"demo.model/fase\"})")
                       props (get-in env [:data :value])
                       gone (support/replaced-ids props)]
                   (vec (for [p props :when (not (gone (:id p)))] (:term (:b p))))))]
    (try
      (add "(relation fase \"A esta en B.\")")
      (let [a (:id (first (:propositions (add "(fase t1 abierta)"))))
            h (:id (first (:propositions (step "haciendo" a))))]
        (is (= ["haciendo"] (stands)))
        (is (true? (:added (step "abierta" h))) "going back is written")
        (is (= ["abierta"] (stands)))
        (let [text (slurp (str (fs/path dir "kimun" "model.clj")))]
          (is (false? (:added (step "abierta" h))) "saying it again changes nothing")
          (is (= text (slurp (str (fs/path dir "kimun" "model.clj"))))))
        (is (true? (:added (step "haciendo" a))) "and forward again")
        (is (= ["haciendo"] (stands))))
      (finally
        (fs/delete-tree dir)))))

(deftest a-declaration-added-to-a-file-leaves-the-session-as-a-reload-would
  ;; the write that only appends to a leaf file does not reload the session: it has to hold the same
  ;; propositions a reload gives (the calculated hierarchy of dotted names included)
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
      (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
      (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
      (is (true? (:ok (run-eval "(declare-add! \"kimun/model.clj\" \"(relation explica \\\"A explica B.\\\")\")"))))
      (is (true? (:ok (run-eval "(assert! {:r 'demo.model/explica :a 'hoja.cero :b 'demo.core} {:by \"alice\" :to \"kimun/hojas.clj\"})"))))
      (let [env (run-eval (str "(do (assert! {:r 'demo.model/explica :a 'hoja.uno :b 'demo.core} {:by \"alice\" :to \"kimun/hojas.clj\"})"
                               "    (assert-all! [{:r 'demo.model/explica :a 'hoja.dos :b 'demo.core :to \"kimun/hojas.clj\"}"
                               "                  {:r 'demo.model/explica :a 'hoja.tres :b 'hoja.dos :to \"kimun/hojas.clj\"}] {:by \"alice\"})"
                               "    (let [key (juxt :r :a :b :context :how)"
                               "          live (set (map key (q {})))"
                               "          _ (reload!)"
                               "          fresh (set (map key (q {})))]"
                               "      {:same (= live fresh) :only-live (vec (remove fresh live)) :only-fresh (vec (remove live fresh))"
                               "       :added (count (filter #(= \"demo.model/explica\" (first %)) live))}))"))
            v (get-in env [:data :value])]
        (is (true? (:ok env)) (pr-str (:error env)))
        (is (true? (:same v)) (pr-str (dissoc v :same)))
        (is (= 4 (:added v)) (pr-str v)))
      (finally
        (fs/delete-tree dir)))))

(deftest declaring-in-a-new-file-leaves-the-session-as-a-reload-would
  ;; creating declaration files (two in one assert-all!, one of them using a relation of another
  ;; context) does not reload the project: the session it leaves is the one a reload! gives
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))]
    (try
      (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
      (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
      (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
      (is (true? (:ok (run-eval "(declare-add! \"kimun/model.clj\" \"(relation explica \\\"A explica B.\\\")\")"))))
      (let [env (run-eval (str "(do (assert-all! [{:r 'demo.model/explica :a 'hoja.uno :b 'demo.core :to \"kimun/hojas.clj\"}"
                               "                  {:r 'demo.model/explica :a 'hoja.dos :b 'hoja.uno :to \"kimun/otras.clj\"}] {:by \"alice\"})"
                               "    (let [key (juxt :r :a :b :context :how :by)"
                               "          rel-key (fn [[k v]] [k (:doc v) (:kind v) (:context v)])"
                               "          live {:props (set (map key (q {}))) :rels (set (map rel-key (relations)))}"
                               "          _ (reload!)"
                               "          fresh {:props (set (map key (q {}))) :rels (set (map rel-key (relations)))}]"
                               "      {:same (= live fresh)"
                               "       :only-live (vec (sort (map pr-str (remove (:props fresh) (:props live)))))"
                               "       :only-fresh (vec (sort (map pr-str (remove (:props live) (:props fresh)))))"
                               "       :nprops (count (:props fresh)) :nrels (count (:rels fresh))}))"))
            v (get-in env [:data :value])]
        (is (true? (:ok env)) (pr-str (:error env)))
        (is (true? (:same v)) (pr-str v))
        (is (str/includes? (slurp (str (fs/path dir "kimun" "hojas.clj"))) "(:require [demo.model])")
            "the new file requires the context of the relation it uses")
        (testing "closing and reopening the project gives the same"
          (project-session/with-project-session (str dir) {:memory true :read-only true}
            (fn [{:keys [session]}]
              (let [db (:db (session/snapshot session))
                    key (juxt :r :a :b :context :how :by)
                    props (set (map key (:propositions db)))
                    rels (set (map (fn [[k v]] [k (:doc v) (:kind v) (:context v)]) (:relations db)))]
                (is (= (:nprops v) (count props)))
                (is (= (:nrels v) (count rels)))
                (is (contains? props ["demo.model/explica" {:term "hoja.uno"} {:term "demo.core"} "kimun.hojas" :declared "alice"]))
                (is (contains? props ["demo.model/explica" {:term "hoja.dos"} {:term "hoja.uno"} "kimun.otras" :declared "alice"])))))))
      (finally
        (fs/delete-tree dir)))))

(deftest creating-a-simple-new-file-does-not-reload-and-non-simple-cases-do
  ;; counted reloads (not times): a simple new file is appended to the session without one; a
  ;; :replaces triggers the full reload and leaves it right. A reader whose pattern reaches only
  ;; kimun/ does not: files under kimun/ are never read (source-reading candidate-paths), so
  ;; the new file cannot be read by any reader.
  (let [dir (fs/create-temp-dir {:prefix "kimun-nuevo-archivo-"})]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "base.clj")) "(ns demo.base)\n(relation explica \"A explica B.\")\n")
      (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
      (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
      (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
      (project-session/with-project-session (str dir) {:memory true}
        (fn [{:keys [session]}]
          (let [root (str dir)
                reloads (atom 0)
                reload-fn (fn [& _]
                            (swap! reloads inc)
                            (project-session/reload-from-disk! root session (project-session/project-sources root) {}))
                add! (fn [to form opts] (writer/add-declaration! root session reload-fn to form (or opts {})))
                snapshot (fn [] (:db (session/snapshot session)))
                prop-key (juxt :r :a :b :context :how :by)
                props (fn [] (set (map prop-key (:propositions (snapshot)))))
                rels (fn [] (set (map (fn [[k v]] [k (:doc v) (:kind v) (:context v)]) (:relations (snapshot)))))]
            (is (true? (:added (add! "kimun/base.clj" "(explica x y)" {}))))
            (is (zero? @reloads) "appending to an existing file does not reload")
            (let [res (add! "kimun/nuevo.clj" "(demo.base/explica a b)" {:by "alice" :require-context "demo.base"})]
              (is (true? (:added res)) (pr-str res))
              (is (zero? @reloads) "creating a simple new file does not reload")
              (is (contains? (props) ["demo.base/explica" {:term "a"} {:term "b"} "kimun.nuevo" :declared "alice"])))
            (testing "a reader whose pattern only reaches kimun/ never reads the new file, so no reload"
              (spit (str (fs/path dir "kimun" "lector.clj"))
                    "(ns demo.lector)\n(relation visto \"A vio B.\")\n(defn leer-k [doc] (visto (symbol (:path doc)) (symbol \"doc\")))\n(reading (files \"kimun/**\") leer-k)\n")
              ;; the lector.clj written behind the session's back enters with an explicit reload
              (let [n @reloads]
                (reload-fn)
                (is (= (inc n) @reloads) "the file written behind the session's back needs the reload")
                (let [res (add! "kimun/leido.clj" "(demo.base/explica c d)" {:by "alice" :require-context "demo.base"})]
                  (is (true? (:added res)) (pr-str res))
                  (is (= (inc n) @reloads) "kimun/** is never read, so the new file does not reload")
                  (is (contains? (props) ["demo.base/explica" {:term "c"} {:term "d"} "kimun.leido" :declared "alice"])))))
            (testing ":replaces in a new file reloads and stands"
              (let [p (some #(when (= {:term "a"} (:a %)) %) (:propositions (snapshot)))
                    _ (is (some? p))
                    res (add! "kimun/otro.clj" (str "^{:replaces \"" (:id p) "\"} (demo.base/explica a z)")
                              {:by "alice" :require-context "demo.base"})]
                (is (true? (:added res)) (pr-str res))
                (is (= 2 @reloads) ":replaces asks for the full reload")
                (is (contains? (props) ["demo.base/explica" {:term "a"} {:term "z"} "kimun.otro" :declared "alice"]))))
            (testing "closing and reopening the project gives the same session"
              (let [live {:props (props) :rels (rels) :contexts (db/contexts (snapshot))}]
                (project-session/with-project-session root {:memory true :read-only true}
                  (fn [{:keys [session]}]
                    (let [db (:db (session/snapshot session))]
                      (is (= (:props live) (set (map prop-key (:propositions db)))))
                      (is (= (:rels live) (set (map (fn [[k v]] [k (:doc v) (:kind v) (:context v)]) (:relations db)))))
                      (is (= (:contexts live) (db/contexts db)))))))))))
      (finally
        (fs/delete-tree dir)))))

(defn- projection-project
  "A throwaway project with a `def-projection` (test/fixtures/projection)."
  []
  (let [dir (fs/create-temp-dir {:prefix "kimun-proy-nuevo-"})]
    (fs/copy-tree "test/fixtures/projection" dir {:replace-existing true})
    dir))

(defn- with-counting-session
  "Runs `(f root reloads add! facts reload!)` over an in-memory session of the project at `dir`:
   `reloads` counts the full reloads, `add!` is `add-declaration!` over a counting reload-fn,
   `facts` is the session as `{:props :rels :contexts}`, `reload!` performs one full reload."
  [dir f]
  (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
  (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
  (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
  (project-session/with-project-session (str dir) {:memory true}
    (fn [{:keys [session]}]
      (let [root (str dir)
            reloads (atom 0)
            reload! (fn [] (project-session/reload-from-disk! root session (project-session/project-sources root) {}))
            reload-fn (fn [& _] (swap! reloads inc) (reload!))
            add! (fn [to form opts] (writer/add-declaration! root session reload-fn to form (or opts {})))
            facts (fn []
                    (let [db (:db (session/snapshot session))]
                      {:props (set (map (juxt :r :a :b :context :how :by) (:propositions db)))
                       :rels (set (map (fn [[k v]] [k (:doc v) (:kind v) (:context v)]) (:relations db)))
                       :contexts (db/contexts db)}))]
        (f root session reloads add! facts reload!)))))

(deftest a-simple-new-file-in-a-project-with-projections-does-not-reload
  ;; declaring projections does not force a reload: a simple new file goes in as an append, and
  ;; the session right after creating it (before any reload) is the one a full reload gives
  (let [dir (projection-project)]
    (try
      (with-counting-session dir
        (fn [_root _session reloads add! facts reload!]
          (let [res (add! "kimun/extra.clj" "(note.model/id alpha \"x1\")" {:by "alice" :require-context "note.model"})]
            (is (true? (:added res)) (pr-str res))
            (is (zero? @reloads) "crear un archivo simple no recarga aunque el proyecto declare proyecciones")
            (let [right-after (facts)]
              (is (contains? (:props right-after) ["note.model/id" {:term "alpha"} "x1" "kimun.extra" :declared "alice"]))
              (reload!)
              (is (= right-after (facts))
                  "la sesión justo después de crear el archivo (props, relaciones y contextos) es la de una recarga")))))
      (finally
        (fs/delete-tree dir)))))

(deftest an-anchored-subject-that-gives-no-class-does-not-reload
  ;; what a wiki writes all the time: a statement about a document. Only `isa` makes a projection
  ;; ingest it, so neither a new file nor an existing one reloads
  (let [dir (projection-project)]
    (try
      (with-counting-session dir
        (fn [_root _session reloads add! facts reload!]
          (doseq [form ["(note.model/tags (at \"notes/note-alpha.md\") \"uno\")"
                        "(note.model/tags (at \"notes/note-beta.md\") \"dos\")"]]
            (let [res (add! "kimun/dichos.clj" form {:by "alice" :require-context "note.model"})]
              (is (true? (:added res)) (pr-str res))
              (is (zero? @reloads) form)))
          (let [live (facts)]
            (reload!)
            (is (= live (facts)) "la sesión es la de una recarga"))))
      (finally
        (fs/delete-tree dir)))))

(deftest a-new-file-linked-by-a-projection-reloads
  ;; caso (a): the new file falls within the files a projection links to its class
  (let [dir (projection-project)]
    (try
      (spit (str (fs/path dir "kimun" "otro.clj")) "(ns note.otro)\n")
      (with-counting-session dir
        (fn [_root _session reloads add! facts reload!]
          (is (true? (:added (add! "kimun/otro.clj" "(note.model/isa (files \"kimun/extra.clj\") note.model/Note)"
                                   {:require-context "note.model"}))))
          (let [n @reloads
                res (add! "kimun/extra.clj" "(note.model/id beta \"x2\")" {:by "alice" :require-context "note.model"})]
            (is (true? (:added res)) (pr-str res))
            (is (= (inc n) @reloads) "un archivo nuevo dentro de una proyección recarga")
            (let [live (facts)]
              (reload!)
              (is (= live (facts)) "y la sesión queda como la de una recarga")))))
      (finally
        (fs/delete-tree dir)))))

(deftest linking-writes-reload-and-ingest-the-documents
  ;; caso (b): a new proposition whose subject is :files (or whose relation is subClassOf) can link
  ;; documents or move classes, so the write reloads — also when appended to an existing file
  (let [dir (projection-project)]
    (try
      (spit (str (fs/path dir "notes" "extra.md"))
            "---\nid: extra\nstatus: active\n---\n\n# Extra\n\n## Body\n\nContenido.\n")
      (spit (str (fs/path dir "notes" "extra2.md"))
            "---\nid: extra2\nstatus: draft\n---\n\n# Extra2\n\n## Body\n\nContenido dos.\n")
      (spit (str (fs/path dir "kimun" "otro.clj")) "(ns note.otro)\n")
      (with-counting-session dir
        (fn [_root session reloads add! _facts _reload!]
          (let [obs (fn [doc]
                      (filterv #(and (= :observed (:how %))
                                     (str/includes? (pr-str %) doc))
                               (:propositions (:db (session/snapshot session)))))]
            (let [n @reloads
                  res (add! "kimun/enlaces.clj" "(note.model/isa (files \"notes/extra.md\") note.model/Note)"
                            {:by "alice" :require-context "note.model"})]
              (is (true? (:added res)) (pr-str res))
              (is (= (inc n) @reloads) "un sujeto :files en un archivo nuevo recarga")
              (is (pos? (count (obs "extra.md"))) "y el documento queda ingerido"))
            (let [n @reloads
                  res (add! "kimun/otro.clj" "(note.model/isa (files \"notes/extra2.md\") note.model/Note)"
                            {:by "alice" :require-context "note.model"})]
              (is (true? (:added res)) (pr-str res))
              (is (= (inc n) @reloads) "un sujeto :files agregado a un archivo existente también recarga")
              (is (pos? (count (obs "extra2.md"))) "y el documento queda ingerido"))
            (let [n @reloads
                  res (add! "kimun/jer.clj" "(vocab.rdfs/subClassOf note.model/Note note.model/Super)"
                            {:by "alice" :require-context ["vocab.rdfs" "note.model"]})]
              (is (true? (:added res)) (pr-str res))
              (is (= (inc n) @reloads) "una relación subClassOf en un archivo nuevo recarga")))))
      (finally
        (fs/delete-tree dir)))))

(deftest assert-persists-across-reload-and-retract-removes-it
  ;; K5: assert! persists a session assertion as a declaration through the
  ;; K1 funnel (survives reload!, revertable); assert-prop stays scratch.
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--" expr] {} (str dir))))
        value (fn [expr] (get-in (run-eval expr) [:data :value]))
        explica-props (fn [] (value "(q {:r \"demo.model/explica\"})"))
        por-a (fn [props t] (filterv #(= {:term t} (:a %)) props))]
    (try
      (process/shell {:out :string :err :string :dir (str dir)} "git init -q")
      (process/shell {:out :string :err :string :dir (str dir)} "git add -A")
      (process/shell {:out :string :err :string :dir (str dir)} "git -c user.email=a@b.c -c user.name=T commit -qm init")
      (let [rel (run-eval "(declare-add! \"kimun/model.clj\" \"(relation explica \\\"A explica B.\\\")\")")]
        (is (true? (:ok rel)) (pr-str (:error rel))))
      (testing "assert! writes the signed form and answers its activity"
        (let [res (run-eval "(assert! {:r 'explica :a 'guia.intro :b 'demo.core} {:by \"alice\" :reason \"reviewed\" :group \"k5-test\"})")
              v (:data res)]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (true? (get-in v [:value :persisted])) (pr-str v))
          (is (string? (get-in v [:value :id])))
          (is (= :assert! (get-in v [:value :activity :op])) (pr-str (get-in v [:value :activity])))
          (is (= ["alice" "reviewed" "k5-test"]
                 ((juxt :actor :reason :group) (get-in v [:value :activity]))))
          (is (= ["declared" "alice" "reviewed"]
                 ((juxt (comp name :how) :by :reason) (get-in v [:value :proposition]))))
          (is (re-find #"\^\{:by \"alice\" :at \"[^\"]+\" :reason \"reviewed\"\} \(explica guia\.intro demo\.core\)"
                       (slurp (str (fs/path dir "kimun" "model.clj")))))))
      (testing "it survives reload! and a fresh session; git sees only the declaration file"
        (let [env (run-eval "[(reload!) (q {:r \"demo.model/explica\" :a {:term \"guia.intro\"}})]")
              props (second (get-in env [:data :value]))]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= 1 (count props)) (pr-str props)))
        (let [status (:out (process/shell {:out :string :err :string :dir (str dir)} "git status --porcelain"))]
          (is (every? #(str/ends-with? % "kimun/model.clj") (str/split-lines status))
              (str "git status must show only the declaration file, got: " status))))
      (testing "assert-prop scratch does not survive reload! and cannot be retracted"
        (let [env (run-eval "(do (assert-prop demo.model/explica scratch.a scratch.b) (reload!) (q {:r \"demo.model/explica\" :a {:term \"scratch.a\"}}))")]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= [] (get-in env [:data :value])) (pr-str (get-in env [:data :value]))))
        (let [env (run-eval "(do (assert-prop demo.model/explica scratch.a scratch.b) :done)")
              _ (is (true? (:ok env)) (pr-str (:error env)))
              ;; the scratch prop lives only in that eval's session, so retract!
              ;; it inside the same expression:
              env2 (run-eval "(let [p (assert-prop demo.model/explica scratch.a scratch.b)] (retract! (:id p)))")]
          (is (= "persist/not-persisted" (get-in env2 [:error :type])) (pr-str env2))))
      (testing "retract! removes the form, reload confirms, and the removal is an activity"
        (let [id (first (filter #(= {:term "guia.intro"} (:a %)) (explica-props)))]
          (is (some? id))
          (let [res (run-eval (str "(retract! \"prop:" (:id id) "\" {:reason \"withdrawn\" :group \"k5-test\"})") )
                v (get-in res [:data :value])]
            (is (true? (:ok res)) (pr-str (:error res)))
            (is (true? (:removed v)) (pr-str v))
            (is (= :retract! (get-in v [:activity :op])))
            (is (= "withdrawn" (get-in v [:activity :reason])))))
        (is (= [] (por-a (explica-props) "guia.intro")))
        (is (not (str/includes? (slurp (str (fs/path dir "kimun" "model.clj"))) "guia.intro demo.core"))))
      (testing "revert! of the assert! activity removes the assertion again"
        (let [res (run-eval "(assert! 'explica 'guia.intro 'demo.core {:by \"alice\"})")
              act-id (get-in res [:data :value :activity :id])]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (string? act-id) (pr-str res))
          (let [rev (run-eval (str "(revert! \"" act-id "\")"))]
            (is (true? (:ok rev)) (pr-str (:error rev))))
          (is (= [] (por-a (explica-props) "guia.intro")))))
      (testing "a new :context creates its kimun/<path>.clj with (ns ctx \"…\")"
        (let [res (run-eval "(assert! {:r 'explica :a 'extra.a :b 'extra.b} {:context \"demo.extra\" :by \"alice\"})")
              f (fs/path dir "kimun" "demo" "extra.clj")]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (= "kimun/demo/extra.clj" (get-in res [:data :value :file])))
          (is (fs/regular-file? f))
          (is (str/starts-with? (slurp (str f)) "(ns demo.extra \""))
          (is (= 1 (count (por-a (value "(q {:r \"demo.model/explica\"})") "extra.a"))))))
      (finally
        (fs/delete-tree dir)))))

(deftest resolve-ref-over-the-repo-and-a-sample-project
  (testing "this repository: a term, an anchor of components/graph/src/kimun/graph/db.cljc and a doc"
    (let [env (:envelope (main/run ["eval" "--read-only" "--"
                                    (str "[(resolve-ref \"PureNamespace\")"
                                         " (resolve-ref \"at:components/graph/src/kimun/graph/db.cljc#[{:ns \\\"kimun.graph.db\\\"}]\")"
                                         " (resolve-ref \"doc:README.md\")"
                                         " (resolve-ref \"rel:requires-ns\")]")]
                                   {} "."))
          [term anchor doc rel] (get-in env [:data :value])]
      (is (true? (:ok env)) (pr-str (:error env)))
      (is (= {:ref "PureNamespace" :kind :term :origin :own :views ["graph"]}
             (select-keys term [:ref :kind :origin :views])))
      (is (not (contains? term :status)))
      (is (= {:kind :anchor :origin :source :status :resolved :types ["PureNamespace"]
              :views ["graph" "document" "ide"]}
             (select-keys anchor [:kind :origin :status :types :views])))
      (is (= {:ref "doc:README.md" :kind :doc :origin :source :views ["graph" "document" "ide"]}
             (select-keys doc [:ref :kind :origin :views])))
      (is (= :relation (:kind rel)))))
  (let [dir (setup-sample-project)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--read-only" "--" expr] {} (str dir))))]
    (try
      (testing "generated, proposition and broken anchor"
        (let [pid (get-in (run-eval "(first (map :id (q {:r \"isa\"})))") [:data :value])
              env (run-eval (str "[(resolve-ref \"generated:out/resumen.md\")"
                                 " (resolve-ref \"prop:" pid "\")"
                                 " (resolve-ref \"at:guide.md#[[\\\"Nope\\\"]]\")"
                                 " (resolve-ref {:kind :term :name \"DocNote\"})]"))
              [gen p broken term] (get-in env [:data :value])]
          (is (true? (:ok env)) (pr-str (:error env)))
          (is (= [:generated :generated ["graph" "document"]] ((juxt :kind :origin :views) gen)))
          (is (= [:proposition (str "prop:" pid)] ((juxt :kind :ref) p)))
          (is (= :missing (:status broken)))
          (is (= "DocNote" (:ref term)))
        (testing "a document says whether a recipe generates it"
          (fs/create-dirs (fs/path dir "out"))
          (spit (str (fs/path dir "out" "resumen.md")) "# Resumen\n")
          (let [env (run-eval "[(resolve-ref \"doc:out/resumen.md\") (resolve-ref \"doc:guide.md\")]")]
            (is (true? (:ok env)) (pr-str (:error env)))
            (is (= [true false] (mapv :generated (get-in env [:data :value]))))))))
      (testing "a reference that names nothing fails with ref/unknown"
        (doseq [r ["NoSuchTerm" "doc:nope.md" "files:zzz/**" "generated:nope.md" "prop:0000" "rel:nope" "view:arquitectura"]]
          (let [env (run-eval (pr-str (list 'resolve-ref r)))]
            (is (= "ref/unknown" (get-in env [:error :type])) r)
            (is (= 1 (:exit env)) r))))
      (testing "(ref) parses a string and renders a map"
        (is (= {:kind :anchor :path "a.md" :locator []} (get-in (run-eval "(ref \"at:a.md\")") [:data :value])))
        (is (= "UI.view" (get-in (run-eval "(ref {:kind :term :name \"UI.view\"})") [:data :value]))))
      (finally
        (fs/delete-tree dir)))))

(def ^:private hooks-source
  (str "(ns demo.hooks)\n"
       "(relation cuenta-de \"A cuenta B.\")\n"
       "(cuenta-de guia uno)\n"
       "^{:by \"jp\"} (def-hook cuenta \"Calcula a mano.\"\n"
       "  {:on #{:manual} :effect :calculate :scope :calculate\n"
       "   :when [:find ?p :where [?p :prop/r \"demo.hooks/cuenta-de\"]]\n"
       "   :run (fn [ctx] {:propositions [['cuenta-de 'calculado (:subject ctx)]]})})\n"
       "(def-hook nunca \"Su condicion no se cumple.\"\n"
       "  {:on #{:manual} :effect :calculate :scope :calculate\n"
       "   :when [:find ?p :where [?p :prop/r \"no-existe\"]]\n"
       "   :run (fn [ctx] {:propositions [['cuenta-de 'nunca 'corre]]})})\n"
       "(def-hook guarda-guia \"Rechaza una guia con la palabra prohibida.\"\n"
       "  {:on #{:before-write} :effect :reject :scope :calculate\n"
       "   :run (fn [ctx] (when (and (= \"guide.md\" (:subject ctx))\n"
       "                             (clojure.string/includes? (:text ctx) \"PROHIBIDO\"))\n"
       "                    {:reject \"la guia no lleva PROHIBIDO\"}))})\n"))

(deftest hooks-are-declared-listed-run-by-hand-and-guard-writes
  ;; docs/v2/principios.md, Acción (first cut): a :reject hook blocks a write and
  ;; the file stays as it was; a :calculate hook fired by hand adds :calculated
  ;; propositions with its origin to the session only; a false :when skips it.
  (let [dir (setup-sample-project)
        guide (str (fs/path dir "guide.md"))
        hooks-file (str (fs/path dir "kimun" "hooks.clj"))
        _ (spit hooks-file hooks-source)
        before (slurp guide)
        run-eval (fn [expr] (:envelope (main/run ["eval" "--memory" "--" expr] {} (str dir))))]
    (try
      (testing "(hooks) lists them with trigger, effect, scope and author"
        (let [res (run-eval "(mapv (juxt :name :on :effect :scope :by) (hooks))")]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (= [["cuenta" #{:manual} :calculate :calculate "jp"]
                  ["guarda-guia" #{:before-write} :reject :calculate nil]
                  ["nunca" #{:manual} :calculate :calculate nil]]
                 (get-in res [:data :value])))))
      (testing "a :reject hook blocks the write: action/rejected and the file is unchanged"
        (let [res (run-eval "(write-file! \"guide.md\" \"# Guia\\n\\nPROHIBIDO.\\n\")")]
          (is (= "action/rejected" (get-in res [:error :type])) (pr-str res))
          (is (= {:hook "guarda-guia" :reason "la guia no lleva PROHIBIDO" :subject "guide.md"}
                 (get-in res [:error :data])))
          (is (= before (slurp guide))))
        (let [res (run-eval "(save-blocks! \"guide.md\" [{:content \"# Guia\"} {:content \"PROHIBIDO\"}])")]
          (is (= "action/rejected" (get-in res [:error :type])) (pr-str res))
          (is (= before (slurp guide)))))
      (testing "a write the hook lets pass is written"
        (let [res (run-eval "(:written (write-file! \"guide.md\" \"# Guia\\n\\nPermitido.\\n\"))")]
          (is (true? (get-in res [:data :value])) (pr-str res))
          (is (= "# Guia\n\nPermitido.\n" (slurp guide)))))
      (testing "(run-hook) of a :calculate hook adds :calculated propositions with its origin"
        (let [res (run-eval (str "(let [r (run-hook \"cuenta\" \"guide.md\")]"
                                 " [r (mapv (juxt :a :b :how :by) (q {:r \"demo.hooks/cuenta-de\"}))])"))
              [r in-session] (get-in res [:data :value])
              by "hook cuenta (declared by jp)"]
          (is (true? (:ok res)) (pr-str (:error res)))
          (is (= :calculated (:status r)))
          (is (= [{:r "demo.hooks/cuenta-de" :a {:term "calculado"} :b "guide.md" :context "demo.hooks"
                   :how :calculated :by by}]
                 (:propositions r)))
          (is (= [[{:term "guia"} {:term "uno"} :declared nil]
                  [{:term "calculado"} "guide.md" :calculated by]]
                 in-session))
          (is (= hooks-source (slurp hooks-file)) "nothing is written to kimun/*.clj")))
      (testing "a hook whose :when answers nothing does not run"
        (let [res (run-eval "(run-hook \"nunca\")")]
          (is (= {:status :skipped :reason :condition-false :hook "nunca" :effect :calculate
                  :by "hook nunca (declared by sin autor)"}
                 (get-in res [:data :value])))))
      (testing "the declarations reader reads def-hook: a declare-add! beside it passes the check"
        (let [res (run-eval "(:added (declare-add! \"kimun/notas.clj\" \"(relation nota \\\"A anota B.\\\")\"))")]
          (is (true? (get-in res [:data :value])) (pr-str res))))
      (testing "an unknown hook is action/unknown-hook"
        (is (= "action/unknown-hook" (get-in (run-eval "(run-hook \"nadie\")") [:error :type]))))
      (finally
        (fs/delete-tree dir)))))

(def ^:private react-model
  (str "(ns demo.m)\n"
       "(relation apoya \"A apoya B.\")\n"
       "(apoya (at \"doc.md\" [\"Doc\"] {:type :paragraph :n 1}) Decision)\n"
       "(apoya (at \"doc.md\" [\"Doc\"] {:type :paragraph :n 3}) Decision)\n"))

(def ^:private react-hooks
  (str "(ns demo.h)\n"
       "(relation revisar \"A hay que revisarlo por B.\")\n"
       "(relation visto \"A se vio en B.\")\n"
       "^{:by \"jp\"} (def-hook vigila \"Anota el estado del nodo que se movio.\"\n"
       "  {:on #{:anchor-changed} :effect :calculate :scope :calculate\n"
       "   :when [:find ?t . :in $ ?subject :where [?t :term/name ?subject]]\n"
       "   :run (fn [ctx] {:propositions [['revisar (symbol (:subject ctx)) (name (:certainty ctx))]]})})\n"
       "(def-hook nunca \"Su sujeto nunca es un ancla.\"\n"
       "  {:on #{:anchor-changed} :effect :calculate :scope :calculate\n"
       "   :when [:find ?p . :in $ ?subject :where [?p :prop/a-id ?subject]]\n"
       "   :run (fn [ctx] {:propositions [['revisar 'nunca 'corre]]})})\n"
       "^{:by \"jp\"} (def-hook observa \"Ancla lo que ve con su huella.\"\n"
       "  {:on #{:anchor-changed} :effect :observe :scope :calculate\n"
       "   :run (fn [ctx] {:observed [{:r 'visto :a (symbol (:subject ctx))\n"
       "                               :value (at \"doc.md\" [\"Doc\"] {:type :paragraph :n 3})}]})})\n"
       "^{:by \"jp\"} (def-hook propone \"Propone revisar.\"\n"
       "  {:on #{:anchor-changed} :effect :propose :scope :calculate\n"
       "   :run (fn [ctx] {:propositions [['revisar (symbol (:subject ctx)) \"el texto\"]\n"
       "                                  ['revisar (symbol (:subject ctx)) \"la fuente\"]]\n"
       "                   :why \"su ancla cambio\"})})\n"))

(defn- git-in! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(deftest react-fires-anchor-changed-hooks-that-observe-and-propose
  ;; docs/v2/principios.md, Acción (second cut): (certainty) never fires a hook;
  ;; (react) does, once per moved node; an :observe hook anchors what it sees with
  ;; its fingerprint; a :propose hook leaves proposals a person accepts (declared in
  ;; kimun/*.clj, by them, with a reason) or dismisses (a fact on top, nothing deleted).
  (let [dir (fs/create-temp-dir {:prefix "kimun-react-"})
        doc (str (fs/path dir "doc.md"))
        hooks-file (str (fs/path dir "kimun" "h.clj"))
        run-eval (fn [expr] (:envelope (main/run ["eval" "--memory" "--" expr] {} (str dir))))
        value (fn [expr] (let [env (run-eval expr)]
                           (is (true? (:ok env)) (pr-str (:error env)))
                           (get-in env [:data :value])))
        p3 "at:doc.md#[[\"Doc\"] {:type :paragraph, :n 3}]"]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit doc "# Doc\n\nUno.\n\nDos.\n\nTres.\n")
      (spit (str (fs/path dir "kimun" "m.clj")) react-model)
      (spit hooks-file react-hooks)
      (git-in! dir "init" "-q") (git-in! dir "config" "user.email" "t@e") (git-in! dir "config" "user.name" "t")
      (git-in! dir "add" "-A") (git-in! dir "commit" "-qm" "base")
      (testing "nothing moved: react fires nothing"
        (is (= {:certainty {"Decision" :firm} :hooks []} (value "(react)"))))
      (spit doc "# Doc\n\nUno.\n\nDos.\n\nTres, editado.\n")
      (testing "(certainty) answers as always and fires nothing"
        (is (= [{"Decision" :moved} [] []]
               (value "(let [c (certainty)] [c (q {:r \"demo.h/revisar\"}) (proposals)])"))))
      (testing "(react) runs the :anchor-changed hooks on the moved node"
        (let [[r revisar visto anchors]
              (value (str "(let [r (react)] [r (mapv (juxt :a :b :how :by) (q {:r \"demo.h/revisar\"}))"
                          " (q {:r \"demo.h/visto\"}) (anchors)])"))
              by-hook (into {} (map (juxt :hook identity)) (:hooks r))
              hash3 (:hash (first (filter #(= p3 (:ref %)) anchors)))]
          (is (= {"Decision" :moved} (:certainty r)))
          (is (= ["nunca" "observa" "propone" "vigila"] (mapv :hook (:hooks r))) "hooks by name, once for the one node")
          (is (every? #(= ["Decision" :moved] ((juxt :subject :certainty) %)) (:hooks r)))
          (is (= :skipped (:status (by-hook "nunca"))) "its :when got ?subject = Decision, never an anchor id")
          (is (= :calculated (:status (by-hook "vigila"))) "its :when got ?subject = Decision")
          (is (= [{:term "Decision"} "moved" :calculated "hook vigila (declared by jp)"]
                 (first (filter #(= :calculated (nth % 2)) revisar))))
          (testing "observe: the endpoint is the anchor, the fingerprint the hash anchoring gives"
            (is (string? hash3))
            (is (= [{:r "demo.h/visto" :a {:term "Decision"}
                     :b {:anchor {:path "doc.md" :locator [["Doc"] {:type :paragraph :n 3}]}}
                     :how :observed :by "hook observa (declared by jp)" :fingerprint hash3}]
                   (mapv #(select-keys % [:r :a :b :how :by :fingerprint]) visto))))
          (testing "propose: :proposed with the hook as author and the reason"
            (is (= :proposed (:status (by-hook "propone"))))
            (is (= [[{:term "Decision"} "el texto" :proposed "hook propone (declared by jp)"]
                    [{:term "Decision"} "la fuente" :proposed "hook propone (declared by jp)"]]
                   (filterv #(= :proposed (nth % 2)) revisar))))))
      (testing "what react proposed is in kimun/contributions.edn: a new session lists it"
        (is (= [[:hook "hook propone (declared by jp)"] [:hook "hook propone (declared by jp)"]]
               (mapv (juxt :author-kind :by) (value "(proposals)")))))
      (testing "accept declares in kimun/*.clj by the person with a reason; dismiss leaves a fact"
        (let [before (slurp hooks-file)
              [ps accepted dismissed after rel-facts revisar]
              (value (str "(let [_ (react) ps (proposals)"
                          " a (accept-proposal (:id (first ps)) {:by \"ana\"})"
                          " d (dismiss-proposal (:id (second ps)) \"no aplica\" {:by \"ana\"})]"
                          " [ps a d (proposals)"
                          "  (mapv (juxt :r :a :b :how :by) (concat (q {:r \"action/accepted\"}) (q {:r \"action/dismissed\"})))"
                          "  (mapv (juxt :b :how :by) (q {:r \"demo.h/revisar\"}))])"))
              [id1 id2] (mapv :id ps)]
          (is (= [["el texto" "su ancla cambio" "hook propone (declared by jp)"]
                  ["la fuente" "su ancla cambio" "hook propone (declared by jp)"]]
                 (mapv (juxt :b :why :by) ps)))
          (is (= [id1 "ana" true] ((juxt :accepted :by :added) accepted)))
          (is (= {:dismissed id2 :by "ana" :reason "no aplica"} dismissed))
          (is (= [] after) "neither is pending any more")
          (is (= [["action/accepted" {:proposition id1} "ana" :calculated "ana"]
                  ["action/dismissed" {:proposition id2} "no aplica" :calculated "ana"]]
                 rel-facts))
          (is (some #{["el texto" :declared "ana"]} revisar) "the accepted one is declared, by who accepted")
          (is (some #{["la fuente" :proposed "hook propone (declared by jp)"]} revisar)
              "the dismissed one is still there: nothing is deleted")
          (is (some #{["moved" :calculated "hook vigila (declared by jp)"]} revisar)
              "what lived only in the session survived the reload of accepting")
          (let [added (subs (slurp hooks-file) (count before))]
            (is (re-matches (re-pattern (str "\\^\\{:by \"ana\" :at \"[^\"]+\" :reason \"accepted proposal " id1
                                             "\"\\} \\(revisar Decision \"el texto\"\\)\n"))
                            added)
                (pr-str added)))))
      (testing "unknown proposals and a dismissal without reason fail"
        (is (= "action/unknown-proposal" (get-in (run-eval "(accept-proposal \"nada\")") [:error :type])))
        (is (= "action/no-reason"
               (get-in (run-eval "(do (react) (dismiss-proposal (:id (first (proposals))) \"\"))") [:error :type]))))
      (finally
        (fs/delete-tree dir)))))

(deftest incremental-write-equivalence-anchors-and-decl-reload
  (let [dir (setup-sample-project)
        notes-dir (fs/path dir "notes")
        model-clj (str (fs/path dir "kimun" "model.clj"))
        prop-sig (fn [s]
                   (into #{}
                         (map (fn [p] [(:r p) (:a p) (:b p) (:context p)]))
                         (:propositions (:db (session/snapshot s)))))]
    (fs/create-dirs notes-dir)
    (spit (str (fs/path notes-dir "n0.md")) "---\nid: n0\ntitle: Zero\n---\n# Zero\n")
    (spit model-clj
          (str (slurp model-clj)
               "(relation has-title \"Document has title\" {:kind :datatype})\n"
               "(reading (files \"notes/*.md\")\n"
               "  (fn [doc]\n"
               "    (when-let [f (:front doc)]\n"
               "      (when-let [t (get f \"title\")]\n"
               "        (has-title (symbol (get f \"id\")) t)))))\n"))
    (try
      (let [opened (project-session/open-project-session dir {:sdk test-sdk :memory true})
            sess (:session opened)]
        (try
          (testing "non-declaration writes update the live session incrementally and match a fresh open"
            (session/eval! sess "(write-file! \"notes/n1.md\" \"---\\nid: n1\\ntitle: First\\n---\\n# First\\n\")")
            (session/eval! sess "(write-file! \"notes/n1.md\" \"---\\nid: n1\\ntitle: Updated\\n---\\n# Updated\\n\")")
            (session/eval! sess "(write-file! \"notes/n2.md\" \"---\\nid: n2\\ntitle: Second\\n---\\n# Second\\n\")")
            (let [fresh (project-session/open-project-session dir {:sdk test-sdk :engine-kind :memory})]
              (try
                (is (= (prop-sig (:session fresh)) (prop-sig sess)))
                (finally
                  (session/close! (:session fresh))))))
          (testing "writing an anchored file still resolves and returns its :anchors in :document"
            (let [res (session/eval! sess "(write-file! \"guide.md\" \"# Guia\\n\\nEditado.\\n\\n## Detalles\\n\\nCuerpo.\\n\")")]
              (is (seq (get-in res [:value :document :anchors])))))
          (testing "writing a kimun/*.clj file still triggers a full declaration reload"
            (session/eval! sess "(write-file! \"kimun/extra.clj\" \"(ns demo.extra)\\n(relation extra-rel \\\"Extra.\\\" {:kind :property})\\n(extra-rel n1 n2)\\n\")")
            (let [props (:propositions (:db (session/snapshot sess)))]
              (is (some #(and (= "demo.extra/extra-rel" (:r %))
                              (= {:term "n1"} (:a %))
                              (= {:term "n2"} (:b %)))
                        props))))
          (testing "save-many! is callable from governed commands and updates DB in one batch"
            (session/eval! sess "(def-plugin batch {:doc \"Batch plugin.\"}) (def-command batch add-pair {:doc \"Write two notes.\"} (fn [_ _ _] (save-many! [{:path \"notes/n3.md\" :content \"---\\nid: n3\\ntitle: Three\\n---\\n# Three\\n\"} {:path \"notes/n4.md\" :content \"---\\nid: n4\\ntitle: Four\\n---\\n# Four\\n\"}])))")
            (session/dispatch! sess "batch" "add-pair" [] {} {})
            (let [titles (into #{}
                               (map :b)
                               (filter #(= "demo.model/has-title" (:r %))
                                       (:propositions (:db (session/snapshot sess)))))]
              (is (contains? titles "Three"))
              (is (contains? titles "Four")))
            (let [fresh (project-session/open-project-session dir {:sdk test-sdk :engine-kind :memory})]
              (try
                (is (= (prop-sig (:session fresh)) (prop-sig sess)))
                (finally
                  (session/close! (:session fresh))))))
          (testing "d-q answers over what the writes left"
            (let [dq-res (session/eval! sess "(d-q [:find [?t ...] :where [?p :prop/r \"demo.model/has-title\"] [?p :prop/b ?b] [?b :entity/label ?t]])")]
              (is (every? #(contains? (set (:value dq-res)) %) ["Zero" "Updated" "Second" "Three" "Four"]))))
          (finally
            (session/close! sess))))
      (finally
        (fs/delete-tree dir)))))

(deftest opening-the-same-sources-twice-says-the-same
  (let [src [{:file "kimun/model.clj"
              :text "(ns demo.vmodel (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs]))\n(rdf/type MyThing rdfs/Class)\n"}]
        cold (session/open {:sources src})
        warm (session/open {:sources src})
        db-cold (:db (session/snapshot cold))
        db-warm (:db (session/snapshot warm))]
    (try
      (is (= (keys (:contexts db-cold)) (keys (:contexts db-warm))))
      (is (= (keys (:relations db-cold)) (keys (:relations db-warm))))
      (is (= (into #{} (map (juxt :r :a :b :context)) (:propositions db-cold))
             (into #{} (map (juxt :r :a :b :context)) (:propositions db-warm))))
      (is (contains? (set (keys (:contexts db-warm))) "vocab.rdf"))
      (finally
        (session/close! cold)
        (session/close! warm)))))
