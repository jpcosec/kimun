(ns kimun.document-fields.overview-test
  "The declared models and the documents they read, as data."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.document-fields.interface :as fields]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.test-util.interface :as ktu]))

(def ^:private decls
  "(ns app.over
  \"Overview fixture.\"
  {:iri \"urn:kimun:test:over:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})

(rdf/type app.over/Note rdfs/Class)

(sh/NodeShape app.over/NoteShape
  {sh/targetClass app.over/Note
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection NoteDoc
  \"Note projection.\"
  {:class app.over/Note
   :shape app.over/NoteShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})

(isa (files \"a.md\") app.over/Note)
")

(defn- with-project [f]
  (let [root (str (ktu/temp-dir "kimun-overview-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (spit (str (fs/path root "kimun" "models.clj")) decls)
    (spit (str (fs/path root "a.md")) "# A\n")
    (spit (str (fs/path root "loose.md")) "# Loose\n")
    (project-session/with-project-session
     root {:memory true :read-only true :sdk (sdk-compose/compose [] [])}
     (fn [{:keys [session]}] (f (fields/session-db session) root)))))

(deftest declared-models-and-the-ones-that-do-not-compile
  (with-project
    (fn [db _]
      (let [broken {:name "NoShape" :spec {:shape 'app.over/Nope :fields {}}}
            {:keys [models unavailable]} (fields/declared-models (assoc-in db [:projections "NoShape"] broken))]
        (is (= ["NoteDoc"] (map :name models)))
        (is (= ["title"] (map :name (:fields (first models)))))
        (is (= ["NoShape"] (map :name unavailable)))
        (is (string? (:reason (first unavailable)))))
      (is (= {:template "# ⸢rev•title⸥\n"} (fields/model-template db "NoteDoc")))
      (is (nil? (fields/model-template db "Nope"))))))

(deftest documents-with-their-fields-and-version
  (with-project
    (fn [db root]
      (let [{:keys [documents unavailable]} (fields/documents db root)]
        (is (= [{:path "a.md" :model "NoteDoc" :payload {"title" "A"}}]
               (map #(dissoc % :version) documents)))
        (is (re-matches #"[0-9a-f]{64}" (:version (first documents))))
        (is (empty? unavailable)))
      (testing "one that cannot be read"
        (fs/set-posix-file-permissions (fs/path root "a.md") "---------")
        (try
          (is (= ["a.md"] (map :path (:unavailable (fields/documents db root)))))
          (finally (fs/set-posix-file-permissions (fs/path root "a.md") "rw-------")))))))

(deftest one-document-with-and-without-a-model
  (with-project
    (fn [db root]
      (is (= {:name "a.md" :model "NoteDoc" :payload {"title" "A"}}
             (dissoc (fields/outline db root "a.md") :headings)))
      (is (= ["A"] (map :title (:headings (fields/outline db root "a.md")))))
      (is (= [nil nil] ((juxt :model :payload) (fields/outline db root "loose.md"))))
      (is (nil? (fields/outline db root "gone.md")))
      (is (= "# A\n" (:text (fields/linked-document db root "a.md"))))
      (is (= {:file? true :projection nil :text nil} (fields/linked-document db root "loose.md")))
      (is (false? (:file? (fields/linked-document db root "gone.md")))))))
