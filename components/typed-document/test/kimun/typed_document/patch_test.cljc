(ns kimun.typed-document.patch-test
  "Editing one field of an existing document changes only its lines."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]))

(def ^:private test-sdk (sdk-compose/compose [project-writer-sdk/group] []))

(def ^:private rel "notes/note-alpha.md")

(def ^:private document
  "A note with what the projection does not declare: nested and empty keys,
   comments, its own key order and text outside the sections."
  (str "---\n"
       "sldb:\n"
       "  by: agent\n"
       "  at: '2026-12-25T16:55:05Z'\n"
       "# a comment of the frontmatter\n"
       "status: active\n"
       "summary: ''\n"
       "id: note-alpha\n"
       "current_node: ''\n"
       "tags:\n"
       "  - docs\n"
       "  - shacl\n"
       "history: []\n"
       "priority: 2   \n"
       "---\n"
       "\n"
       "# Alpha Note\n"
       "\n"
       "Text before the sections.\n"
       "\n"
       "## Notes\n"
       "\n"
       "Kept   as it is.\n"
       "\n"
       "## Body\n"
       "\n"
       "First note content.\n"))

(defn- with-note
  "Runs `(f ev text)` over a copy of the projection fixture whose note is `doc`:
   `ev` evaluates a form in its session, `(text)` reads the note."
  [doc f]
  (let [tmp (fs/create-temp-dir {:prefix "kimun-patch-test-"})]
    (try
      (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
      (spit (str (fs/path tmp rel)) doc)
      (let [{:keys [session]} (project-session/open-project-session (str tmp) {:memory true :sdk test-sdk})]
        (f (fn [form] (:value (session/eval! session form)))
           (fn [] (slurp (str (fs/path tmp rel))))))
      (finally (fs/delete-tree tmp)))))

(defn- set-fields [ev fields]
  (ev (list 'write-projection! rel (list 'quote fields))))

(defn- edited
  "Sets `fields` on `doc`; answers the text written, after checking that reverting
   the activity gives `doc` back."
  [doc fields]
  (let [out (atom nil)]
    (with-note doc
      (fn [ev text]
        (let [res (set-fields ev fields)]
          (reset! out (text))
          (ev (list 'revert! (:id (:activity res))))
          (is (= doc (text)) "reverting gives the original back"))))
    @out))

(deftest only-the-lines-of-the-field-change
  (testing "a frontmatter scalar"
    (is (= (str/replace document "status: active" "status: draft")
           (edited document {"status" "draft"}))))
  (testing "a list keeps its indentation"
    (is (= (str/replace document "  - shacl\n" "  - shacl\n  - new\n")
           (edited document {"tags" ["docs" "shacl" "new"]}))))
  (testing "the title"
    (is (= (str/replace document "# Alpha Note" "# Beta Note")
           (edited document {"title" "Beta Note"}))))
  (testing "a section, with a value of several lines"
    (is (= (str/replace document "First note content." "One: line.\n\nAnother line.")
           (edited document {"body" "One: line.\n\nAnother line."}))))
  (testing "a multiline frontmatter value"
    (let [out (edited document {"author" "one\ntwo"})
          added (remove (set (str/split-lines document)) (str/split-lines out))]
      (is (str/includes? (str/join "\n" added) "author:"))
      (is (= document (str/replace out (re-find #"(?s)author:.*?(?=---\n)" out) ""))))))

(deftest crlf-and-byte-order-mark-stay
  (let [doc (str "\ufeff" (str/replace document "\n" "\r\n"))]
    (is (= (str/replace doc "status: active" "status: draft")
           (edited doc {"status" "draft"})))
    (is (= (str/replace doc "# Alpha Note" "# Beta Note")
           (edited doc {"title" "Beta Note"})))))

(deftest the-same-value-writes-nothing
  (with-note document
    (fn [ev text]
      (doseq [fields [{"status" "active"} {"tags" ["docs" "shacl"]} {"title" "Alpha Note"}
                      {"body" "First note content."} {"priority" 2}]]
        (let [res (set-fields ev fields)]
          (is (false? (:written res)) (pr-str fields))
          (is (nil? (:activity res)))
          (is (= document (text)) (pr-str fields)))))))

(deftest an-empty-list-item-is-replaced
  (let [doc (str/replace document "tags:\n  - docs\n  - shacl\n" "tags: []\n")]
    (is (= (str/replace doc "tags: []" "tags: [a]") (edited doc {"tags" ["a"]})) "in the style it had")))

(deftest a-span-in-doubt-writes-nothing
  (doseq [[why doc fields] [["a repeated heading" (str document "\n## Body\n\nAgain.\n") {"body" "x"}]
                            ["a comment on the line" (str/replace document "status: active" "status: active # why") {"status" "draft"}]
                            ["a repeated key" (str/replace document "summary: ''" "status: active") {"status" "draft"}]
                            ["two `# ` headings" (str/replace document "Text before the sections." "# Another") {"title" "x"}]]]
    (testing why
      (with-note doc
        (fn [ev text]
          (is (thrown? clojure.lang.ExceptionInfo (set-fields ev fields)))
          (is (= doc (text))))))))

(deftest empty-blocks-never-empty-a-file
  (with-note document
    (fn [ev text]
      (let [outside (fs/create-temp-dir {:prefix "kimun-patch-outside-"})
            other (str (fs/path outside "other.md"))]
        (try
          (spit other document)
          (doseq [form [(list 'save-blocks! rel [] {:expected-hash (:content-hash (ev (list 'write-projection! rel {"status" "active"})))})
                        (list 'save-blocks! other [] {:external-roots [(str outside)]})]]
            (is (thrown-with-msg? clojure.lang.ExceptionInfo #"would empty" (ev form))))
          (is (= document (text)))
          (is (= document (slurp other)))
          (finally (fs/delete-tree outside)))))))
