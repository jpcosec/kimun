(ns kimun.http.save-test
  "`POST /save` writes a whole batch or none of it, over the version the client saw."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.support :refer [req run with-server]]
            [kimun.typed-document.interface :as typed-document]))

(def ^:private decls
  "(ns app.proj
  \"Save test fixture.\"
  {:iri \"urn:kimun:test:save:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})

(rdf/type app.proj/Note rdfs/Class)

(sh/NodeShape app.proj/NoteShape
  {sh/targetClass app.proj/Note
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection NoteDoc
  \"Note projection.\"
  {:class app.proj/Note
   :shape app.proj/NoteShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})

(def-hook no-forbidden
  \"Refuses the title Forbidden.\"
  {:on #{:before-write} :effect :reject :scope :calculate
   :run (fn [ctx] (when (clojure.string/includes? (str (:text ctx)) \"Forbidden\") {:reject \"forbidden title\"}))})

(isa (files \"a.md\") app.proj/Note)
(isa (files \"b.md\") app.proj/Note)
(isa (files \"new.md\") app.proj/Note)
(isa (files \"notes/*.md\") app.proj/Note)
")

(defn- setup [proj]
  (fs/create-dirs (str proj "/kimun"))
  (spit (str proj "/kimun/models.clj") decls)
  (spit (str proj "/a.md") "# A\n")
  (spit (str proj "/b.md") "\uFEFF# B\r\n")
  (spit (str proj "/loose.md") "# Loose\n")
  (fs/create-dirs (str proj "/notes"))
  (spit (str proj "/notes/n.md") "# N\n"))

(defn- save! [base body]
  (req :post (str base "/save") body))

(defn- versions [base]
  (into {} (map (juxt :path :version))
        (get-in (req :get (str base "/graph")) [:json :data :documents])))

(defn- change [id title & [expected]]
  (cond-> {:id id :action "update" :payload {:title title}}
    expected (assoc :expected expected)))

(defn- history [proj]
  (get-in (run proj "history" "list" "--format" "json") [:data :activities]))

(deftest a-change-between-the-check-and-the-write-is-not-lost
  (with-server setup
    (fn [base proj]
      (let [seen (get (versions base) "a.md")
            patch typed-document/patch-document
            r (with-redefs [typed-document/patch-document (fn [& args]
                                                            (spit (str proj "/a.md") "# Theirs\n")
                                                            (apply patch args))]
                (save! base {:changes [(change "a.md" "Mine" seen)]}))]
        (is (= "# Theirs\n" (slurp (str proj "/a.md"))))
        (is (= "serve/stale" (get-in r [:json :error :type])) (:body r))
        (is (= 4 (get-in r [:json :exit])))
        (is (= "a.md" (get-in r [:json :error :data :id])))))))

(deftest a-batch-is-written-whole-or-not-at-all
  (with-server setup
    (fn [base proj]
      (let [seen (versions base)
            a (fn [title] (change "a.md" title (seen "a.md")))
            untouched (fn [label r id]
                        (testing label
                          (is (false? (get-in r [:json :ok])) (:body r))
                          (is (= id (get-in r [:json :error :data :id])) (:body r))
                          (is (str/includes? (str (get-in r [:json :error :message])) id) (:body r))
                          (is (= "# A\n" (slurp (str proj "/a.md"))))
                          (is (= "\uFEFF# B\r\n" (slurp (str proj "/b.md"))))))]
        (untouched "a document no projection reads"
                   (save! base {:changes [(a "A2") (change "loose.md" "L2" (seen "loose.md"))]})
                   "loose.md")
        (untouched "a hook rejects the second"
                   (save! base {:changes [(a "A2") (change "b.md" "Forbidden" (seen "b.md"))]})
                   "b.md")
        (untouched "the second was read before it changed"
                   (save! base {:changes [(a "A2") (change "b.md" "B2" "0000")]})
                   "b.md")
        (untouched "a document that is gone does not have the version seen"
                   (save! base {:changes [(a "A2") (change "new.md" "N" "0000")]})
                   "new.md")
        (is (not (fs/exists? (str proj "/new.md"))))
        (is (empty? (history proj)))))))

(deftest a-batch-over-the-versions-of-graph-is-one-activity
  (with-server setup
    (fn [base proj]
      (let [seen (versions base)
            r (save! base {:changes [(change "a.md" "A2" (seen "a.md"))
                                     (change "b.md" "B2" (seen "b.md"))
                                     {:id "new.md" :action "create" :payload {:title "New"}}]})]
        (is (true? (get-in r [:json :ok])) (:body r))
        (is (= "save" (get-in r [:json :command])))
        (is (= #{"a.md" "b.md" "new.md"} (set (get-in r [:json :data :saved]))))
        (is (= ["# A2" "# B2" "# New"]
               (mapv #(str/trim (str/replace (slurp (str proj "/" %)) "\uFEFF" "")) ["a.md" "b.md" "new.md"])))
        (is (= 1 (count (history proj))))))))

(deftest the-ids-of-graph-are-saved-wherever-they-are
  (with-server setup
    (fn [base proj]
      (is (contains? (versions base) "notes/n.md"))
      (let [r (save! base {:doc "notes/n.md" :payload {:title "One"}
                           :expected (get (versions base) "notes/n.md")})]
        (is (true? (get-in r [:json :ok])) (:body r)))
      (let [r (save! base {:changes [(change "notes/n.md" "Two" (get (versions base) "notes/n.md"))]})]
        (is (= ["notes/n.md"] (get-in r [:json :data :saved])) (:body r)))
      (is (= "# Two" (str/trim (slurp (str proj "/notes/n.md"))))))))

(deftest an-existing-file-is-not-written-without-the-version-seen
  (with-server setup
    (fn [base proj]
      (spit (str proj "/a.md") "# Edited by hand\n")
      (doseq [body [{:doc "a.md" :payload {:title "Mine"}}
                    {:changes [(change "a.md" "Mine")]}
                    {:changes [{:id "a.md" :action "create" :payload {:title "Mine"}}]}
                    {:changes [{:id "new.md" :action "create" :payload {:title "New"}} (change "a.md" "Mine")]}]]
        (let [r (save! base body)]
          (is (= 409 (:status r)) (:body r))
          (is (= "serve/stale" (get-in r [:json :error :type])) (:body r))
          (is (str/includes? (str (get-in r [:json :error :message])) "`expected`") (:body r))))
      (is (= "# Edited by hand\n" (slurp (str proj "/a.md"))))
      (is (not (fs/exists? (str proj "/new.md"))))
      (testing "a new file needs none"
        (let [r (save! base {:doc "new.md" :payload {:title "New"}})]
          (is (true? (get-in r [:json :ok])) (:body r)))))))

(deftest an-id-that-leaves-the-project-is-refused
  (with-server setup
    (fn [base proj]
      (let [outside (str (fs/create-temp-dir {:prefix "kimun-outside-"}))]
        (spit (str outside "/o.md") "# Out\n")
        (fs/create-sym-link (str proj "/out") outside)
        (doseq [id ["../o.md" (str outside "/o.md") "out/o.md" "notes/../../o.md" ".git/o.md" "a\\..\\o.md"]
                body [{:doc id :payload {:title "X"}}
                      {:changes [(change "a.md" "A2") (change id "X")]}]]
          (let [r (save! base body)]
            (is (= 400 (:status r)) (str id " " (:body r)))
            (is (= "serve/path-outside-project" (get-in r [:json :error :type])) (str id " " (:body r)))))
        (is (= "# Out\n" (slurp (str outside "/o.md"))))
        (is (= "# A\n" (slurp (str proj "/a.md"))))))))

(deftest revert-over-http-says-what-it-did
  (with-server setup
    (fn [base proj]
      (let [write (fn [title] (save! base {:doc "a.md" :payload {:title title}
                                           :expected (get (versions base) "a.md")}))
            _ (write "One")
            _ (write "Two")
            [newer older] (map :id (reverse (history proj)))
            revert (fn [id] (req :post (str base "/api/history/revert") {:id id}))
            r (revert older)]
        (is (= 409 (:status r)) (:body r))
        (is (= "write/conflict" (get-in r [:json :error :type])))
        (is (= ["a.md"] (map :path (get-in r [:json :error :data :conflicts]))))
        (let [r (revert newer)]
          (is (= 200 (:status r)))
          (is (= "reverted" (get-in r [:json :data :status])) (:body r))
          (is (= "# One" (str/trim (slurp (str proj "/a.md"))))))
        (is (= "already-reverted" (get-in (revert newer) [:json :data :status])))))))

(deftest a-document-that-is-not-utf-8-is-not-saved
  (with-server setup
    (fn [base proj]
      (let [path (str proj "/a.md")
            _ (fs/write-bytes path (.getBytes "# A\n\ncaña\n" "ISO-8859-1"))
            before (seq (fs/read-all-bytes path))]
        (doseq [r [(save! base {:changes [(change "a.md" "A2" (get (versions base) "a.md" "0"))]})
                   (req :post (str base "/api/author/save")
                        {:path "a.md" :content "x" :expected_hash (get (versions base) "a.md" "0")})]]
          (is (false? (get-in r [:json :ok])) (:body r))
          (is (= before (seq (fs/read-all-bytes path)))))
        (is (str/includes? (:body (save! base {:changes [(change "a.md" "A2" (get (versions base) "a.md" "0"))]})) "author/not-utf8"))))))
